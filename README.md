# Convergence Maze (EC5205 Network Programming Project)
2D cooperative multiplayer maze puzzle game. Java only: sockets + threads + Swing.
Group: Harshan J.J. (Member 1), Rathishan M. (Member 2), Anusikan S. (Member 3)

## Game rules (decided)
- 4 players: Team A (2) and Team B (2). All win or lose together. Chat between the teams is always open.
- The map is Harshan's exact path drawing. Each team: 9 keys, 3 gates (3 keys each), 3 choice blocks, 3 clue boxes, 3 traps.
- **Fog of war:** each player sees only a 9 x 9 window around themselves (the server sends only those tiles).
  The other team's path and players are never sent.
- Players move independently. Keys count for the TEAM. A gate opens for the whole team after its 3 keys.
- **Keys:** press E, answer a question from the question bank. Wrong answer = try again.
- **Clue box:** ONE question, asked once. Clue n helps choice n of the OTHER team.
  Correct answer = right path hint, wrong answer = wrong path hint (the clue team can warn the other team in chat).
- **Choice block:** a plain junction, no question or pop-up. It is where a trapped player returns to.
- **Trap** (the wrong way): ONLY the player who stepped on it goes back to the choice block, and the shared timer loses 1 minute.
- **No lives system.** Timer (20 min, tune after testing) up = restart (same map, new random questions).
- Shared final puzzle in the centre.

## Open the project in IntelliJ IDEA
1. File > Open > select the `pom.xml` > "Open as Project"
2. Set the JDK: File > Project Structure > SDK = JDK 17 or newer
3. Wait for Maven to finish loading

## Run it
1. Run `server/GameServer` (right-click > Run). Console: "Server listening on port 5000"
2. Run `client/ClientMain`
3. To open more players: Run > Edit Configurations > ClientMain > Modify options > **Allow multiple instances**, then run it again (4 times)
4. Click a window, move with arrow keys or WASD. The dot moves in all windows. Type in the chat box and press Enter.
5. Other laptops: `ClientMain <server-ip> <name>` (Program arguments in the run configuration)

## Who owns what (only edit your own files!)
| Who | Files |
|---|---|
| Member 1 (Harshan J.J.) | `game/*`, `client/ClientMain, GameWindow, MazePanel, ChatPanel, LobbyScreen, EndScreen`, map data |
| Server part (Member 2 or 3) | `server/GameServer, ClientHandler, Lobby`, `client/NetworkClient` |
| Features part (Member 2 or 3) | `server/GameTimer, ChatRelay, QuestionBank`, `resources/questions.txt` |
| Shared | `common/Protocol.java`, `common/GameConfig.java` (tell the team before changing) |

Every file starts with an OWNER comment and a TODO list.

## What already works
- Players connect, get a team (first 2 = A, next 2 = B), and receive the maze from the server
- Movement with wall checks, 9 x 9 fog-of-war view from the server, trap = that player goes back + 1 minute off the timer, basic chat
- The maze in `Maze.sample()` is a PLACEHOLDER. Member 1 replaces it with the exact path.

## Git rules
- Never push directly to `main`. Branch: `git checkout -b feature/<name>`
- `git pull origin main` before you start each day
- Open a Pull Request, a teammate checks it, then merge
