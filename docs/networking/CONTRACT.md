# Networking contract (lobby, host/join, heartbeat, recovery, round lifecycle)

Owner: Rathishan M. For: Harshan (lobby/menu UI, final integration), Anusikan (timer).
Every message is one text line `COMMAND arg1 arg2 ...` on TCP port 5000.
Names are in `com.convergence.net.common.NetProtocol`; game messages stay in `Protocol.java`.
Items marked **[agree]** are proposals that need your OK before anything shared changes.

## 1. Round phases

```
LOBBY --both connected + both READY--> PLAYING
PLAYING --a player drops--> PAUSED --dropped player back + SYNCED--> PLAYING
PLAYING --finale solved / timer 0--> ENDED (WIN / LOSE)
PAUSED  --30 s without recovery-->  ENDED (RECOVERY_FAILED)
ENDED   --RETURN_LOBBY (either player)--> LOBBY   (fresh round, Ready cleared; never automatic)
```

## 2. Messages added by the network layer

| Message | Direction | When / meaning |
|---|---|---|
| `SESSION <token>` | S → that player | Right after `WELCOME`, and as the first reply to an accepted `RECONNECT`. 32 hex chars. Never sent to anyone else. |
| `LOBBY <phase> <A-seat> <B-seat> <A-name> <B-name>` | S → joined players | After every join, Ready, drop, return, phase change. Seat = `EMPTY`, `CONNECTED`, `READY`, `AWAY`. Names: spaces become `_`, missing = `-`. Example: `LOBBY LOBBY READY CONNECTED Alice Bob` |
| `READY` | C → S | Counts only in `LOBBY`. Duplicates are ignored. |
| `START` | S → joined players | Both connected and Ready. The shared 20:00 timer starts now (not on JOIN). |
| `PAUSE <seconds>` | S → joined players | A player dropped while playing: everything is frozen. Repeats every second with the time left (30, 29, ... 1). |
| `RECONNECT <token>` | C → S | Sent instead of `JOIN` on a new socket. |
| `RECONNECT_FAILED <UNKNOWN\|BUSY>` | S → that socket | `UNKNOWN`: token not issued by this server (give up). `BUSY`: the old connection is still open on the server (retry). The socket is then closed. |
| `RESTORE_BEGIN` ... `RESTORE_END` | S → reconnected player | The restore batch (section 4). |
| `SYNCED` | C → S | Client applied the batch. Sent automatically by `ClientSession` on `RESTORE_END`. |
| `RESUME` | S → joined players | Every player connected and SYNCED: play continues, timer continues from the frozen second. |
| `ROUND_END <WIN\|LOSE\|RECOVERY_FAILED>` | S → joined players | After the existing `WIN` / `LOSE`, or when recovery expired. |
| `RETURN_LOBBY` | C → S | Accepted only in `ENDED`, from either player. |
| `RESTART LOBBY` | S → joined players | Sent before the fresh round state (`WELCOME`, `VIEW`, `TIME 1200`, `CHECKPOINT`) and the new `LOBBY`. |
| `PING <millis> <yourLatencyMs>` | S → each player every 3 s | `-1` until measured. |
| `PONG <millis>` | C → S | Copies the `PING` millis. Sent automatically by `ClientSession`. |

Unchanged: `WIN`, `LOSE`, `FULL`, `TIME`, `VIEW`, `MOTION`, `HINT`, chat and all routing rules.

## 3. Gameplay permissions (server side, `ClientHandler`)

| Command | LOBBY / PAUSED | ENDED after WIN or LOSE | ENDED after RECOVERY_FAILED |
|---|---|---|---|
| `STEP UP/DOWN/LEFT/RIGHT` | refused, reply `MOTION ... HOLD` | existing rules (silent) | silent |
| `STEP STOP` | allowed (only selects free movement) | existing rules | existing rules |
| `MOVE` (legacy) | silently ignored | existing rules | silent |
| `INTERACT` | `INTERACTION - UNAVAILABLE <reason>` | existing rules | silent |
| `ANSWER <id> ...`, `REQUEST_HINT <id>` | `INTERACTION <id> UNAVAILABLE <reason>` (question stays open) | existing rules (`FINISHED` after a win) | silent |
| `CANCEL`, `CHAT` | always allowed | always allowed | always allowed |

Reasons: `The round has not started. Both players must press Ready.` /
`The game is paused while your partner reconnects.`

## 4. Recovery

- Heartbeat: any line from a player counts as alive. Silent for 10 s means the server closes
  the connection. The client also treats 10 s without any line as a dead connection.
- Disconnect while `PLAYING`: GameState marks the player absent (`setConnected(false)`), the
  timer is frozen, both see `PAUSE 30`, and the seat is reserved.
