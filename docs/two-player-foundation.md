# Two-player foundation hand-off

## Key-to-Gate-1 integration contract

The current integration supports keys 1-3 on both routes with six distinct prompts
assigned once per server GameState through the existing QuestionBank. Answers remain
server-side. GameState owns pending interactions, answer eligibility, collection and
gate checks; ClientHandler only dispatches and routes results. NetworkClient and
GameConfig are unchanged. Networking/features owners should retain these interfaces
when adding later milestones; their individual teammate assignments remain undecided.

- Existing: `QUESTION <id> KEY <prompt>`, `ANSWER <id> <text>`,
  `KEY_FOUND <route> <number>`, `GATE_OPEN <route> 1`.
- Added: `CANCEL <id>` and requester-only
  `INTERACTION <id-or-> <status> <message>`.
- Statuses: RETRY (same active ID and prompt, unlimited, no time penalty), CANCELLED,
  STALE, UNSUPPORTED, EMPTY and COLLECTED. Successful movement emits CANCELLED with
  `-` and invalidates any pending interaction. Blocked movement does not cancel.
- IDs are interaction tokens, distinct from stable key/question assignments. A stale
  answer or cancellation cannot affect a newer interaction. Reward events go only
  to the route; refreshed VIEW renders collected keys/open Gate 1 as floor.
- `GameState.interact/answer/cancel` return typed `Interaction` results. Answer text
  is checked using QuestionBank.check; handlers and UI contain no reward rules.

Restart still resets positions only (and invalidates pending interactions), preserving
progress and assignments. Full round reset/new assignments remain future work.
Rebuild server and clients together. No live Swing verification is implied by tests.

## Original foundation notes

This milestone changes the previous four-player prototype. It does not implement
lobby/Ready, puzzle rewards, countdown or session recovery. Neither teammate had
started work when this change was prepared; shared/server edits here are the minimum
needed to run the new map and allocation together.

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

| Stage | A route | Gate dependency for the next milestone |
|---|---|---|
| 1 | Spawn (2,3); clue 1 beside it; key 1; choice 1 (4,3), trap to the right; keys 2–3; gate 1 (10,8) | Keys 1–3 |
| 2 | Key 4; choice 2 (16,9), trap to the left; clue 2; keys 5–6; gate 2 (22,6) | Keys 4–6 |
| 3 | Key 7; clue 3; choice 3 (26,3), trap downwards; keys 8–9; gate 3 (32,17) | Keys 7–9 |
| Centre | Corridor rises from gate 3 to the shared area, rows 5–8, columns 19–27; F at (6,23) | Both routes complete before final puzzle |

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

## What to build next, together

1. Agree exact methods and wire fields for interaction results, question IDs, Ready,
   and round phase. Do not duplicate game-rule checks in the UI or `ClientHandler`.
2. Features owner prepares validated question IDs/prompts and server-only answer checks.
   Harshan implements pending interactions and reward eligibility in `GameState`;
   networking owner dispatches `INTERACT/ANSWER` and routes resulting messages.
3. Integrate one key, then keys 1–3 and gate 1, with unlimited wrong-key retries and
   exactly-once rewards. Redraw collected keys/open gates from authoritative state.
4. Integrate A-Clue-1 -> B-Choice-1 and the reverse. One submitted answer consumes
   the clue; wrong answer is not a time penalty. Mirror hint directions correctly.
5. Add Ready/round state and countdown, expand stages, then final riddle/reset and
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
  centre-only position visibility.
- Real socket tests: isolated server subprocess on a temporary port, two joins and third
  rejection, ignored duplicate JOIN, global chat, movement/privacy, trap return with exactly
  60 seconds deducted, and concurrent joins respecting capacity.

The tests do not prove Swing visual interaction, Windows LAN connectivity, or future
question/lifecycle/reconnect behavior. Test the UI locally in IntelliJ and run the LAN
check on two laptops before the demonstration. JUnit 4.13.2 is test-only; the running
game has no new third-party dependency.
