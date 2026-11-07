# Convergence Maze (EC5205)

A cooperative Java socket game by Harshan J.J., Rathishan M. and Anusikan S.
The agreed game now has **two players**, one on each route; both win or lose together.
Java 17+, Maven, Swing, TCP port 5000. No application runtime libraries are required;
JUnit is used only for development tests.

## Current milestone: cooperative clue checkpoints and shared finale

Implemented:

- First connection receives route A, second receives route B; a third is rejected.
  Allocation is atomic, and repeated JOIN requests cannot consume a second slot.
- A fixed, mirrored, tile-based interpretation of Harshan's drawing with nine keys,
  three gates, three clues, three choices and three traps per route, and a shared centre.
- Numbered map objects, server-filtered 5 x 5 views and labelled key/gate/clue tiles.
  Neither the opposing route nor its player position is disclosed on private routes.
- Movement/walls, closed-gate collision, cross-player chat, and a trap returning only
  its player to the corresponding choice while subtracting 60 seconds.
- Existing click-to-focus and chat-format fixes are preserved.
- All nine keys and three gates on each route: server-checked answers, exactly-once
  collection, route-specific gate requirements and floor views for completed objects.
- Six one-shot clues: each guides the other route's matching choice, with neutral
  submission feedback and retained server-side hints. Neither player is told correctness.
- Clues share the six unavoidable choice tiles. Entry is allowed; departure waits
  for your own submission and the matching incoming hint. A persistent label explains
  what is missing. Early hints count and trap returns never relock released checkpoints.
- Three sequential shared final questions and a static jar indicator: either player
  answers, and three correct answers win for both while chat remains available.
  The jar decorates a visible floor beside F, using only the authorised 5 x 5 view.
  The compact timer/checkpoint header reserves no jar space; the maze stays centred
  at the largest square fitting beside chat and above visible question controls.
- The existing-width sidebar separates Notifications above Team Chat with an adjustable
  vertical divider, initially about one-third/two-thirds. Both histories wrap and scroll
  independently. New entries follow only when you are at the bottom. Team Chat has its
  own input and Send button; hints and game/connection notices stay in Notifications.

**This is an exploration build, not a complete round.** On both routes, stand on
keys 1-9 or clues 1-3 and press E for a private question in a nonmodal answer panel.
All 18 keys and six clues draw 24 distinct questions together, assigned for the
lifetime of the server's game state.
Wrong key answers allow unlimited retries without a time penalty. Each route's keys
{1,2,3}, {4,5,6} and {7,8,9} open only its gates 1, 2 and 3 respectively.
Cancel or move away to end an interaction; press E to reopen the same object's question.
One valid clue submission consumes it even when wrong; the other player receives an
absolute direction at their matching choice without learning whether the hint is correct.
Consumed clues render as floor, retaining their logical choice/checkpoint identity.
At a checkpoint, blocked movement keeps the question open. E, answering and chat stay
available; cancellation, blanks and rejected answers do not satisfy submission. Either
valid clue outcome counts. Release uses retained server facts, without requiring the
partner at the matching checkpoint or a delivery acknowledgement.
Once both connected players finish all their gates and enter the shared centre,
either can stand on F and press E. The same final session opens for both, with one
blank per answer letter and jar progress from 0/3 to 3/3. Final answers are single
alphabetic words, trimmed and case-insensitive. Wrong answers retry freely without
deducting time. Closing the panel does not reset progress; reopening restores it.
At 3/3, both see: "Congratulations! The gate to a world of wonders is open. Your adventure begins!"
Movement and further answers stop; chat stays open. Detailed jar-fill and gate-opening
animations are deferred to the visuals milestone. No additional world is implemented.
Planned UI polish also includes a reddish-purple elixir vessel, brick side backgrounds,
and gaming-style messaging, answer controls and panels. These visuals are not implemented.

The timer shows 20:00 and responds to traps but does not count down. Lobby/Ready,
loss handling, full round reset and heartbeat/reconnection remain unfinished. Disconnected
players retain their allocated slots. Known-unavailable recipients block clue submission
without consuming it. Accepted hints stay server-side if delivery races with disconnect,
but delivery is not guaranteed. Restart the server between exploratory sessions.

User-confirmed manual checks: collecting keys 1-9 and opening Gates 1-3 on both routes.
The user also confirmed clue interaction works manually, without confirming every
clue scenario. For this milestone, the user reported tested gameplay working and the
maze size correct, and confirmed the sidebar layout and adjustable divider. These broad
confirmations do not verify every individual scenario; see the hand-off checklist.

## Run in Windows / IntelliJ

1. Open `pom.xml` as a Maven project. Set the project JDK to 17 or newer.
2. Build using the Maven `verify` action (or `mvn verify` in a configured terminal).
3. Run `com.convergence.server.GameServer`; expect `Server listening on port 5000`.
4. Run `com.convergence.client.ClientMain` twice, enabling **Allow multiple instances**.
   Use program arguments `127.0.0.1 PlayerA` and `127.0.0.1 PlayerB`.
5. Window titles identify the allocated route. Click the maze and use arrows/WASD;
   type a chat message and press Enter or Send. Read hints/game notices in Notifications.
   Stand on a red trap to exercise checkpoint return.
6. On a second laptop, replace `127.0.0.1` with the server laptop's LAN IP and allow
   inbound TCP 5000 on the server as needed. Keep a two-window local demo as fallback.

