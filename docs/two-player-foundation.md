# Two-player foundation hand-off

## Key, gate and clue integration contract

The current integration supports keys 1-9 and clues 1-3 on both routes with 24 distinct prompts
assigned once per server GameState through the existing QuestionBank. Answers remain
server-side. GameState owns pending interactions, answer eligibility, collection and
gate checks; ClientHandler only dispatches and routes results. GameConfig is unchanged;
NetworkClient's compatible disconnect callback is documented in the sidebar section.
Networking/features owners should retain these interfaces
when adding later milestones; their individual teammate assignments remain undecided.

- Existing: `QUESTION <id> <KEY|CLUE> <prompt>`, `ANSWER <id> <text>`,
  `KEY_FOUND <route> <number>`, `GATE_OPEN <route> <gateNumber 1-3>`.
- Retained from Gate 1: `CANCEL <id>` and requester-only
  `INTERACTION <id-or-> <status> <message>`.
- Statuses: RETRY (same active ID and prompt, unlimited, no time penalty), CANCELLED,
  STALE, EMPTY and COLLECTED. Clues add CLUE_SUBMITTED, CONSUMED,
  UNAVAILABLE and INVALID. Successful movement emits CANCELLED with
  `-` and invalidates any pending interaction. Blocked movement does not cancel.
- IDs are interaction tokens, distinct from stable key/question assignments. A stale
  answer or cancellation cannot affect a newer interaction. Reward events go only
  to the route; refreshed VIEW renders collected keys, open gates and consumed clues as floor.
- `GameState.interact/answer/cancel` return typed `Interaction` results. Answer text
  is checked using QuestionBank.check; handlers and UI contain no reward rules.
- No wire fields, Protocol constants, GameConfig values or UI changes are needed for
  gates 2-3. The game-owned `Interaction.openedGate()` accessor returns the gate
  opened by a reward, or zero. ClientHandler forwards it without calculating key groups.
  Networking/features owners should keep this contract when extending interactions.

Gate 1 requires this route's explicit keys {1,2,3}; Gate 2 requires {4,5,6};
Gate 3 requires {7,8,9}. A total count or the other route's keys cannot unlock a gate.
Key/gate coordinates and tile rendering are unchanged; clue relocation is below.
MazePanel additionally paints the static jar beside visible F as described later.

## One-shot clue contract and direction mapping

Stand on your own combined clue/choice tile and press E.
A-Clue-n guides B-Choice-n, and the reverse.
Each valid nonblank submitted answer consumes that clue, regardless of correctness.
Cancellation, movement away, blank answers and rejected/stale submissions do not consume it.
Keys retain unlimited free wrong-answer retries. Neither clue outcome changes time.

## Cooperative checkpoint contract

All six clues now occupy their matching choices. Coordinates are zero-based row/column:

| Number | Route A | Route B | Former clue tiles, now floor |
|---|---|---|---|
| 1 | (4,3) | (4,43) | (2,2), (2,44) |
| 2 | (16,9) | (16,37) | (17,9), (17,37) |
| 3 | (26,3) | (26,43) | (25,3), (25,43) |

No other geometry changes. Each checkpoint cuts access to its branch key and trap;
both routes can reach successive clues after the previous stage without deadlock.
The existing correct/wrong first-step directions below remain valid.

Maze retains both logical CLUE and CHOICE identities, with CLUE as the physical `?`
and primary interaction/view object. Only the same route/number CLUE-CHOICE pair may
overlap, in either metadata loading order. Unrelated overlaps, duplicates and unmatched
aliases are rejected. `Maze.choiceAt()` finds the logical checkpoint; numbered CHOICE
lookup remains available for trap return. Consumed clues display as floor without losing
their checkpoint identity.

GameState allows entry but blocks departure until the player's own clue is consumed
AND the matching incoming hint exists in accepted server state. These facts are monotonic
for the GameState: either valid answer counts, early hints count, and trap returns cannot
relock a released checkpoint. No co-location, partner presence or delivery acknowledgement
is required for release. Existing unavailable-recipient submission rejection still applies.
Blocked movement does not cancel a pending question. E, answers and chat remain available;
cancellation, blanks, stale/forged or rejected submissions do not release the checkpoint.

Shared protocol addition, requiring coordinated client/server rebuild:

```text
CHECKPOINT <number-or-0> <submitted 0|1> <hintReady 0|1> <released 0|1>
```

