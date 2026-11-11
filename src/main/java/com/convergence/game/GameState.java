package com.convergence.game;

import com.convergence.common.GameConfig;
import com.convergence.server.QuestionBank;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OWNER: Harshan. Authoritative two-player map exploration foundation.
 * TODO: round phases, coordinated disconnect pause/recovery and complete reset.
 * Each group of three keys unlocks only its own route's corresponding gate.
 */
public class GameState {
    private final Maze maze = Maze.load();
    private final Map<Integer, Player> players = new HashMap<>();
    private int nextId = 1;
    private final QuestionBank bank;
    private final FinalPuzzle finalPuzzle;
    private final Map<String, QuestionBank.Question> assignments = new HashMap<>();
    private final java.util.Set<String> collected = new java.util.HashSet<>();
    private final java.util.Set<String> consumedClues = new java.util.HashSet<>();
    private final java.util.Set<Integer> connectedPlayers = new java.util.HashSet<>();
    private final Map<String, Hint> acceptedHints = new HashMap<>();
    private final Map<Integer, Pending> pending = new HashMap<>();
    private final java.util.Set<Integer> freePlayers = new java.util.HashSet<>();
    private final Map<Integer, Long> lastStep = new HashMap<>();
    private long nextQuestion = 1;
    private record Pending(String id, MapObject object) {}
    public record Hint(String clueId, int recipientRoute, int choice, String direction) {}
    public record Interaction(String id, String status, String text, int team, int key,
                              boolean gateOpened, String kind, Hint hint,
                              FinalPuzzle.Snapshot finale) {

        public Interaction(String id, String status, String text, int team, int key,
                           boolean gateOpened, String kind, Hint hint) {
            this(id, status, text, team, key, gateOpened, kind, hint, null);
        }

        // Identify the gate unlocked by this reward; zero means no gate opened.

        public int openedGate() {
            return gateOpened ? gateForKey(key) : 0;
        }
    }

    public GameState() { this(loadBank()); }
    public GameState(QuestionBank bank) {
        this.bank = bank;
        assignQuestions();
        finalPuzzle = new FinalPuzzle(bank.distinctFinal(FinalPuzzle.TOTAL));
    }

    // Reserve 18 KEY and six CLUE prompts; assignments remain distinct and stable.

    private void assignQuestions() {
        int keysPerRoute = GameConfig.KEYS_PER_TEAM;
        List<QuestionBank.Question> keys = bank.selectKeys(18);
        List<QuestionBank.Question> clues = bank.selectClues(6);
        int keyIndex = 0, clueIndex = 0;
        for (int team = 0; team < GameConfig.MAX_PLAYERS; team++) {
            for (int number = 1; number <= keysPerRoute; number++) {
                String keyId = maze.object(team, TileType.KEY, number).id();
                assignments.put(keyId, keys.get(keyIndex++));
            }
            for (int number = 1; number <= 3; number++) {
                String clueId = maze.object(team, TileType.CLUE, number).id();
                assignments.put(clueId, clues.get(clueIndex++));
            }
        }
    }
    private static QuestionBank loadBank() {
        QuestionBank bank = new QuestionBank();
        try { bank.load(); } catch (java.io.IOException e) { throw new IllegalStateException(e); }
        return bank;
    }
    private Interaction feedback(String id, String status, String text) {
        return new Interaction(id, status, text, -1, 0, false, "", null);
    }
    private static int gateForKey(int keyNumber) {
        return (keyNumber - 1) / GameConfig.KEYS_PER_GATE + 1;
    }

    // Check the keys required by this gate on this route only.

    public synchronized boolean gateOpen(int team, int number) {
        if (team < 0 || team >= GameConfig.MAX_PLAYERS
                || number < 1 || number > GameConfig.GATES_PER_TEAM) return false;
        int firstKey = (number - 1) * GameConfig.KEYS_PER_GATE + 1;
        for (int key = firstKey; key < firstKey + GameConfig.KEYS_PER_GATE; key++) {
            if (!collected.contains(maze.object(team, TileType.KEY, key).id())) return false;
        }
        return true;
    }

    // Offer a question only for an available key or clue under the requesting player.

