# Convergence Maze (EC5205)

A cooperative Java socket game by Harshan J.J., Rathishan M. and Anusikan S.
The agreed game now has **two players**, one on each route; both win or lose together.
Java 17+, Maven, Swing, TCP port 5000. No application runtime libraries are required;
JUnit is used only for development tests.

## Current milestone: two-player key and gate progression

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

**This is an exploration build, not a complete round.** On both routes, stand on
keys 1-9 and press E for a private question in a nonmodal answer panel. All 18 keys
have distinct questions assigned for the lifetime of the server's game state.
Wrong answers allow unlimited retries without a time penalty. Each route's keys
{1,2,3}, {4,5,6} and {7,8,9} open only its gates 1, 2 and 3 respectively.
Cancel or move away to end an interaction; press E to reopen the same key's question.
Clue interactions explicitly report that they are not implemented.
The timer shows 20:00 and responds to traps but does not count down. Lobby/Ready, final riddle,
complete round reset, and heartbeat/reconnection are still to implement. Disconnected
players retain their allocated slots; restart the server between exploratory sessions.

User-confirmed manual checks: collecting keys 1-9 and opening Gates 1-3 on both routes.
This confirmation does not cover other manual checks; see the hand-off checklist.

## Run in Windows / IntelliJ

1. Open `pom.xml` as a Maven project. Set the project JDK to 17 or newer.
2. Build using the Maven `verify` action (or `mvn verify` in a configured terminal).
3. Run `com.convergence.server.GameServer`; expect `Server listening on port 5000`.
4. Run `com.convergence.client.ClientMain` twice, enabling **Allow multiple instances**.
   Use program arguments `127.0.0.1 PlayerA` and `127.0.0.1 PlayerB`.
5. Window titles identify the allocated route. Click the maze and use arrows/WASD;
   type a chat message and press Enter. Stand on a red trap to exercise checkpoint return.
6. On a second laptop, replace `127.0.0.1` with the server laptop's LAN IP and allow
   inbound TCP 5000 on the server as needed. Keep a two-window local demo as fallback.

CLI from the repository root, after compilation:

```powershell
java -cp target/classes com.convergence.server.GameServer
java -cp target/classes com.convergence.client.ClientMain 127.0.0.1 PlayerA
```

Run the server and each client in separate terminals. Swing requires a graphical display.
Tests launch temporary servers on OS-assigned ports and do not need a display or port 5000.

## Agreed rules and remaining features

- Implemented for all nine keys on each route: stand on your own key tile and press E.
  Only that player can submit its active answer while still on the tile. Correct answers
  collect once; wrong answers retain the question for unlimited retries without a penalty.
- Each route's keys 1–3, 4–6 and 7–9 unlock gates 1, 2 and 3 respectively.
- Not implemented: **A's Clue n helps B's Choice n; B's Clue n helps A's Choice n.** Submit once per
  clue per round, then disable it. Correct answer sends a correct direction to the other
  player; wrong answer sends a wrong direction. The answering player learns the outcome
  and may discuss it in chat. Only stepping on a trap costs a minute.
- Choices are plain junctions/checkpoints. No lives or rescue systems. Chat stays open.
- Not implemented: Ready/lobby and a countdown starting at 20 minutes when both are Ready.
- Implemented: both routes can reach the shared centre after opening their three gates;
  the other player is visible there only within the 5 x 5 view. Not implemented: the shared
  final riddle, shown with a blank for each answer letter, and cooperative win/lose handling.
- Not implemented: detect a disconnected client, pause gameplay/timer, reserve its session for 30 seconds
  and recover authoritative progress on reconnection. A reconnect timeout or time expiry
  ends the round. Return to the lobby; both must be connected and Ready for another round.
- Not implemented: a new round using the same map with reset progress and new questions.
  The current restart helper resets positions and pending interactions only.

## Team starting points

| Owner | Files / next task |
|---|---|
| Harshan | `game/*`, map resources, UI classes except `NetworkClient`; all keys/gates integrated; owns visibility rules and which updates reach which player/route, coordinating routing integration with networking; cross-player clues remain next |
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