The status describes only the recipient's current checkpoint. Number 0 clears the label;
it uses `0 0 0 1` and does not represent a round reset. ClientHandler compares immutable
GameState.Checkpoint snapshots after joins, movement and accepted clues, sending only
changed status to the relevant player. Held movement keys produce no repeated feedback,
chat, cancellation or view messages. HINT remains numbered and contains no correctness.
The separate CheckpointPanel shows whether to answer, wait for the matching hint, or leave;
it does not calculate release rules. Network I/O stays outside the game-state lock.

Position-only restart preserves checkpoint progress through consumed clues and accepted
hints, alongside existing finale progress. Full round reset must clear both retained facts,
pending interactions and final assignments/progress, and reset publication/status caches.
Recovery must restore those facts, positions and pending questions, then synchronise private
CHECKPOINT status, numbered retained HINTs and the final snapshot. No separate mutable
checkpoint release flag or acknowledgement is needed. Global pause, token recovery and
automatic replay remain unfinished networking work.

## Clue feedback and directions

- Answering socket: `INTERACTION <id> CLUE_SUBMITTED Clue submitted. A direction has been sent to your partner.`
  Both outcomes use this same neutral status/message and close the nonmodal panel.
  This replaces the former correctness-revealing statuses; neither player is told correctness.
- Other route only: `HINT At Choice <n>, go <direction>.` It contains no correctness
  flag, answer, opposing position or hidden map data. GameWindow displays it in Notifications.
- Repeated E on a consumed clue: `INTERACTION - CONSUMED <message>`.
- A blank clue answer returns `INVALID`; an unavailable sender/recipient returns
  `UNAVAILABLE`. Both preserve the pending question and clue for a later submission.
- `GameState.Interaction` now carries question kind and an optional immutable Hint.
  `ClientHandler` routes the typed result; gameplay rules stay in GameState/Clue.
  These semantics are documented in shared Protocol; rebuild client/server together.

Directions mean the first step from the recipient's numbered choice in absolute screen
coordinates. Clue.directionFor is keyed by recipient route, not the clue owner's route.
Map tests follow each branch with the original junction blocked, proving the correct
branch reaches the next key and the wrong branch reaches the linked trap.

| Recipient route | Choice | Correct | Wrong |
|---|---|---|---|
| A | 1 | DOWN | RIGHT |
| B | 1 | DOWN | LEFT |
| A | 2 | DOWN | LEFT |
| B | 2 | DOWN | RIGHT |
| A | 3 | RIGHT | DOWN |
| B | 3 | LEFT | DOWN |

Interim disconnect handling is deliberately limited. GameState tracks detected presence;
ClientHandler marks its player unavailable on EOF/error. Submission checks presence and
atomically stores the accepted hint before routing, so a later disconnect cannot erase it.
No network I/O runs under the game-state lock. `hintsForRoute()` returns retained immutable
hint state for future recovery integration. There is no acknowledgement, automatic replay,
token reconnection or delivery guarantee. Undetected disconnects may still race with acceptance.

Confirmed networking milestone (not implemented): after either disconnect is detected,
pause gameplay/timer for BOTH players, reject movement and answer submissions during
the pause, and preserve keys, gates, consumed clues, hints and pending questions.
Allow 30 seconds from detection for server-issued-token reconnection. Resume only after
both clients are connected and synchronised; otherwise end the round and return to the
lobby. Presence updates here do not implement that pause or reset pending questions.

## Shared three-question finale and jar

This replaces the proposed single-riddle finale. Both connected players must have all
three of their own gates open and currently be in the shared centre. Either presses E
on F to open the same session for both. F remains owned by SHARED (-1); GameState
handles it before private-route checks. Final eligibility adds no separate clue-count
check and does not require both players on F; normal traversal requires the checkpoints.
Ordinary 5 x 5 masking and centre-only player visibility remain unchanged.

The existing QuestionBank loads three `FINAL|prompt|answer` entries from questions.txt.
They form a dedicated pool, excluded from the 24 ordinary key/clue assignments.
GameState selects three distinct prompts once; FinalPuzzle stores them and owns shared progress.
Final answers use single ASCII alphabetic words, trimmed and case-insensitive comparison.
Only prompts and answer letter counts are sent; stored answers remain server-side.

Exact line protocol (client and server must be rebuilt together):

```text
FINAL_PROGRESS <sessionId> <completed> <total>
FINAL_PUZZLE <sessionId> <questionId> <completed> <total> <letters> <prompt>
ANSWER <sessionId>:<questionId> <text>
CANCEL <sessionId>:<questionId>
INTERACTION <sessionId>:<questionId> <status> <message>
WIN <sessionId> Congratulations! The gate to a world of wonders is open. Your adventure begins!
```

