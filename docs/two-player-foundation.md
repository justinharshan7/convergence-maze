# Two-player foundation hand-off

## Key, gate and clue integration contract

The current integration supports keys 1-9 and clues 1-3 on both routes with 24 distinct prompts
assigned once per server GameState through the existing QuestionBank. Answers remain
server-side. GameState owns pending interactions, answer eligibility, collection and
gate checks; ClientHandler only dispatches and routes results. NetworkClient and
GameConfig are unchanged. Networking/features owners should retain these interfaces
when adding later milestones; their individual teammate assignments remain undecided.

- Existing: `QUESTION <id> <KEY|CLUE> <prompt>`, `ANSWER <id> <text>`,
  `KEY_FOUND <route> <number>`, `GATE_OPEN <route> <gateNumber 1-3>`.
- Retained from Gate 1: `CANCEL <id>` and requester-only
  `INTERACTION <id-or-> <status> <message>`.
- Statuses: RETRY (same active ID and prompt, unlimited, no time penalty), CANCELLED,
  STALE, EMPTY and COLLECTED. Clues add CLUE_CORRECT, CLUE_WRONG, CONSUMED,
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
Map resources and MazePanel rendering are unchanged.

## One-shot clue contract and direction mapping

Stand on your own clue and press E. A-Clue-n guides B-Choice-n, and the reverse.
Each valid nonblank submitted answer consumes that clue, regardless of correctness.
Cancellation, movement away, blank answers and rejected/stale submissions do not consume it.
Keys retain unlimited free wrong-answer retries. Neither clue outcome changes time.

- Answering socket: `INTERACTION <id> CLUE_CORRECT <message>` or
  `INTERACTION <id> CLUE_WRONG <message>`. Both close the nonmodal question panel.
- Other route only: `HINT At Choice <n>, go <direction>.` It contains no correctness
  flag, answer, opposing position or hidden map data. GameWindow displays it in chat.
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
- HINT goes only to the other route; the clue owner alone receives correctness feedback.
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
    A[Inspect Git, ownership and existing code] --> B[Assign 24 distinct stable questions]
    B --> C[Validate all six recipient direction pairs against map branches]
    C --> D[Consume valid clue submissions and retain accepted hints]
    D --> E[Route private results and hints; refresh authoritative views]
    E --> F[Run automated tests and diff check]
    F --> G{Checks pass?}
    G -->|No| H[Fix rules, content or tests]
    H --> F
    G -->|Yes| I[Manual IntelliJ checks on both routes]
    I --> J[Review results; commit and push require separate authorization]
```

Implementation:

- [x] Inspect clean feature branch at 2ae2f13 and ownership instructions.
- [x] Implement 24 stable assignments while retaining all key/gate groups.
- [x] Retain ownership, position checks, free retries, cancellation and replay rejection.
- [x] Keep authoritative floor views, map layout, rendering and existing UI boundaries.
- [x] Consume clues once; route private correctness and other-player hints.
- [x] Verify all six direction mappings against map branches.
- [x] Reject unavailable recipients without consumption; retain accepted hints.
- [x] Document shared semantics and future networking pause/recovery requirements.

Automated tests:

- [x] Final Maven verify: 26 tests passed, zero failures, errors or skips.
- [x] Final git diff --check passed.

Manual tests (recorded from the user's confirmation; no additional checks are implied):

- [x] User confirmed collecting keys 1-9 on route A.
- [x] User confirmed opening Gates 1-3 on route A.
- [x] User confirmed collecting keys 1-9 on route B.
- [x] User confirmed opening Gates 1-3 on route B.
- [x] User confirmed clue interaction works manually, without specifying all scenarios.
- [ ] Manually check wrong-answer retries, cancellation/reopening and stale submissions.
- [ ] Manually check premature gate blocking, route isolation, floor rendering and passage.
- [ ] Check chat, maze focus, resizing to a 5 x 5 view and trap/checkpoint behavior.
- [ ] On both routes, answer each clue correctly and wrongly in fresh server sessions.
- [ ] Verify only the other player sees the numbered direction; only the owner sees correctness.
- [ ] Check consumed floor views and cancel/reopen before submission.
- [ ] Check unavailable-recipient feedback without consumption; no recovery/pause is claimed.

Commit/push (authorized after verification; completion is recorded in the Git hand-off):

- [ ] Commit the reviewed clue milestone after checks pass.
- [ ] Push only feature/harshan-two-player-map without force; review/merge separately.

Verification used IntelliJ's bundled Maven:

```powershell
& 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.2\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' '-Dmaven.repo.local=C:\Users\ABC\.m2\repository' -o verify
git diff --check
```

The initial sandbox attempt could not access the cached JUnit jar during test compilation.
The final permitted Maven verify run passed 26 tests: 6 clue, 4 state, 4 key progression,
4 map and 8 socket tests. The agent performed no live Swing checks. The user confirmed
clue interaction works manually; the individual scenarios above remain unchecked.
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

Future changes remain separated: layout/coordinates in maps and Maze/MapObject;
eligibility and rewards in GameState; question content/checking in QuestionBank and
questions.txt; delivery in ClientHandler/Protocol; controls in GameWindow; PNG rendering
in MazePanel with image resources. No artwork is added by this extension.

## Original foundation notes

The original foundation replaced the four-player prototype with two players. Its
key-reward milestone is now extended to all nine keys and three gates on both routes.
Lobby/Ready, countdown, final riddle/win/lose, full round reset and session
recovery remain unfinished. The original notes below describe map and wire foundations;
the current integration contract and checklist above describe the working progression.

## Fixed map

![Two-player tile layout](map-layout.svg)

- `src/main/resources/maps/convergence.txt`: 35 rows × 47 columns. `#` is a wall,
  `.` a private corridor, `+` shared central floor, `A/B` spawns, `K/G/?/H/T/F`
  keys/gates/clues/choices/traps/final puzzle. `+` is rendered as ordinary floor.
- `objects.csv`: `route,type,number,row,column`; route `0` = A, `1` = B, `-1` = shared.
  Coordinates are zero-based. `MapObject.id()` provides IDs such as `A-KEY-1`.
- A occupies the left side, B the horizontal mirror, and only `+` / `F` belong to the
  shared centre. `Maze.permits` enforces route ownership for both movement and views.
- This is a tile interpretation of the supplied drawing, not a pixel transcription:
  key/clue labels beside corridors become accessible tiles as agreed with Harshan.
  The order and trap branches are retained. Review visually before polishing artwork.

| Stage | A route | Implemented gate dependency (same on mirrored B route) |
|---|---|---|
| 1 | Spawn (2,3); clue 1 beside it; key 1; choice 1 (4,3), trap to the right; keys 2–3; gate 1 (10,8) | Keys 1–3 |
| 2 | Key 4; choice 2 (16,9), trap to the left; clue 2; keys 5–6; gate 2 (22,6) | Keys 4–6 |
| 3 | Key 7; clue 3; choice 3 (26,3), trap downwards; keys 8–9; gate 3 (32,17) | Keys 7–9 |
| Centre | Corridor rises from gate 3 to the shared area, rows 5–8, columns 19–27; F at (6,23) | Reachable after Gate 3; final puzzle and joint completion checks remain unfinished |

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
3. Add Ready/round state and countdown, then final riddle/reset and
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