    public synchronized Interaction interact(int playerId) {
        Player p = players.get(playerId);
        if (p == null) return feedback("-", "STALE", "Join before interacting.");
        if (isWon()) return feedback("-", "FINISHED", "The shared adventure is complete.");
        MapObject key = maze.objectAt(p.row, p.col);
        if (key == null) return feedback("-", "EMPTY", "Stand on a key or clue and press E.");
        if (key.type() == TileType.FINAL_PUZZLE && key.team() == Maze.SHARED) {
            if (!finalEligible()) return finalNotReady("-");
            FinalPuzzle.Snapshot snapshot = finalPuzzle.open();
            return finalResult(snapshot.token(), "FINAL_OPEN", "Shared finale opened.", snapshot);
        }
        if (key.team() != p.team) return feedback("-", "STALE", "This object belongs to the other route.");
        if (consumedClues.contains(key.id()))
            return feedback("-", "CONSUMED", "This clue has already been submitted.");
        if ((key.type() != TileType.KEY && key.type() != TileType.CLUE)
                || collected.contains(key.id()))
            return feedback("-", "EMPTY", "No available key or clue here.");
        Pending active = pending.get(playerId);
        if (active == null || !active.object.equals(key)) {
            active = new Pending("q" + nextQuestion++, key);
            pending.put(playerId, active);
        }
        return new Interaction(active.id, "QUESTION", assignments.get(key.id()).text,
                -1, 0, false, key.type() == TileType.CLUE ? "CLUE" : "KEY", null);
    }
    // A read-only hint request reuses answer eligibility without changing progress or time.

    public synchronized Interaction questionHint(int playerId, String id) {
        Player player = players.get(playerId);
        if (player == null || id == null || id.isBlank()) {
            return feedback("-", "STALE", "Open a question before asking for a hint.");
        }
        if (isWon()) return feedback(id, "FINISHED", "The shared adventure is complete.");
        if (!connectedPlayers.contains(playerId)) {
            return feedback(id, "UNAVAILABLE", "Your connection is unavailable.");
        }
        String guidance;
        if (id.contains(":")) {
            if (!finalPuzzle.matches(id)) return feedback(id, "STALE", "Open the current final question.");
            if (!finalEligible()) return finalNotReady(id);
            guidance = finalPuzzle.hint(bank);
        } else {
            Pending active = pending.get(playerId);
            if (active == null || !active.id.equals(id) || active.object.team() != player.team
                    || active.object.row() != player.row || active.object.col() != player.col
                    || collected.contains(active.object.id())) {
                return feedback(id, "STALE", "Stand on the key and open its question again.");
            }
            if (active.object.type() != TileType.KEY) {
                return feedback(id, "UNAVAILABLE", "Optional hints are for key and final questions only.");
            }
            guidance = bank.hint(assignments.get(active.object.id()));
        }
        return guidance.isBlank() ? feedback(id, "UNAVAILABLE", "No hint is available for this question.")
                : feedback(id, "QUESTION_HINT", guidance);
    }

    public synchronized Interaction cancel(int playerId, String id) {
        if (players.containsKey(playerId) && finalPuzzle.matches(id)) {
            return feedback(id, "CANCELLED", "Panel closed locally. Shared progress is retained.");
        }
        Pending active = pending.get(playerId);
        if (active == null || !active.id.equals(id)) return feedback(id, "STALE", "Question is no longer active.");
        pending.remove(playerId);
        return feedback(id, "CANCELLED", "Question cancelled. Press E to try again.");
    }

    // Recheck ownership and position before checking the answer or granting a reward.

    public synchronized Interaction answer(int playerId, String id, String text) {
        if (isWon()) return feedback(id, "FINISHED", "The shared adventure is complete.");
        if (id.contains(":")) return answerFinal(playerId, id, text);
        Player p = players.get(playerId);
        Pending active = pending.get(playerId);
        if (p == null || active == null || !active.id.equals(id))
            return feedback(id, "STALE", "Question is no longer active.");
        if (!connectedPlayers.contains(playerId)) {
            return feedback(id, "UNAVAILABLE", "Your connection is unavailable; try again later.");
        }
        MapObject key = active.object;
        if (key.team() != p.team || p.row != key.row() || p.col != key.col()
                || collected.contains(key.id()) || consumedClues.contains(key.id())) {
            pending.remove(playerId);
            return feedback(id, "STALE", "Stand on the object and press E again.");
        }
        if (key.type() == TileType.CLUE) return answerClue(p, active, text);
        if (!bank.check(assignments.get(key.id()), text)) {
            return feedback(id, "RETRY", "Incorrect. Try again; no penalty.");
        }
        int gate = gateForKey(key.number());
        boolean wasOpen = gateOpen(p.team, gate);
        collected.add(key.id());
        pending.remove(playerId);
        return new Interaction(id, "COLLECTED", "Key collected.", p.team, key.number(),
                !wasOpen && gateOpen(p.team, gate), "KEY", null);
    }