- Total is 3. Session IDs are server-generated UUID-based tokens; question IDs are
  q1, q2 and q3. The combined answer token binds both identities. A new token is required
  after every correct answer; stale simultaneous submissions cannot advance the next question.
- FINAL_PROGRESS and FINAL_PUZZLE are broadcast together on opening/reopening and each
  correct nonterminal answer. The terminal update is FINAL_PROGRESS at 3/3 followed by
  one WIN per client. No fourth question is sent.
- Feedback goes to the submitter: FINAL_OPEN, FINAL_ADVANCED, FINAL_WON, RETRY,
  INVALID, STALE, NOT_READY or FINISHED. RETRY keeps the same question without delay
  or a time penalty. INVALID rejects nonalphabetic/multiple-word input without advancement.
- Eligibility is rechecked on submissions. A disconnected or out-of-centre player makes
  submissions NOT_READY, retaining assignments/progress. This is not global disconnect pause.
- CANCEL closes only the local panel and preserves progress. Either player can reopen
  the current shared question through E on F when eligible.
- At 3/3, GameState blocks movement and further answers; chat remains available. Both
  panels show the exact WIN message above. No post-victory lobby/reset is implemented.

Only allocated player connections receive final frames; unjoined sockets receive none.
GameState serialises question validation and progress mutations. FinalPuzzle.Snapshot
is immutable and contains no answer. GameServer.publishFinal serialises final frames,
suppresses delayed snapshots with lower progress and emits victory only once. Network
I/O occurs after the game-state lock is released. GameWindow also rejects regressing
progress and preserves typed text when the same question is reopened remotely.

Narrow integration hooks: GameState.finalEligible(), finalSnapshot(), isWon() and
outcome() (ACTIVE/WON). This outcome is deliberately not a replacement for lobby/round
phases. Future timer integration must keep normal active-play countdown running during
final questions and react to terminal outcome. Future recovery must restore the session,
current question and jar progress alongside keys, gates, clues, hints and pending state.
No countdown, lobby or recovery system is added here.

Position-only restart retains final assignments/progress and victory. A future full
round reset must recreate final assignments/session, clear progress/outcome and reset
GameServer's final-publication tracking, along with ordinary progression and questions.

JarIndicator is a separate static renderer for empty, one-third, two-thirds and full,
with numeric 0/3-3/3 progress. MazePanel paints it on an unoccupied visible floor beside
F, only while F is present in the server-provided view. It never consults the whole map,
occupies hidden tiles or replaces a player marker. If no suitable visible floor is
available, the decoration is omitted; the question panel still shows numeric progress.
The timer and checkpoint feedback share one compact header row, with no jar reservation.
Question controls sit below the maze beside chat. MazePanel scales and centres the largest
square in the remaining width/height; markers, labels and jar scale together. Blank side
backgrounds remain available for future brick artwork, with no textures added here.
Detailed jar-fill and gate-opening animations are deferred
to the visuals milestone. No other world or new map is built.

## Notifications and Team Chat sidebar

GameWindow keeps the existing 220-pixel sidebar width and available height. A vertical
JSplitPane places Notifications above Team Chat, initially about one-third/two-thirds,
with an adjustable divider and 80/120-pixel section minimums. The frame minimum height
reserves those minima and the compact header. No maze/header space is added for notices;
the responsive centred square, question controls, checkpoint label and in-view jar remain.

NotificationPanel contains gameplay/connection history. ChatPanel retains player chat,
with Enter and Send sharing one submission action below its history. MessageHistory
shares wrapping/scroll behaviour without sharing documents or scroll positions. Appends
follow the bottom only when the reader was there and has not moved before the deferred
scroll; reading older entries does not get interrupted. Histories last for the window's
lifetime and are not capped or persisted to disk.

GameWindow routes by protocol type, never by displayed words:

| Destination | Existing message types |
|---|---|
| Notifications | HINT, KEY_FOUND, GATE_OPEN, TRAP, INTERACTION, WIN, WELCOME, FULL |
| Team Chat | CHAT only, retaining the server's player-name/text formatting |
| Existing controls | VIEW/POS/HIDE_PLAYERS, TIME, QUESTION, CHECKPOINT, FINAL_PROGRESS/FINAL_PUZZLE |

