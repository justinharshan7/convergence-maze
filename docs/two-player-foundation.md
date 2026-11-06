# Two-player foundation hand-off

## Key and gate integration contract

The current integration supports keys 1-9 on both routes with 18 distinct prompts
assigned once per server GameState through the existing QuestionBank. Answers remain
server-side. GameState owns pending interactions, answer eligibility, collection and
gate checks; ClientHandler only dispatches and routes results. NetworkClient and
GameConfig are unchanged. Networking/features owners should retain these interfaces
when adding later milestones; their individual teammate assignments remain undecided.

- Existing: `QUESTION <id> KEY <prompt>`, `ANSWER <id> <text>`,
  `KEY_FOUND <route> <number>`, `GATE_OPEN <route> <gateNumber 1-3>`.
- Retained from Gate 1: `CANCEL <id>` and requester-only
  `INTERACTION <id-or-> <status> <message>`.
- Statuses: RETRY (same active ID and prompt, unlimited, no time penalty), CANCELLED,
  STALE, UNSUPPORTED, EMPTY and COLLECTED. Successful movement emits CANCELLED with
  `-` and invalidates any pending interaction. Blocked movement does not cancel.
- IDs are interaction tokens, distinct from stable key/question assignments. A stale
  answer or cancellation cannot affect a newer interaction. Reward events go only
  to the route; refreshed VIEW renders collected keys and open gates as floor.
- `GameState.interact/answer/cancel` return typed `Interaction` results. Answer text
  is checked using QuestionBank.check; handlers and UI contain no reward rules.
- No wire fields, Protocol constants, GameConfig values or UI changes are needed for
  gates 2-3. The game-owned `Interaction.openedGate()` accessor returns the gate
  opened by a reward, or zero. ClientHandler forwards it without calculating key groups.
  Networking/features owners should keep this contract when extending interactions.

Gate 1 requires this route's explicit keys {1,2,3}; Gate 2 requires {4,5,6};
Gate 3 requires {7,8,9}. A total count or the other route's keys cannot unlock a gate.
Clues remain explicitly unsupported. Map resources and MazePanel rendering are unchanged.

## Visibility and update-routing responsibility

Harshan owns the visibility rules and recipient requirements for gameplay updates,
alongside the map, progression and UI. The networking owner retains ownership of
GameServer, ClientHandler and NetworkClient and coordinates their routing/wiring with
Harshan. This does not move transport logic into GameState or gameplay rules into Swing.

Current routing matches the implementation:

- `GameState.viewFor()` supplies a masked 5 x 5 view for one player. JOIN, successful
  movement, trap return and key collection send that player an authoritative VIEW.
- QUESTION and INTERACTION feedback go only to the requesting socket; answers are
  checked server-side and never included in those messages.
- KEY_FOUND and GATE_OPEN go only to the collecting route. All three gate numbers
  use the same routing, and the collector receives a refreshed floor view.
- `visiblePlayersFor()` controls centre-only, in-range positions. After joins/movement,
  `refreshVisibility()` calls `refreshVisiblePlayers()`, clearing stale positions with
  HIDE_PLAYERS before sending allowed POS updates. Private routes stay hidden.
- Chat and TIME updates are global. TRAP notifications and checkpoint return affect
  the trapped player's route/player; the shared timer loses 60 seconds.

Coordinate future clue hints and round/recovery updates against these recipient rules
before changing shared protocol fields. Clue hints and round/recovery routing are not
implemented yet.

Restart still resets positions only (and invalidates pending interactions), preserving
progress and assignments. Full round reset/new assignments remain future work.
Rebuild server and clients together. No live Swing verification is implied by tests.

## Extension flow and verification checklist

```mermaid
flowchart TD
    A[Inspect Git, ownership and existing code] --> B[Assign 18 distinct stable questions]
    B --> C[Support keys 4-9 on both routes]
    C --> D[Check key sets for Gates 2-3]
    D --> E[Refresh authoritative movement and views]
    E --> F[Run automated tests and diff check]
    F --> G{Checks pass?}
    G -->|No| H[Fix rules, content or tests]
    H --> F
    G -->|Yes| I[Manual IntelliJ checks on both routes]
    I --> J[Review results; commit and push require separate authorization]
```

Implementation:

- [x] Inspect clean feature branch at 76e6f62 and ownership instructions.
- [x] Implement 18 stable assignments and all three route-specific gate groups.
- [x] Retain ownership, position checks, free retries, cancellation and replay rejection.
- [x] Keep authoritative floor views, map layout, rendering and existing UI boundaries.
- [x] Leave clues unsupported and document the shared game/network accessor.

Automated tests:

- [x] Maven verify: 17 tests passed; zero failures, errors or skips.
- [x] git diff --check passed.

Manual tests (recorded from the user's confirmation; no additional checks are implied):

- [x] User confirmed collecting keys 1-9 on route A.
- [x] User confirmed opening Gates 1-3 on route A.
- [x] User confirmed collecting keys 1-9 on route B.
- [x] User confirmed opening Gates 1-3 on route B.
- [ ] Manually check wrong-answer retries, cancellation/reopening and stale submissions.
- [ ] Manually check premature gate blocking, route isolation, floor rendering and passage.
- [ ] Check chat, maze focus, resizing to a 5 x 5 view and trap/checkpoint behavior.
- [ ] Press E on a clue and confirm the unsupported message.

Commit/push (authorized after verification; actual completion is reported in the Git hand-off):

- [ ] Commit the reviewed milestone and focused cleanup after checks pass.
- [ ] Push only feature/harshan-two-player-map without force; review/merge separately.

Verification used IntelliJ's bundled Maven:

```powershell
& 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.2\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' '-Dmaven.repo.local=C:\Users\ABC\.m2\repository' -o verify
git diff --check
```

The initial sandbox attempt could not access the cached JUnit jar during test compilation.
The permitted rerun passed all 17 tests (4 state, 4 key progression, 4 map, 5 socket).
Socket coverage walks all 18 keys and all six gates, checks premature collision and
private prompts, repeats wrong answers without changing time, rejects replays and
checks floor views. State tests additionally collect keys out of order to prove exact
key-set requirements and independent routes. Interaction cancellation/ownership and
the original map, chat, trap and allocation regressions remain covered.

Future changes remain separated: layout/coordinates in maps and Maze/MapObject;
eligibility and rewards in GameState; question content/checking in QuestionBank and
questions.txt; delivery in ClientHandler/Protocol; controls in GameWindow; PNG rendering
in MazePanel with image resources. No artwork is added by this extension.

## Original foundation notes

The original foundation replaced the four-player prototype with two players. Its
key-reward milestone is now extended to all nine keys and three gates on both routes.
Clue rewards, lobby/Ready, countdown, final riddle/win/lose, full round reset and session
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
2. Integrate A-Clue-1 -> B-Choice-1 and the reverse. One submitted answer consumes
   the clue; wrong answer is not a time penalty. Mirror hint directions correctly.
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