    // Both routes must be complete and both connected players must currently be in the centre.

    public synchronized boolean finalEligible() {
        if (players.size() != GameConfig.MAX_PLAYERS) return false;
        for (Player player : players.values()) {
            if (!connectedPlayers.contains(player.id) || !maze.isShared(player.row, player.col)) {
                return false;
            }
            for (int gate = 1; gate <= GameConfig.GATES_PER_TEAM; gate++) {
                if (!gateOpen(player.team, gate)) return false;
            }
        }
        return true;
    }

    public enum Outcome { ACTIVE, WON }
    public synchronized Outcome outcome() { return isWon() ? Outcome.WON : Outcome.ACTIVE; }
    public synchronized boolean isWon() { return finalPuzzle.won(); }

    // Future recovery can snapshot progress; full round reset must replace final assignments too.

    public synchronized FinalPuzzle.Snapshot finalSnapshot() { return finalPuzzle.snapshot(); }

    private Interaction finalNotReady(String id) {
        return feedback(id, "NOT_READY",
                "Both connected players must finish their three gates and be in the shared centre.");
    }

    private Interaction finalResult(String id, String status, String text,
                                    FinalPuzzle.Snapshot snapshot) {
        return new Interaction(id, status, text, -1, 0, false, "FINAL", null, snapshot);
    }

    // Validate the session and current question atomically so duplicates cannot skip a question.

    private Interaction answerFinal(int playerId, String id, String text) {
        if (!players.containsKey(playerId) || !finalPuzzle.matches(id)) {
            return feedback(id, "STALE", "This final question is no longer active.");
        }
        if (!finalEligible()) return finalNotReady(id);
        if (!text.trim().matches("[a-zA-Z]+( [a-zA-Z]+)*")) {
            return feedback(id, "INVALID", "Enter alphabetic words separated by spaces.");
        }
        if (!finalPuzzle.submit(bank, text)) {
            return feedback(id, "RETRY", "Incorrect. Try again; no penalty.");
        }
        return finalResult(id, isWon() ? "FINAL_WON" : "FINAL_ADVANCED",
                isWon() ? "Final answer accepted. The shared jar is full."
                        : "Correct. The shared jar advanced.",
                finalPuzzle.snapshot());
    }

    // Consume either clue outcome once, retaining the hint before any transport attempt.

    private Interaction answerClue(Player player, Pending active, String text) {
        if (text.isBlank()) {
            return feedback(active.id, "INVALID", "Enter an answer before submitting this clue.");
        }
        int recipient = 1 - player.team;
        boolean available = players.values().stream().anyMatch(
                other -> other.team == recipient && connectedPlayers.contains(other.id));
        if (!available) {
            return feedback(active.id, "UNAVAILABLE",
                    "The other player is unavailable. This clue has not been consumed.");
        }
        MapObject clue = active.object;
        boolean correct = bank.check(assignments.get(clue.id()), text);
        Hint hint = new Hint(clue.id(), recipient, clue.number(),
                Clue.directionFor(recipient, clue.number(), correct));
        consumedClues.add(clue.id());
        acceptedHints.put(clue.id(), hint);
        pending.remove(player.id);
        return new Interaction(active.id, "CLUE_SUBMITTED",
                "Clue submitted. A direction has been sent to your partner.",
                player.team, 0, false, "CLUE", hint);
    }

    // Presence only: future networking recovery must coordinate pause and synchronisation.

    public synchronized void setConnected(int playerId, boolean connected) {
        if (!players.containsKey(playerId)) return;
        if (connected) connectedPlayers.add(playerId);
        else connectedPlayers.remove(playerId);
    }

    // Retained server-side state is available for future recovery, without delivery guarantees.

    public synchronized List<Hint> hintsForRoute(int route) {
        return acceptedHints.values().stream()
                .filter(hint -> hint.recipientRoute() == route).toList();
    }

    public record Checkpoint(int number, boolean submitted, boolean hintReady, boolean released) {}

    // These retained facts are monotonic within a round, so trap returns never relock a checkpoint.

    public synchronized boolean checkpointReleased(int route, int number) {
        String ownClue = maze.object(route, TileType.CLUE, number).id();
        Hint incoming = acceptedHints.get(maze.object(1 - route, TileType.CLUE, number).id());
        return consumedClues.contains(ownClue) && incoming != null
                && incoming.recipientRoute() == route && incoming.choice() == number;
    }