Existing movement-generated CANCELLED feedback remains suppressed to avoid flooding.
Each history entry is appended once to its destination; there is no local chat echo.
Interaction feedback still updates the question controls where appropriate. Numbered
hints remain in notification history, and neutral clue feedback is unchanged.

Client-only networking coordination: NetworkClient.connect gains an optional Runnable
onDisconnect callback, called once on detected EOF/error. Its previous overload remains
compatible. GameWindow posts that callback on the Swing event thread into Notifications,
and reports initial connection failure there. This adds no protocol command or gameplay
state and does not implement heartbeat detection, pause, token recovery or reconnection.
The networking owner should preserve the callback when integrating recovery. Live
disconnect/focus/routing checks remain manual; automated component checks are not GUI tests.

## Development-only answer shortcuts

ServerOptions parses the optional numeric port and explicit `--dev-shortcuts` flag,
in either order. Default is OFF, including GameServer's no-argument/port constructors
and QuestionBank's no-argument constructor. Unknown, duplicate and invalid options fail.
The flag is not in shared GameConfig, the wire protocol or a client setting.
GameServer injects a configured QuestionBank and prints a startup TEST MODE warning.

Only when enabled, QuestionBank.check accepts exactly `qqq` after trimming; uppercase,
extra letters and extra words do not trigger it. Normal answer comparison remains intact.
GameState still validates the player, route, tile, pending ID, availability and unconsumed
state before checking an ordinary answer. Final answers still require the current session
and question, both connected players in the centre and every route gate. Successful
answers use the same reward/hint/final advancement code; concurrent or stale submissions
cannot duplicate rewards or skip a final question. No answers or shortcut controls go
to clients. A shortcut clue produces the correct direction but only neutral feedback.

IntelliJ steps (available now):

1. Open Run > Edit Configurations. Create/keep a normal Application named `Server - Normal`,
   main class `com.convergence.server.GameServer`, module classpath for this Maven project,
   working directory the project root, and empty Program arguments.
2. Duplicate it as `Server - TEST MODE shortcuts`; set Program arguments to `--dev-shortcuts`.
   Stop any server already using port 5000 before starting it. Confirm the TEST MODE warning.
3. Run ClientMain twice, allowing multiple instances: `127.0.0.1 PlayerA` and
   `127.0.0.1 PlayerB`. Walk the normal routes, press E and answer `qqq` at each object.
   Cooperate at checkpoints. Finish both routes, enter the centre and press E on F.
   Answer each of the three current final questions separately; no question is skipped.
4. To disable, stop the test server and both clients, then run `Server - Normal` with
   empty arguments and fresh clients. Use normal mode for full gameplay checks,
   the assessed demo and submission. Do not distribute an enabled test configuration.

## Finale preview inspection and proposal (not implemented)

ClientHandler marks disconnected players unavailable and removes only the handler.
GameState keeps their slots, progress, hints and final state; JOIN allocates new players
and has no name/token reattachment. Restarting a client therefore does not restore that
player. With two allocated slots, a replacement receives FULL. Restarting the server
clears everything. Position-only restart is not exposed as a client recovery command.

The smallest proposed preview is a separate, default-off server launch option
`--dev-finale-preview`. It is NOT accepted by the current parser and must not be used yet.
Proposed files: ServerOptions and GameServer for explicit launch/warning; a narrow
GameState.prepareFinalePreview hook for authoritative seeding; ClientHandler/GameServer
for synchronising both initial VIEW/status snapshots after the second real JOIN; this
hand-off and focused state/socket tests. Coordinate networking and game owners.

After two actual players join, the proposed hook would use existing question assignments,
interact/answer services and server-held answers to complete keys/clues for both routes,
then place A on F (6,23) and B on shared floor (6,24). No fake connection, forced gate
flag, alternate question bank or network cheat command is needed. Clues produce retained
hints and checkpoint release through ordinary rules. Final progress remains 0/3 and
unopened until E; all three final questions and eligibility checks stay interactive.

If separately authorised and implemented, beginner launch steps would be: duplicate
`Server - Normal` as `Server - TEST MODE finale preview`, set Program arguments to
`--dev-finale-preview`, stop old processes, start that server, then start both normal
clients. After the second JOIN, press E on F and answer the three questions. Restart
all three processes after client UI changes; this is a fresh scenario, not reconnection.
Its startup warning must clearly say TEST MODE. Do not create this run configuration yet.

This preview would exercise finale/UI only, skipping traversal, traps and normal clue/key
answering. It would not replace full gameplay testing, preserve a closed client's session,
or implement pause, token reconnection, lobby or full reset. The implemented `qqq` shortcut
only saves answer lookup; it does not perform this seeding or teleport players near F.