CLI from the repository root, after compilation:

```powershell
java -cp target/classes com.convergence.server.GameServer
java -cp target/classes com.convergence.client.ClientMain 127.0.0.1 PlayerA
```

Run the server and each client in separate terminals. Swing requires a graphical display.
Tests launch temporary servers on OS-assigned ports and do not need a display or port 5000.

## Development-only answer shortcut

Disabled by default. In IntelliJ, open **Run > Edit Configurations**, duplicate the
GameServer Application configuration and name it **Server - TEST MODE shortcuts**.
Keep main class `com.convergence.server.GameServer`; set **Program arguments** to:

```text
--dev-shortcuts
```

Start this server, then the two normal ClientMain configurations (`127.0.0.1 PlayerA`
and `127.0.0.1 PlayerB`). The server prints a clear TEST MODE warning. Stand on each
own key/clue, press E and submit `qqq`; it counts as correct only for a valid current
interaction. At the eligible finale, submit `qqq` separately for each of the three
questions. Surrounding whitespace is allowed; `QQQ`, `qqqq` and extra words are not
shortcuts. Ordinary correct answers still work. Checkpoints and all validation remain.

For normal play, the assessed demo and submission, stop that server and use a normal
GameServer configuration with **empty Program arguments** (or only the numeric port).
Removing the argument requires restarting the server. Clients cannot enable the mode;
in normal mode `qqq` is checked as an ordinary answer. The default port remains 5000;
no shared gameplay configuration is changed.

This saves answer lookup, not traversal. It is not a finale-preview or recovery feature.
Closing a client keeps its reserved server slot/progress, but a replacement client cannot
reclaim it; restart the server and both clients for a fresh development session.
An automatic completed-route finale preview is only proposed in the foundation hand-off,
not implemented. Shortcut runs do not replace normal-answer full gameplay testing.

## Agreed rules and remaining features

- Implemented for all nine keys on each route: stand on your own key tile and press E.
  Only that player can submit its active answer while still on the tile. Correct answers
  collect once; wrong answers retain the question for unlimited retries without a penalty.
- Each route's keys 1–3, 4–6 and 7–9 unlock gates 1, 2 and 3 respectively.
- Implemented: **A's Clue n helps B's Choice n; B's Clue n helps A's Choice n.** Submit once per
  clue per round, then disable it. Correct answer sends a correct direction to the other
  player; wrong answer sends a wrong direction. Both outcomes show the answering player:
  "Clue submitted. A direction has been sent to your partner."
  The partner sees only the numbered direction. Only stepping on a trap costs a minute.
- Clues and choices share matching route/number identities at A (4,3), (16,9), (26,3)
  and B (4,43), (16,37), (26,43), using zero-based row/column coordinates. Former clue
  tiles are floor; all other geometry is preserved. No lives or rescue systems.
- Not implemented: Ready/lobby and a countdown starting at 20 minutes when both are Ready.
- Implemented: shared-centre visibility remains limited to the 5 x 5 view. Both connected
  players must finish all route gates and currently be in the centre to open or answer
  the three-question finale. Either can answer; correct answers atomically fill one third
  of the shared jar. Stale/duplicate answers cannot skip questions. At 3/3 both win.
- Not implemented: cooperative loss handling, post-victory lobby/reset and detailed animations.
- Networking milestone, not implemented: after either disconnect is detected, pause
  gameplay and the shared timer for both players, blocking movement and answers while
  preserving progression, consumed clues, hints and pending questions. Allow 30 seconds
  from detection for server-issued-token reconnection. Resume only after both clients
  are connected and synchronised; otherwise end the round and return to the lobby.
  A new round requires both connected and Ready. Current presence tracking only supports
  the interim clue policy; it does not implement this pause/recovery lifecycle.
- Not implemented: a new round using the same map with reset progress and new questions.
  The current restart helper resets positions and ordinary pending interactions only;
  keys, gates, consumed clues, incoming hints, checkpoint releases, final assignments,
  session, jar progress and victory remain intact. Full reset must clear progression;
  recovery must restore it and resend private checkpoint status and numbered hints.

## Team starting points

| Owner | Files / next task |
|---|---|
| Harshan | `game/*`, map resources, UI classes except `NetworkClient`; keys/gates/clues integrated; owns visibility rules and permitted updates, coordinating routing and future recovery integration with networking |
| Networking owner (Rathishan or Anusikan) | `GameServer`, `ClientHandler`, `Lobby`, `NetworkClient`; transport and handler wiring implement Harshan's visibility/update-routing requirements; coordinate Ready and recovery contracts |
| Features owner (other teammate) | `GameTimer`, `QuestionBank`, `ChatRelay`, `questions.txt`; question assignment/checking, countdown and reset contracts |
| Shared | Coordinate `Protocol.java`, `GameConfig.java` and test/dependency changes before parallel work |

Roles remain for Rathishan and Anusikan to choose. No teammate work is assumed complete.
See [the foundation hand-off](docs/two-player-foundation.md) for map resources,
protocol changes, test coverage and the next integration sequence.

## Git workflow

Work on a feature branch, test, open a pull request and get teammate review before
merging into `main`. Preserve existing changes before updating branches; do not
replace the repository with the older ZIP. Keep `main` runnable.