    public synchronized Checkpoint checkpointFor(int playerId) {
        Player player = players.get(playerId);
        MapObject choice = player == null ? null : maze.choiceAt(player.row, player.col);
        if (choice == null || choice.team() != player.team) {
            return new Checkpoint(0, false, false, true);
        }
        String ownClue = maze.object(player.team, TileType.CLUE, choice.number()).id();
        Hint incoming = acceptedHints.get(
                maze.object(1 - player.team, TileType.CLUE, choice.number()).id());
        return new Checkpoint(choice.number(), consumedClues.contains(ownClue), incoming != null,
                checkpointReleased(player.team, choice.number()));
    }

    public synchronized boolean isFull() { return players.size() >= GameConfig.MAX_PLAYERS; }

    /** Capacity check and allocation are ONE operation, including simultaneous JOIN requests. */
    public synchronized Player addPlayer(String name) {
        if (isFull()) return null;
        int team = players.values().stream().anyMatch(p -> p.team == 0) ? 1 : 0;
        int[] start = maze.spawn(team);
        Player player = new Player(nextId++, name, team, start[0], start[1]);
        players.put(player.id, player);
        connectedPlayers.add(player.id);
        return player;
    }

    public record Motion(int id, int row, int col, int offsetX, int offsetY, String facing, long version) {}
    public record Step(Motion motion, boolean moved, boolean tileChanged, boolean trap, boolean snapped) {}

    public synchronized Motion motionFor(int id) {
        Player p = players.get(id);
        return p == null ? null : new Motion(id, p.row, p.col,
                p.offsetX, p.offsetY, p.facing, p.motionVersion);
    }

    public synchronized boolean usesFreeMovement(int id) { return freePlayers.contains(id); }

    // Authoritative small steps: fixed speed, foot-circle collision, and unchanged tile identities.

    public synchronized Step step(int id, String direction, long now) {
        Player p = players.get(id);
        if (p == null || !connectedPlayers.contains(id) || isWon()) return null;
        if (direction.equals("STOP")) {
            boolean initial = !freePlayers.contains(id);
            freePlayers.add(id);
            p.motionVersion++;
            return new Step(motionFor(id), false, false, false, initial);
        }
        int dx = 0, dy = 0;
        switch (direction) {
            case "UP" -> dy = -GameConfig.WALK_STEP_UNITS;
            case "DOWN" -> dy = GameConfig.WALK_STEP_UNITS;
            case "LEFT" -> dx = -GameConfig.WALK_STEP_UNITS;
            case "RIGHT" -> dx = GameConfig.WALK_STEP_UNITS;
            default -> { return null; }
        }
        freePlayers.add(id);
        Long previous = lastStep.get(id);
        if (previous != null && now - previous < GameConfig.WALK_MIN_INTERVAL_MS * 1_000_000L) return null;
        lastStep.put(id, now);
        p.facing = direction;
        p.motionVersion++;
        if (!checkpointFor(id).released()) return new Step(motionFor(id), false, false, false, false);
        int unit = GameConfig.POSITION_UNITS;
        int originX = p.col * unit + unit / 2 + p.offsetX;
        int originY = p.row * unit + unit / 2 + p.offsetY;
        int distance = GameConfig.WALK_STEP_UNITS;
        if (!fits(p.team, originX + dx, originY + dy)) {
            // Clamp the final step to the wall instead of leaving a large unused gap.

            int low = 0, high = distance;
            while (low < high) {
                int middle = (low + high + 1) / 2;
                if (fits(p.team, originX + Integer.signum(dx) * middle,
                        originY + Integer.signum(dy) * middle)) low = middle;
                else high = middle - 1;
            }
            distance = low;
        }
        if (distance == 0) return new Step(motionFor(id), false, false, false, false);
        int x = originX + Integer.signum(dx) * distance;
        int y = originY + Integer.signum(dy) * distance;
        int row = Math.floorDiv(y, unit), col = Math.floorDiv(x, unit);
        boolean changed = row != p.row || col != p.col;
        if (changed) pending.remove(id);
        p.row = row; p.col = col;
        p.offsetX = Math.floorMod(x, unit) - unit / 2;
        p.offsetY = Math.floorMod(y, unit) - unit / 2;
        boolean checkpoint = changed && !checkpointFor(id).released();
        if (checkpoint) { p.offsetX = 0; p.offsetY = 0; }
        return new Step(motionFor(id), true, changed, isOnTrap(id), checkpoint);
    }