## Visibility and update-routing responsibility

Harshan owns the visibility rules and recipient requirements for gameplay updates,
alongside the map, progression and UI. The networking owner retains ownership of
GameServer, ClientHandler and NetworkClient and coordinates their routing/wiring with
Harshan. This does not move transport logic into GameState or gameplay rules into Swing.

Current routing matches the implementation:

- `GameState.viewFor()` supplies a masked 5 x 5 view for one player. JOIN, successful
  movement, trap return, key collection and clue consumption send an authoritative VIEW.
- QUESTION and INTERACTION feedback go only to the requesting socket; answers are
  checked server-side and never included in those messages.
- KEY_FOUND and GATE_OPEN go only to the collecting route. All three gate numbers
  use the same routing, and the collector receives a refreshed floor view.
- HINT goes only to the other route; both clue outcomes give the owner neutral acknowledgement.
- CHECKPOINT goes only to the affected player when their current checkpoint status changes.
- `visiblePlayersFor()` controls centre-only, in-range positions. After joins/movement,
  `refreshVisibility()` calls `refreshVisiblePlayers()`, clearing stale positions with
  HIDE_PLAYERS before sending allowed POS updates. Private routes stay hidden.
- Chat and TIME updates are global. TRAP notifications and checkpoint return affect
  the trapped player's route/player; the shared timer loses 60 seconds.

Coordinate future round/recovery updates against these recipient rules before changing
shared protocol fields. Full round/recovery routing remains unfinished.

Restart still resets positions only (and invalidates pending interactions), preserving
progress, clue consumption, accepted hints and assignments. Full reset/new assignments
remain future work; consumption lasts for the current GameState.
Rebuild server and clients together. No live Swing verification is implied by tests.

## Extension flow and verification checklist

```mermaid
flowchart TD
    A[Inspect Git, ownership and preserve local finale] --> B[Relocate clues; validate combined identities]
    B --> C[Block departure using consumed clue and retained hint]
    C --> D[Route private checkpoint changes; show persistent label]
    D --> E[Preserve keys, gates, privacy and three-question finale]
    E --> N[Neutral clue acknowledgement; explicit server-only development shortcut]
    N --> F[Run automated tests and diff check]
    F --> G{Checks pass?}
    G -->|No| H[Fix rules, content or tests]
    H --> F
    G -->|Yes| I[Manual IntelliJ checks on both routes]
    I --> J[Authorised feature commit and push; user reviews and merges separately]
```

Implementation:

- [x] Inspect feature branch at 146ca66 and ownership instructions; preserve local finale work.
- [x] Implement 24 stable assignments while retaining all key/gate groups.
- [x] Retain ownership, position checks, free retries, cancellation and replay rejection.
- [x] Keep authoritative floor views, all other geometry, rendering and UI boundaries.
- [x] Consume clues once; route neutral acknowledgement and other-player numbered hints.
- [x] Verify all six direction mappings against map branches.
- [x] Reject unavailable recipients without consumption; retain accepted hints.
- [x] Document shared semantics and future networking pause/recovery requirements.
- [x] Fix shared-F ownership handling without changing the map.
- [x] Select three distinct stable final questions from a separate category.
- [x] Revalidate eligibility and reject stale/duplicate answers before advancement.
- [x] Broadcast shared progress, blanks and one victory; keep chat available.
- [x] Keep static jar rendering separate and expose narrow future integration hooks.
- [x] Relocate all six clues and retain matching choice identities with validated overlaps.
- [x] Block departure until both retained facts exist; preserve pending questions on blocked moves.
- [x] Send deduplicated private CHECKPOINT status and display it in a separate UI component.
- [x] Preserve checkpoint release through trap returns and position-only restart.
- [x] Replace clue correctness statuses/text with neutral CLUE_SUBMITTED acknowledgement.
- [x] Keep qqq server-only, default-off and explicit through --dev-shortcuts; retain validation.
- [x] Document normal/test IntelliJ launch steps and the unimplemented finale-preview proposal.
- [x] Separate Notifications and Team Chat at the existing sidebar width with a draggable divider.
- [x] Reuse wrapped histories with independent scrolling, conditional following and Enter/Send.
- [x] Route game/connection notices by protocol type; keep player CHAT formatting and privacy.

Automated tests:

