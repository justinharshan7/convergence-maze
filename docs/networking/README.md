# Networking layer

Owner: Rathishan M. (Server part). New code lives in `com.convergence.net`; the only existing
files changed are the Server-part files `GameServer`, `ClientHandler`, `ServerOptions`, `Lobby`
and `client/NetworkClient`, plus shared test adjustments listed in [CONTRACT.md](CONTRACT.md) §6.
Exact messages, phases, permissions and UI callbacks: **[CONTRACT.md](CONTRACT.md)**.

## Status

| Task | Status |
|---|---|
| 1 Lobby/Ready backend | Done and wired into `GameServer`/`ClientHandler`: timer starts on `START` only |
| 2 Host/Join backend | Done: `HostedServer`, LAN IP, connect timeout, `NetError` types (refused, timeout, unknown host, port in use, game full) |
| 3 Heartbeat | Done: server PING every 3 s, 10 s silence closes; client read timeout; no UI involved |
| 4 Disconnect and recovery | Done: shared pause, 60 s reservation, token reconnect, UNKNOWN/BUSY rejection, stale-connection guard, resume after SYNCED, RECOVERY_FAILED on expiry |
| 5 State recovery | Done: restore batch from `GameState` public methods, route privacy kept |
| 6 Round lifecycle | Done: `ROUND_END`, explicit `RETURN_LOBBY`, fresh round, Ready cleared; no automatic restart |
| 7 Gameplay permissions | Done: STEP, MOVE, INTERACT, ANSWER, REQUEST_HINT gated; STOP, CANCEL, CHAT allowed |
| 8 Hand-off | This file + CONTRACT.md |
| UI (lobby screen, menus) | Harshan: MenuWindow / GamePanel integration on the menu UI branch; live checks pending |

## Structure

```
net/
├── common/            NetConfig, NetProtocol, NetMessage, LobbyState, RoundOutcome,
│   │                  NetError, ConnectionException, LanAddress
│   ├── command/       MessageHandler, CommandDispatcher        (Command pattern)
│   └── thread/        StoppableThread, EventLoop               (Template Method, producer-consumer)
├── server/            NetworkCoordinator (Facade), GameServerPort (interface GameServer implements)
│   ├── session/       PlayerSession, SessionRegistry           (tokens, generations, presence)
│   ├── round/         RoundPhase (State), LobbyManager, PauseController, ReconnectCountdown,
│   │                  ClockControl, FreshRound
│   ├── monitor/       HeartbeatMonitor
│   ├── recovery/      RecoveryBatch, GameLines
│   └── host/          HostedServer
└── client/            ClientSession (Facade + Observer subject), NetEventListener (Observer)
    ├── connect/       SocketConnector, RetryPolicy (Strategy), FixedIntervalRetry
    └── ui/            NetStatusWindow, DevLobbyLauncher         (developer tools only)
```

Threads: one thread per client (existing), one event thread for every phase change (no lock is
held while it calls the game server, so it cannot deadlock with the timer), one heartbeat thread,
one countdown thread while paused, one listener thread per client that also reconnects.

## Running

Normal play uses `com.convergence.client.ClientMain`: Main Menu, Host/Join, Ready Lobby,
Game and Result. The developer launcher remains available for backend diagnostics
(normal game window plus a small Network window with seats, Ready and Return-to-lobby):

```powershell
mvn -q compile
# Host (starts the server inside this program and prints the LAN IP)
java -cp target/classes com.convergence.net.client.ui.DevLobbyLauncher --host Alice
# Join (same PC: 127.0.0.1; other laptop: the host's LAN IP)
java -cp target/classes com.convergence.net.client.ui.DevLobbyLauncher 127.0.0.1 Bob
```

A separate server still works: `java -cp target/classes com.convergence.server.GameServer`
(options `[port] [--dev-shortcuts] [--heartbeat-timeout=SECONDS]`).
**ClientMain now exposes Ready through the menu lobby.** Optional IP/name arguments prefill the form.

## Tests (all run with `mvn verify`)

- Unit: messages, dispatcher, event loop, lobby state, sessions/tokens, lobby rules, clock pause,
  coordinator state machine (fake server), restore batch and fresh round on a real `GameState`.
- Production sockets (real `GameServer` + `ClientHandler`, in-process):
  `ProductionNetworkTest` (Ready gate and permissions, pause + token restore of motion/time with
  privacy check, UNKNOWN/BUSY tokens, recovery expiry and explicit return, heartbeat drop, busy port)
  and `ProductionClientTest` (real `NetworkClient` auto-reconnect and resume, game full, silent
  server detected, connect error types).
- Existing subprocess suite `ServerIntegrationTest` adapted to Ready (see CONTRACT.md §6).

## Known limitations

- Live Swing and two-laptop acceptance checks remain pending for the integrated menu UI.
- GamePanel now consumes lifecycle callbacks and clears old outcome/motion state on
  `onReturnedToLobby`; component and production-backend UI tests cover a repeated round.
- The restore batch repeats retained `HINT` lines; GamePanel shows previously missed hints
  once and suppresses exact duplicates, clearing the display history for a fresh round.
- Reconnection into LOBBY replays a private reset before state restoration. Reconnection
  into ENDED replays the authoritative outcome before lobby status; repeated results
  do not restart victory presentation. Same-round PAUSED recovery sends no reset.
- After `RECOVERY_FAILED` the absent player's seat stays reserved (GameState cannot remove a
  player); they can still return with their token. If they never do, restart the host.
- Tokens live in client memory: a client that restarts its program cannot recover its seat.
- Timer pause uses `ClockControl` (new timer on resume) until `GameTimer` has a pause API.