    private boolean fits(int team, int x, int y) {
        int radius = GameConfig.PLAYER_RADIUS_UNITS, unit = GameConfig.POSITION_UNITS;
        int left = Math.floorDiv(x - radius, unit), right = Math.floorDiv(x + radius, unit);
        int top = Math.floorDiv(y - radius, unit), bottom = Math.floorDiv(y + radius, unit);
        for (int row = top; row <= bottom; row++) for (int col = left; col <= right; col++) {
            MapObject object = maze.objectAt(row, col);
            boolean solid = !maze.permits(team, row, col)
                    || maze.tile(row, col) == TileType.GATE && !gateOpen(team, object.number());
            if (!solid) continue;
            int nearX = Math.max(col * unit, Math.min(x, (col + 1) * unit));
            int nearY = Math.max(row * unit, Math.min(y, (row + 1) * unit));
            long dx = x - nearX, dy = y - nearY;
            if (dx * dx + dy * dy < (long) radius * radius) return false;
        }
        return true;
    }

    public synchronized boolean move(int playerId, String direction) {
        if (isWon()) return false;
        Player player = players.get(playerId);
        if (player == null) return false;
        if (!checkpointFor(playerId).released()) return false;
        int row = player.row, col = player.col;
        switch (direction) {
            case "UP": row--; break;
            case "DOWN": row++; break;
            case "LEFT": col--; break;
            case "RIGHT": col++; break;
            default: return false;
        }
        MapObject destination = maze.objectAt(row, col);
        if (!maze.permits(player.team, row, col) || maze.tile(row, col) == TileType.GATE
                && !gateOpen(player.team, destination.number())) return false;
        pending.remove(playerId);
        player.row = row;
        player.col = col;
        player.offsetX = 0; player.offsetY = 0;
        player.motionVersion++;
        return true;
    }

    public synchronized boolean isOnTrap(int playerId) {
        Player player = players.get(playerId);
        return player != null && maze.tile(player.row, player.col) == TileType.TRAP;
    }

    /** Use the trap's numbered choice, even if a malformed path skipped a previous checkpoint. */
    public synchronized Player sendPlayerBackToChoice(int playerId) {
        Player player = players.get(playerId);
        if (player == null) return null;
        MapObject trap = maze.objectAt(player.row, player.col);
        if (trap == null || trap.type() != TileType.TRAP) return player;
        MapObject choice = maze.object(player.team, TileType.CHOICE, trap.number());
        player.row = choice.row();
        player.col = choice.col();
        player.offsetX = 0; player.offsetY = 0;
        player.motionVersion++;
        return player;
    }

    public synchronized String viewFor(int playerId) {
        Player player = players.get(playerId);
        if (player == null) return "";
        int radius = GameConfig.VIEW_RADIUS;
        int size = 2 * radius + 1;
        StringBuilder view = new StringBuilder(
                maze.viewAround(player.team, player.row, player.col, radius));

        // Overlay progress only on this route, preserving the maze's visibility mask.

        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            MapObject object = maze.objectAt(player.row + y - radius, player.col + x - radius);
            if (object != null && object.team() == player.team
                    && (collected.contains(object.id()) || consumedClues.contains(object.id())
                    || object.type() == TileType.GATE
                    && gateOpen(player.team, object.number()))) {
                view.setCharAt(y * (size + 1) + x, TileType.PATH);
            }
        }
        return view.toString();
    }

    /** Neither positions nor route tiles from the other route are sent during private exploration. */
    public record VisiblePlayer(int id, int row, int col) {}

    public synchronized List<VisiblePlayer> visiblePlayersFor(int playerId) {
        List<VisiblePlayer> visible = new ArrayList<>();
        Player me = players.get(playerId);
        if (me == null || !maze.isShared(me.row, me.col)) return visible;
        for (Player other : players.values()) {
            if (other.id != me.id && maze.isShared(other.row, other.col)
                    && Math.abs(other.row - me.row) <= GameConfig.VIEW_RADIUS
                    && Math.abs(other.col - me.col) <= GameConfig.VIEW_RADIUS) visible.add(new VisiblePlayer(other.id, other.row, other.col));
        }
        return visible;
    }

    // Capture permission and precise coordinates under one lock, before any socket writes.

    public synchronized List<Motion> visibleMotionsFor(int playerId) {
        return visiblePlayersFor(playerId).stream().map(other -> motionFor(other.id())).toList();
    }

    /** Position reset only. Full question/progression reset belongs to the round-lifecycle milestone. */
    public synchronized void restart() {
        pending.clear();
        lastStep.clear();
        for (Player player : players.values()) {
            int[] start = maze.spawn(player.team);
            player.row = start[0];
            player.col = start[1];
            player.offsetX = 0; player.offsetY = 0;
            player.motionVersion++;
        }
    }

    public synchronized Player getPlayer(int id) { return players.get(id); }
}