- [x] Checkpoint Maven verify: 38 tests passed; zero failures, errors or skips.
- [x] Checkpoint git diff --check passed.
- [x] Responsive-layout follow-up: Maven verify still passes all 38 tests.
- [x] Headless offscreen paints verify centred square bounds at 900x400, 400x900,
      800x800 and 250x180, blank margins, F-only jar and all four jar fill states.
- [x] Headless component checks verify one-line checkpoint height and hiding when inactive.
- [x] Neutral-clue/shortcut Maven verify: 46 tests passed; zero failures, errors or skips.
- [x] Neutral-clue/shortcut git diff --check passed.
- [x] Sidebar Maven verify: 50 tests passed; zero failures, errors or skips.
- [x] Sidebar git diff --check passed.

Manual tests (recorded from the user's confirmation; no additional checks are implied):

- [x] User confirmed collecting keys 1-9 on route A.
- [x] User confirmed opening Gates 1-3 on route A.
- [x] User confirmed collecting keys 1-9 on route B.
- [x] User confirmed opening Gates 1-3 on route B.
- [x] User confirmed clue interaction works manually, without specifying all scenarios.
- [x] User reported tested gameplay working and maze size correct for this milestone.
- [x] User confirmed the sidebar layout and adjustable divider.
- [ ] Manually check wrong-answer retries, cancellation/reopening and stale submissions.
- [ ] Manually check premature gate blocking, route isolation, floor rendering and passage.
- [ ] Check chat, maze focus, resizing to a 5 x 5 view and trap/checkpoint behavior.
- [ ] Confirm hints, rewards, traps, neutral feedback, connection notices and victory appear
      only in Notifications; player messages appear only in Team Chat, once per message.
- [ ] Scroll each history independently; check word wrapping, follow-at-bottom and no jump
      while reading older entries, including messages containing words such as hint/trap.
- [ ] Drag the divider and resize the window; verify section minimums and the unchanged
      sidebar width, compact header and largest centred maze with question controls shown/hidden.
- [ ] Send chat using Enter and Send; type WASD/arrows in inputs, then click the maze and
      confirm movement focus returns. Check checkpoint feedback and finale/jar displays.
- [ ] At each combined tile, enter freely; verify all departure directions wait for both facts.
- [ ] Check answer/wait/released labels, early numbered hints and no repeated held-key messages.
- [ ] Cancel/reopen, send a blank answer and chat while blocked; confirm no premature release.
- [ ] Release each checkpoint on both routes; enter its trap and leave after returning.
- [ ] On both routes, answer each clue correctly and wrongly in fresh server sessions.
- [ ] Verify only the partner sees the numbered direction; neither player sees correctness.
- [ ] Start with --dev-shortcuts, confirm TEST MODE, and exercise qqq at keys/clues/finale.
- [ ] Restart with empty server arguments; verify qqq gives normal key retry feedback.
- [ ] Check consumed floor views and cancel/reopen before submission.
- [ ] Check unavailable-recipient feedback without consumption; no recovery/pause is claimed.
- [ ] With one route incomplete or one player outside the centre, confirm F reports NOT_READY.
- [ ] Complete both routes, enter the centre, press E on F and compare both panels.
- [ ] Check answer-letter blanks, numeric progress and all four static jar states.
- [ ] Resize with and without question controls; check the centred maze, compact header,
      and jar beside visible F without expanding the authorised 5 x 5 view.
- [ ] Retry wrong answers, cancel/reopen and answer alternately from both clients.
- [ ] Move one player outside the centre, verify rejection, then return and resume progress.
- [ ] At 3/3, verify the exact shared victory message, blocked movement/answers and working chat.

Deferred visual work:

- [ ] Reddish-purple elixir vessel artwork/style near the final puzzle/gate.
- [ ] Detailed animated jar filling (visuals milestone).
- [ ] Gate-opening victory animation (visuals milestone).
- [ ] Brick artwork for the blank side backgrounds; preserve the authorised maze view.
- [ ] Gaming-style messaging, answer controls and panels.
- [ ] PNG artwork and visual polish; no additional world is part of this milestone.

Publication (authorised for this reviewed milestone):

- [x] User authorised verification, review, commit and normal feature-branch push.
- [ ] Pull-request review and manual merge by the user.

Publish only feature/harshan-two-player-map, without force. The requested commit message
is `Add cooperative checkpoints, shared finale and split game sidebar`. Actual commit,
push and final Git results belong in the publication hand-off; authorisation is not
evidence that those steps have already succeeded.

Verification used IntelliJ's bundled Maven:

```powershell
& 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.2\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' "-Dmaven.repo.local=$env:USERPROFILE\.m2\repository" -o verify
git diff --check
```

The sandbox attempt could not access the cached JUnit jar during test compilation.
The permitted checkpoint verify run passed 38 tests: 5 checkpoint, 6 clue, 5 finale,
4 game-state, 4 key progression, 4 map and 10 socket tests. The first checkpoint run
found an obsolete trap-test partner-position expectation after cooperative traversal;
it was corrected before the passing run. The prior finale run passed 32 tests.
The agent performed no live Swing or
manual finale checks. The user previously confirmed
clue interaction works manually; the individual scenarios above remain unchecked.
The responsive-layout follow-up also passed Maven verify and git diff --check.
A temporary Java harness run with `java '-Djava.awt.headless=true' -cp target/classes`
painted MazePanel into BufferedImages on the Swing event thread and checked bounds,
blank margins, visible-F jar placement/fill and compact checkpoint visibility/height.
These were automated offscreen checks, not live window, focus or visual testing.
Socket coverage walks all 18 keys and all six gates, checks premature collision and
private prompts, repeats wrong answers without changing time, rejects replays and
checks floor views. State tests additionally collect keys out of order to prove exact
key-set requirements and independent routes. Interaction cancellation/ownership and
the original map, chat, trap and allocation regressions remain covered.
Clue tests cover both outcomes for all six mappings, one-shot consumption, concurrent
submissions, 24 distinct assignments, stable cancellation/reopening, stale/forged/off-tile
and blank rejection, unavailable recipients and retained hints after a delivery race.
Socket tests assert the other player's exact HINT line with no preceding correctness
message and show both clue outcomes leave time unchanged before a trap deducts 60 seconds.
Finale tests cover all six gate prerequisites, shared-F access, both connected players
in the centre, distinct category assignments, blanks, retries, cancellation/reopening,
progress preservation through eligibility loss and position reset, stale/session IDs and
concurrent answers. The real-socket finale test traverses both routes, rejects early F,
checks free retries/time, alternates answerers, races the final answer, verifies one WIN
per client, blocks post-victory movement/answers and retains chat. Unjoined sockets receive
neither final prompts nor outcomes.

Checkpoint coverage includes loading order and overlap validation, all six unavoidable
checkpoints and floor relocations, both required facts, both clue outcomes, early hints,
blocked movement retaining pending questions, invalid/cancelled submissions, release
after trap return, and position-only restart. Real socket traversal cooperates at each
checkpoint before continuing keys/gates/finale. Dedicated socket checks assert exact
private status transitions, chat while blocked and no held-key status/cancellation flood.

The neutral-clue/shortcut extension passes 46 tests: the prior 38 plus four shortcut
state/service tests, two server-option tests and two socket tests. Both clue outcomes
assert the identical status and exact neutral text while checking the selected direction.
Shortcut tests cover disabled/default mode, exact trimmed matching, ordinary answers,
ownership, off-tile/cancelled/stale IDs, unavailable recipients, final eligibility,
concurrent exactly-once progress and the startup warning. Real sockets traverse both
routes using qqq, reject client-side enable attempts on a normal server and complete
all three interactive final questions. No live UI checks were performed for this extension.

The sidebar extension passes Maven verify with 50 tests: the existing 46 plus four
offscreen SidebarTest cases on the Swing event thread. They verify separate wrapped
histories, follow-at-bottom versus older reading, deferred user-scroll protection,
Enter/Send with no local echo, titles, fixed preferred width, initial split ratio and
usable divider limits. The initial test selected a scrollbar arrow instead of Send;
the selector was corrected before the passing run. git diff --check passed. No live
Swing, mouse-divider, keyboard-focus or end-to-end client routing checks were performed.

Future changes remain separated: layout/coordinates in maps and Maze/MapObject;
eligibility and rewards in GameState; question content/checking in QuestionBank and
questions.txt; delivery in ClientHandler/Protocol; controls in GameWindow; PNG rendering
in MazePanel with image resources. No artwork is added by this extension.

## Original foundation notes

The original foundation replaced the four-player prototype with two players. Its
key-reward milestone is now extended to all nine keys and three gates on both routes.
Lobby/Ready, countdown, loss handling, full round reset and session
recovery remain unfinished. The original notes below describe map and wire foundations;
the current integration contract and checklist above describe the working progression.

## Fixed map

![Two-player tile layout](map-layout.svg)

- `src/main/resources/maps/convergence.txt`: 35 rows × 47 columns. `#` is a wall,
  `.` a private corridor, `+` shared central floor, `A/B` spawns, `K/G/?/H/T/F`
  keys/gates/clues/choices/traps/final puzzle. `+` is rendered as ordinary floor.
  Combined clue/choices use `?`; `H` remains their logical metadata identity.
- `objects.csv`: `route,type,number,row,column`; route `0` = A, `1` = B, `-1` = shared.
  Coordinates are zero-based. `MapObject.id()` provides IDs such as `A-KEY-1`.
- A occupies the left side, B the horizontal mirror, and only `+` / `F` belong to the
  shared centre. `Maze.permits` enforces route ownership for both movement and views.
- This is a tile interpretation of the supplied drawing, not a pixel transcription:
  key/clue labels beside corridors become accessible tiles as agreed with Harshan.
  The order and trap branches are retained. Review visually before polishing artwork.

| Stage | A route | Implemented gate dependency (same on mirrored B route) |
|---|---|---|
| 1 | Spawn (2,3); key 1; clue/choice 1 (4,3), trap to the right; keys 2–3; gate 1 (10,8) | Keys 1–3 |
| 2 | Key 4; clue/choice 2 (16,9), trap to the left; keys 5–6; gate 2 (22,6) | Keys 4–6 |
| 3 | Key 7; clue/choice 3 (26,3), trap downwards; keys 8–9; gate 3 (32,17) | Keys 7–9 |
| Centre | Corridor rises from gate 3 to the shared area, rows 5–8, columns 19–27; F at (6,23) | Both complete routes and connected players in the centre unlock the shared three-question finale |

Mirror any A column as `46 - column` for B, including left/right hint directions.
Trap numbers map directly to the corresponding choice number on that route.
Gate rewards are intentionally not exposed as an arbitrary client command. Questions
must first validate player, object, question and answer server-side before unlocking.

## Wire changes in this milestone

Existing line-based command names remain. All server/client sources must be rebuilt
together because `VIEW` now carries numbered tile symbols:

| Symbol | Meaning |
|---|---|
| `1`–`9` | Keys 1–9 |
| `a`–`c` | Gates 1–3 |
| `d`–`f` | Clues 1–3 |
| `H`, `T`, `F` | Choice, trap, final puzzle |

`TileType.kind` and `number` decode these for Swing. Object answers never go in a view.
`HIDE_PLAYERS` (no arguments) clears cached partner positions before fresh `POS` lines.
Only players who are both in the shared centre and within the 5 x 5 range receive
one another's positions. Views always mask the other private route even from the centre.
`WELCOME id team` retains `0=A` / `1=B`; `FULL` now means two allocated slots.

## Remaining integration work

1. Preserve the key/gate contract above and coordinate new Ready/round-phase interfaces.
   Do not duplicate game-rule checks in the UI or `ClientHandler`.
2. Integrate retained hints, detected presence and pending questions into networking's
   coordinated pause, token recovery and synchronisation lifecycle described above.
3. Add Ready/round state and countdown, then full reset and
   heartbeat + 30-second recovery. Do not claim those are implemented by this foundation.

The old two-player-on-each-team logic is removed. Client disconnects still leave a
reserved entry without a recovery mechanism; restart this exploration server between
sessions. Do not add unconditional slot removal now and later assume recovery retains it.

## Validation

`mvn verify` compiles Java 17-compatible classes and packages resources, then runs:

- Map tests: all numbered counts, mirrored geometry, outer walls, gate-stage reachability,
  accessible clues/keys, no gate bypasses, reachable final area with hypothetical open gates,
  and no opposing-route tiles in any legal 5 x 5 view.
- Game-state tests: simultaneous allocation gives exactly one route each; rejected third
  player; movement/ownership/closed gates; all six trap/checkpoint mappings; position reset;
  centre-only position visibility; all 18 distinct key questions; exact gate key sets even
  out of order; premature collision, independent routes, replay rejection and floor views.
- Real socket tests: isolated server subprocess on a temporary port, two joins and third
  rejection, ignored duplicate JOIN, global chat, movement/privacy, trap return with exactly
  60 seconds deducted, concurrent joins respecting capacity, all nine keys/three gates on
  both routes, private prompts, stable free retries, cancellation and forged/stale IDs.

The tests do not prove Swing visual interaction, Windows LAN connectivity, or future
question/lifecycle/reconnect behavior. Test the UI locally in IntelliJ and run the LAN
check on two laptops before the demonstration. JUnit 4.13.2 is test-only; the running
game has no new third-party dependency.
