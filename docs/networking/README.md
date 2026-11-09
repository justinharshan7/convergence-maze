# Networking layer (`com.convergence.net`)

Owner: Rathishan M. (Server part). All code lives in its own package, so it does not
conflict with `client/`, `common/`, `game/` or `server/`.

## Status

| # | Feature | Status |
|---|---|---|
| 1 | Lobby + Ready → START | **Built and tested in `net/`. Not yet connected to the game** (see "Hook step") |
| 2 | Safe connect + clear errors | Planned |
| 3 | Pause on disconnect | Planned |
| 4 | Round restart | Planned |
| 5 | Heartbeat (PING/PONG) | Planned |
| 6 | Reconnect with token | Planned |
| 7 | LAN discovery (UDP) | Planned |
| 8 | Admin console | Optional |

## Structure (feature 1)

```
net/
├── common/
│   ├── NetConfig.java            ports, required players
│   ├── NetProtocol.java          READY, LOBBY, START
│   ├── NetMessage.java           one protocol line as an object (parse / format)
│   ├── command/
│   │   ├── MessageHandler.java   one handler per command
│   │   └── CommandDispatcher.java
│   └── thread/
│       ├── StoppableThread.java  base Thread with a safe stop
│       └── EventLoop.java        one thread runs all lobby/round events in order
├── server/
│   ├── GameServerPort.java       what net/ needs from GameServer (interface)
│   ├── NetworkCoordinator.java   the one class GameServer/ClientHandler call
│   ├── session/
│   │   ├── PlayerSession.java    id, team, token, connected, ready
│   │   └── SessionRegistry.java
│   └── round/
│       ├── RoundPhase.java       LOBBY, PLAYING (PAUSED, FINISHED later)
│       └── LobbyManager.java     ready rules + LOBBY line
└── client/
    ├── ClientSession.java        reads LOBBY/START, sends READY
    ├── NetEventListener.java     observer interface
    └── ui/
        └── NetStatusWindow.java  Ready button + lobby status
```

Tests: `src/test/java/com/convergence/net/` (31 tests, including one over real TCP sockets).

## Protocol added

| Message | Direction | Meaning |
|---|---|---|
| `READY` | Client → Server | This player is ready |
| `LOBBY <connected> <ready> <required>` | Server → all | Lobby status, after every join / ready / leave |
| `START` | Server → all | Everyone ready: the round and the shared timer start |

`LOBBY` and `START` already had names in `Protocol.java`; `GameWindow` ignores both, so they
are safe to send. MOVE, INTERACT and ANSWER are refused until `START`. Chat always works.

## Design patterns used

| Pattern | Class |
|---|---|
| Facade | `NetworkCoordinator`, `ClientSession` |
| Adapter / interface | `GameServerPort` |
| Command | `CommandDispatcher`, `MessageHandler` |
| Observer | `NetEventListener` → `NetStatusWindow` |
| Template Method | `StoppableThread` |
| State (simple) | `RoundPhase` |
| Factory method | `NetworkCoordinator.start(...)` |
| Producer–consumer | `EventLoop` (`BlockingQueue` + one thread) |
| Value object | `NetMessage` |

Why one event thread: the timer thread holds the timer lock while it reports. If the network
layer held its own lock while starting or pausing the timer, the two threads could wait for
each other forever (deadlock). Queuing every event on one thread avoids this.

## Hook step (NOT applied yet — only in my own files, done together later)

1. `GameServer implements GameServerPort`:
   - field `private final NetworkCoordinator net = NetworkCoordinator.start(this);`
   - `broadcast(String)` already exists; add `sendTo(int, String)` and
     `beginRound() { timer.start(); }`
   - remove the timer start from `playerJoined()` (the round now starts on START).
2. `ClientHandler`:
   - first line of `handle()`: `if (server.net().onLine(playerId, line)) return;`
   - after a successful JOIN: `generation = server.net().playerJoined(me.id, me.team, me.name).generation();`
   - at the top of MOVE, INTERACT, ANSWER: `if (!server.net().gameplayAllowed()) return;`
   - in `finally`: `server.net().playerDisconnected(playerId, generation);`
3. `NetworkClient`: pass each received line to `ClientSession.handle(line)` first; show
   `NetStatusWindow` and wire its Ready button to `clientSession.sendReady()`.
4. Update `ServerIntegrationTest`: it expects the timer to start on the second JOIN, so its
   clients must send `READY` after `JOIN`.

Known limit until feature 6: a player who closes the client in the lobby cannot rejoin the
same slot; restart the server.

## Running the tests

IntelliJ / VS Code: right-click `src/test/java/com/convergence/net` → Run tests.
Maven: `mvn test`.