- The client (`NetworkClient`) retries every 2 s for 30 s with `RECONNECT <token>`.
- Restore batch, in order, read from `GameState` (no rule is copied):
  `WELCOME`, `VIEW` (own route, 5x5), `MOTION ... SNAP` (offsets, facing, revision, if free
  movement), `TIME <frozen seconds>`, every `HINT` addressed to this route,
  `FINAL_PROGRESS` + `FINAL_PUZZLE`/`WIN` (if the finale was opened), own `CHECKPOINT`,
  `HIDE_PLAYERS` and partner `POS`/`MOTION` (only in the shared centre, as in normal play).
- Kept on the server and therefore preserved: keys, gates, consumed clues, retained hints,
  checkpoint releases, question assignments **and open questions** (the same question id still
  answers after reconnecting), finale progress, remaining time.
- Route privacy: the batch never contains the other route's tiles, hints or position.

## 5. Client API for the UI (`com.convergence.net`)

| Call | Purpose |
|---|---|
| `HostedServer host = HostedServer.start()` | Host Game: starts the server inside this program on port 5000. Throws `ConnectionException` with `NetError.PORT_IN_USE`. |
| `host.lanAddress()` | The host's LAN IPv4 address to show the joining player. |
| `host.stop()` | Back to the main menu: stops the server, disconnects everyone. |
| `networkClient.connect(ip, onMessage, onDisconnect)` | Unchanged signature. Now has a 5 s timeout and throws `ConnectionException` (`REFUSED`, `TIMEOUT`, `UNKNOWN_HOST`, `NETWORK`). The host's own player uses `127.0.0.1`. |
| `networkClient.session()` | The `ClientSession` for this connection. |
| `session.addListener(NetEventListener)` | Lobby/round/recovery callbacks (below). |
| `session.ready()` | Sends `READY`. |
| `session.returnToLobby()` | Sends `RETURN_LOBBY` (use after `onRoundEnded`). |
| `session.lobby()` / `session.latencyMillis()` | Last lobby state / last ping. |
| `networkClient.close()` | Leave on purpose (no reconnect, no `onDisconnect`). |

`NetEventListener` callbacks (all optional; called on the network thread, so Swing code must use
`SwingUtilities.invokeLater`):

| Callback | Meaning |
|---|---|
| `onConnected(playerId, team)` | `WELCOME` received |
| `onLobby(LobbyState)` | Seats and phase: `seat(0/1)`, `name(0/1)`, `phase()`, `bothReady()` |
| `onRoundStarted()` | `START` |
| `onPaused(secondsLeft)` | `PAUSE n` (also every second) |
| `onRecovering(attempt, secondsLeft)` | This client lost its connection and is retrying |
| `onReconnected()` | Socket re-established; restore follows |
| `onRestoreStarted()` / `onRestoreFinished()` | Around the restore batch (e.g. to hide repeated hint notifications) |
| `onResumed()` | `RESUME` |
| `onRoundEnded(RoundOutcome)` | `WIN`, `LOSE`, `RECOVERY_FAILED` |
| `onReturnedToLobby()` | `RESTART LOBBY`: show the lobby, reset the game screen |
| `onConnectionError(NetError)` | `GAME_FULL`, `CONNECTION_LOST`, `RECONNECT_REJECTED`, ... with `userMessage()` |
| `onLatency(ms)` | New ping value |

PING/PONG, the token and SYNCED are automatic; the UI never sends them.
Lines only for the network layer (`PING`, `SESSION`, `RESTORE_*`, `RECONNECT_FAILED`) never reach
`GameWindow.onMessage`. `LOBBY`, `START`, `PAUSE`, `RESUME`, `ROUND_END`, `RESTART` still do, and
`GameWindow` currently ignores them.

## 6. Shared integration points [agree]

| File (owner) | Point |
|---|---|
| `GameWindow` / `ClientMain` (Harshan) | **Until the lobby screen calls `session.ready()`, a normal `ClientMain` game stays in the lobby.** Use `DevLobbyLauncher` meanwhile. On `onReturnedToLobby` the window must clear `roundEnded`/`won` (today it ignores `VIEW` after a round ends). During restore it may suppress repeated `[hint]` notifications. |
| `GameState` (Harshan) | Fresh round = new `GameState` from a newly loaded `QuestionBank` with the same players re-added in join order (`FreshRound`), because `restart()` keeps progress and a reused `QuestionBank` never repeats questions. If you prefer a `GameState` reset method, only `FreshRound` changes. Optional: `removePlayer` would let a seat be freed after a failed recovery. |
| `GameTimer` (Anusikan) | No pause API, so `ClockControl` pauses by stopping the timer and resumes with a new timer minus the used seconds. Fresh round uses `GameTimer.reset()`. A native `pause()`/`resume()` would replace this inside `ClockControl` only. |
| `Protocol.java` (shared) | Not changed. New names live in `NetProtocol`; move them if the team prefers one file. |
| `ServerIntegrationTest` (shared) | Test clients press Ready after `JOIN`, answer `PING`, skip network-only lines and wait for `START` before playing. The subprocess runs with `--heartbeat-timeout=0`. `missingRecipient...` became `soloPlayerIsHeldInLobby...` because a partner can no longer be missing while playing. |
