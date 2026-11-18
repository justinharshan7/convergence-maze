# Networking contract (lobby, host/join, heartbeat, recovery, round lifecycle)

Owner: Rathishan M. For: Harshan (lobby/menu UI, final integration), Anusikan (timer).
Every message is one text line `COMMAND arg1 arg2 ...` on TCP port 5000.
Names are in `com.convergence.net.common.NetProtocol`; game messages stay in `Protocol.java`.
Items marked **[agree]** are proposals that need your OK before anything shared changes.

## 1. Round phases

```
LOBBY --both connected + both READY--> PLAYING
PLAYING --a player drops--> PAUSED --dropped player back + SYNCED--> PLAYING
PLAYING --finale solved + both on exit seal / timer 0--> ENDED (WIN / LOSE)
PAUSED  --60 s without recovery-->  ENDED (RECOVERY_FAILED)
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
| `ROUND_END <WIN\|LOSE\|RECOVERY_FAILED>` | S → joined players | After the existing `WIN` / `LOSE`, or when recovery expired. Replayed to an ended-round reconnect before `LOBBY ENDED`. |
| `RETURN_LOBBY` | C → S | Accepted only in `ENDED`, from either player. |
| `RESTART LOBBY` | S → joined players | Sent before fresh round state and new `LOBBY`. Replayed privately before restoration when reconnecting into `LOBBY`, to repair a reset missed offline. |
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
  timer is frozen, both see `PAUSE 60`, and the seat is reserved.
- The client (`NetworkClient`) retries every 2 s for 60 s with `RECONNECT <token>`.
- Restore batch, in order, read from `GameState` (no rule is copied):
  `WELCOME`, `VIEW` (own route, 5x5), `MOTION ... SNAP` (offsets, facing, revision, if free
  movement), `TIME <frozen seconds>`, every `HINT` addressed to this route,
  `FINAL_PROGRESS` + `FINAL_PUZZLE`/`FINAL_EXIT`/`WIN` (if the finale was opened), own `CHECKPOINT`,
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
| `onRestoreStarted()` / `onRestoreFinished()` | Around the restore batch; newly recovered hints remain visible and existing hints are deduplicated. |
| `onResumed()` | `RESUME` |
| `onRoundEnded(RoundOutcome)` | `WIN`, `LOSE`, `RECOVERY_FAILED`; duplicate same-result replays are ignored until START/RESTART. |
| `onReturnedToLobby()` | `RESTART LOBBY`: show the lobby, reset the game screen |
| `onConnectionError(NetError)` | `GAME_FULL`, `CONNECTION_LOST`, `RECONNECT_REJECTED`, ... with `userMessage()` |
| `onLatency(ms)` | New ping value |

PING/PONG, the token and SYNCED are automatic; the UI never sends them.
Lines only for the network layer (`PING`, `SESSION`, `RESTORE_*`, `RECONNECT_FAILED`) never reach
`GameWindow.onMessage`. `LOBBY`, `START`, `PAUSE`, `RESUME`, `ROUND_END`, `RESTART` still do, and
the menu UI consumes these through ClientSession callbacks. GamePanel handles
input gating, hint deduplication and presentation reset.

## 6. Shared integration points [agree]

| File (owner) | Point |
|---|---|
| `GameWindow` / `ClientMain` (Harshan) | MenuWindow/LobbyScreen call `session.ready()`. GamePanel clears `roundEnded`/`won`, question/finale identities and motion revisions on `onReturnedToLobby`, and deduplicates `[hint]` notifications by their immutable per-round text, showing missed restored hints. GameWindow remains the developer-launcher wrapper. No wire-format change was needed. |
| `GameState` (Harshan) | Fresh round = new `GameState` from a newly loaded `QuestionBank` with the same players re-added in join order (`FreshRound`), because `restart()` keeps progress and a reused `QuestionBank` never repeats questions. If you prefer a `GameState` reset method, only `FreshRound` changes. Optional: `removePlayer` would let a seat be freed after a failed recovery. |
| `GameTimer` (Anusikan) | No pause API, so `ClockControl` pauses by stopping the timer and resumes with a new timer minus the used seconds. Fresh round uses `GameTimer.reset()`. A native `pause()`/`resume()` would replace this inside `ClockControl` only. |
| `Protocol.java` (shared) | Not changed. New names live in `NetProtocol`; move them if the team prefers one file. |
| `ServerIntegrationTest` (shared) | Test clients press Ready after `JOIN`, answer `PING`, skip network-only lines and wait for `START` before playing. The subprocess runs with `--heartbeat-timeout=0`. `missingRecipient...` became `soloPlayerIsHeldInLobby...` because a partner can no longer be missing while playing. |


## Route gate offering integration (12 November 2026)

Rebuild both clients/server together. This extends existing game messages, without a
second transport, timer or recovery implementation:

| Message | Meaning |
| --- | --- |
| `QUESTION <id> GATE <prompt>` | Private keeper offering panel from adjacent closed gate. |
| `ANSWER <id> PLACE_KEYS` | Button action; server validates route, exact three keys and proximity. |
| `INTERACTION <id> GATE_OPENED <text>` | Exactly-once acceptance, with stage-specific keeper dialogue. |
| `GATE_OPEN <route> <number>` | Existing route-only reward; starts live cosmetic opening. |
| `VIEW ...` | a-c closed gates, **j-l open gates**, 1-9 keys and d-f clues. |

`CANCEL` still abandons the pending interaction. `NOT_READY`/`INVALID` keep the panel;
`STALE` rejects invalid ownership/identity/distance or replay. `--dev-shortcuts` qqq does
not substitute for Place Keys. Gate offerings use existing phase-gated ANSWER routing.
Key collection never emits GATE_OPEN. Keys remain collected after offering, while an
explicit opened-gate set is kept in GameState. RecoveryBatch sends the current VIEW;
it does not replay GATE_OPEN or animate restored gates. FreshRound resets both sets.
Host/Join, Ready, heartbeat and token recovery interfaces are unchanged.


## Avatar identity contract (12 November 2026)

- C → S: `SELECT_AVATAR <avatar 0-2>`, after JOIN and before Ready.
- S → C: `AVATAR <playerId> <route 0-1> <avatar 0-2>`.
- 0 = Azure, 1 = Crimson, 2 = Amber. Selection is cosmetic and independent of route.
- NetworkCoordinator serializes selection with Ready on its existing event queue. Invalid
  IDs report INTERACTION INVALID; selecting after Ready/outside the lobby reports UNAVAILABLE.
- The player cannot set another player's identity. Duplicate choices are rejected.
- PlayerSession retains selection across recovery and FreshRound. No token format changes.
- SELECT_AVATAR also opts the client into avatar snapshots. All joined identities are sent
  to those clients on selection/new joins; only the recovering capable client receives its
  appearance snapshot before RESTORE_BEGIN. Legacy clients keep their route defaults and
  do not receive new frames. There is no additional position or map disclosure.
- MenuWindow sends the choice once after JOIN. Automatic token reconnection reuses the
  retained selection, rather than resending a lobby-only change during gameplay.
- GamePanel/MazePanel use the server's per-route avatar mapping for idle and walking
  artwork; route IDs continue to control privacy, gates, checkpoints and overlap slots.
- Lobby and ending screens consume the same appearance frames. No new transport, timer,
  movement or health system was added.


Centre/appearance correction (12 November 2026): server-confirmed CENTRE <F-row>
<F-col> (or CENTRE - on exit) identifies the shared centre independently of whether
F fits the latest 5x5 view. No additional terrain or private positions are sent.
Gate/wall drawing is still clipped to received blocked bank tiles. Golden wall
sections extend across both visible sides. The elixir has one world position
(east of F), never moves/hides because a player occupies that tile; players draw
in front. Props can naturally scroll out of the camera, but do not pop out merely
because F crosses a tile/view boundary. Reset/exit clears the scene anchor.

Avatar reservations are now unique on the server event queue. Conflicting requests
return INTERACTION - AVATAR_TAKEN and retain the existing unique reservation.
The lobby offers an avatar selector, marks the partner's choice unavailable and
allows another selection before Ready. Defaults are made distinct when a later
player joins; reservations persist while away/recovering and across Play Again.
Rebuild both clients and server together for CENTRE and AVATAR_TAKEN. Earlier
duplicate-avatar allowances are superseded by this confirmed requirement.


Verification for centre anchoring / full-width walls / unique avatars:
offline Maven verify passed 250 tests, zero failures, errors or skips on
12 November 2026. Tests include later-join default reservations, duplicate
rejection, alternative lobby choices, full-width wall coverage when F is outside
the view columns, and shared-centre metadata privacy. Offscreen centre preview
was inspected. Live centre walking, duplicate selection and recovery acceptance
remain for the user to test. No live Swing checks are claimed.


## Recovery correction (13 November 2026)

The existing messages now repair lifecycle events missed during a broken connection:

- In LOBBY, accepted reconnection sends `RESTART LOBBY` privately before avatar/state
  restoration. This safely clears old victory/loss and motion state even if Play Again
  was requested while the player was offline. LOBBY has no gameplay progress; both
  connected players must Ready before another round can start. The backend keeps its
  authoritative avatar reservations/readiness. No round-ID extension is required for
  this two-player Ready flow.
- In PLAYING/PAUSED, restoration sends no reset. Open questions, typed answers and
  same-round progress are preserved; pause/resume still waits for SYNCED as before.
- In ENDED, restoration is followed by `ROUND_END <lastOutcome>` before `LOBBY ENDED`.
  ClientSession suppresses duplicate outcome callbacks so replay does not restart the
  victory transition. START/RESTART clears that client guard; fresh lobby clears the
  server's last outcome.
- HINT text identifies one immutable choice/direction for this route in this round.
  GamePanel displays a missed restored hint once, suppresses exact duplicates and
  clears its displayed-hint set only on a round reset. This changes UI deduplication,
  not clue consumption or delivery acknowledgement guarantees.

No message names, arguments, ports, heartbeat timings or gameplay rules changed.
Regression coverage includes real automatic client recovery after an offline Play
Again, restoration ordering for all outcome types, missed/duplicate clue directions,
duplicate result delivery and retention of a typed same-round answer. Real-laptop
Wi-Fi/hotspot and live graphical acceptance remain pending.


Recovery-only verification (13 November 2026): offline Maven verify passed **258 tests**,
with zero failures, errors or skipped tests. This includes seven new regression
tests for the recovery corrections. Build output includes the game JAR. No live
two-laptop or graphical acceptance is claimed. Changes remain local and uncommitted.


## Word-answer question hints (13 November 2026)

- KEY, CLUE and FINAL word-answer questions support optional riddle guidance.
  All 53 word-answer prompts have guidance; the 27 numeric-answer prompts do not.
  Numbers appearing in the prompt do not exclude a word answer (for example the
  riddle about 13 hearts still receives a hint).
- Additional S → C metadata: `QUESTION_HINT_AVAILABLE <active-id> <0|1>`.
  It follows private `QUESTION` messages, shared `FINAL_PUZZLE` messages and restored
  final questions. Gate offerings receive 0. It carries no answer or hint content.
- GamePanel applies metadata only to its current question. New questions start with
  the hint button hidden, then show it only for availability 1. Stale metadata does
  not change the next question. WIN/GATE do not display question-hint controls.
- `REQUEST_HINT <active-id>` still returns requester-only `QUESTION_HINT <id> <text>`
  after validating session, route, active question and position/finale eligibility.
  Numeric questions return UNAVAILABLE even for a manually forged request.
- A clue hint is not the partner's route direction. Requesting it does not submit or
  consume the clue, send HINT to the partner, release the checkpoint, deduct time or
  reveal whether a submitted clue answer was correct. Neutral clue feedback remains.
- Rebuild/restart both clients and server together. Earlier KEY/FINAL-only guidance
  rules are superseded. Category counts and question/answer text are unchanged.


Latest verification (13 November 2026): full offline Maven verify passed **262 tests**,
zero failures, errors or skipped tests, including word-answer hint coverage, numeric
exclusion, clue preservation, availability rendering and requester-only socket routing.
Live visual acceptance remains pending. Nothing committed or pushed.


## Finale-circle interaction (13 November 2026)

INTERACT in the shared courtyard now opens the finale from any player foot point
inside the rendered outer ellipse, rather than F alone. FinaleCircle in common
defines centre (F-col + 0.5, F-row + 0.8) and radii (1.25, 0.8125) in tile units.
GameState checks authoritative row/column plus fixed-point offsets; the client
inverse-projects mouse clicks through the current camera and only sends INTERACT.
Clicking does not teleport, send coordinates or bypass position/readiness rules.
Both connected players still require every route gate open and must be in the shared
centre. Outside the seal the requester receives INTERACTION - FINAL_AREA with an
entry instruction. The existing final session, three answers, rewards, recovery,
pause and victory flow are unchanged. No new network messages are required.


Finale-circle verification (13 November 2026): full offline Maven verify passed **275 tests**,
zero failures, errors or skipped tests. New checks cover multi-tile/fractional circle
interaction, eligibility, shared real-socket finale opening, camera-correct clicks,
pause gating and a fully filled floor-clipped gold seal. An offscreen courtyard
preview was inspected. Live acceptance remains pending. Nothing committed or pushed.


## Manual menu rejoin (14 November 2026)

MenuSessionMemory retains up to eight endpoint/name → token entries privately in one
open menu window. closeSession remembers a joined player's SESSION token before
closing the socket. A subsequent matching Join uses NetworkClient.connectPlayer:

- Token absent: normal connect + JOIN, then SELECT_AVATAR as before.
- Token present: RECONNECT token over a new socket. SESSION acceptance starts the
  existing listener and existing authoritative restore/SYNCED flow. The resumed
  client does not resend lobby-only avatar selection.
- RECONNECT_FAILED BUSY: retry briefly within the bounded initial acceptance wait;
  never detach or replace a still-live socket by force.
- RECONNECT_FAILED UNKNOWN: the old server session no longer exists; open a fresh
  socket and JOIN normally. ConnectionHandshake still waits for an accepted lobby.
- Other failures remain explicit connection errors. No wire names or formats changed.

The menu maps PAUSED/PLAYING lobby status and RESUME to the game page, LOBBY to the
Ready page, and the replayed authoritative outcome to the result page. Rejoining
ENDED does not automatically reset the partner's round: Play Again remains explicit.
The last joined address, name and token are also saved locally so closing and reopening
this client pre-fills the host and can reclaim the same seat with one Join click.
The token stays on this computer and is authenticated by the running server.
A different name alone cannot
claim another seat. Host shutdown and fresh
round readiness rules are unchanged. Rebuild clients for this menu behavior.


Latest verification (14 November 2026): full offline Maven verify passed **281 tests**,
zero failures, errors or skipped tests. Six new menu-rejoin tests cover saved-name/
address matching, timeout result restoration and Play Again, active motion recovery,
fresh JOIN after server restart, quick return while the old connection detaches,
and recovery expiry without resuming the ended round. All tests use local production
sockets/offscreen components; live graphical and two-laptop acceptance remain pending.
Nothing committed or pushed.


## Solid elixir pedestal (14 November 2026)

FinaleLayout locates the elixir at the received floor cell (F-row, F-col + 2),
outside the eastern seal rim. GameState rejects free foot-circle overlap with this
cell and legacy MOVE entry; the surrounding courtyard remains traversable. The
client uses the same anchor and sorts actors/prop by feet. VIEW still represents
the underlying floor; the cached elixir artwork identifies the obstacle. There is
no new client-authoritative collision, map extension or network message. Fill,
three-question progression, recovery and shared outcomes are unchanged. Restart
both clients and server together so their pedestal locations/collision agree.
Full offline verify passed 286 tests; offscreen previews were inspected. Live
acceptance remains pending, with no commit or push.


Closer pedestal correction (14 November 2026): the one-tile solid rectangle now
starts at (F-col + 1.75, F-row), shifted 0.25 tile toward the circle. FinaleLayout's
JAR_X_SHIFT is used by the renderer and exact free foot/rectangle collision. Legacy
MOVE still rejects the overlapping tile centre at (F-row, F-col + 2). Both clients
and server must be rebuilt/restarted. No new protocol, map geometry, fill or recovery
messages were added. Full offline verify passed 288 tests with no failures/errors/skips.


## Final arrival seal (14 November 2026; supersedes automatic WIN at 3/3)

- Third valid answer: INTERACTION <token> FINAL_COMPLETE <guidance>, then shared
  FINAL_PROGRESS <session> 3 3 and FINAL_EXIT <session> <0-2 arrivals>. Timer stops;
  phase remains PLAYING. No WIN is sent yet. Duplicate answers remain FINISHED.
- Both final question answerers must be inside FinaleCircle, connected, with all route
  gates open. The second stage uses a separate fixed seal centred at F-col+.5, F-row-.5,
  half-width .8 and half-height .28. GameState checks authoritative foot positions.
- STEP/MOVE/INTERACT arrival checks publish changed counts only. Both connected arrivals
  set the persisted finalGateOpened flag atomically, send WIN exactly once, then normal
  ROUND_END WIN/LOBBY ENDED. Movement is frozen by the existing terminal-round behavior.
- Recovery uses FINAL_EXIT while armed, WIN only after actual opening. Resume stops the
  replacement countdown if the jar is already complete. The ordinary pause, SYNCED,
  30-second deadline, token validation, route privacy and failure outcome remain intact.
- Fences and the .70-tile front-right jar are authoritative obstacles in FinaleLayout.
  MOVE also checks the segment between tile centres, preventing a whole-tile fence jump.
  No client coordinate/teleport command is added. VIEW privacy remains five by five.
- Client FINAL_PROGRESS only fills the jar. FINAL_EXIT shows the front-facing guide and
  glowing seal; WIN authorizes the door animation/camera. After opening, the wizard
  celebrates, then a cancellable cosmetic fade shows the correct selected avatar pair.
- Late snapshots from an old final session are rejected by publishFinal. Restoring an
  earned win settles the gate; it does not replay the solve sequence or restart a round.


Final local verification (14 November 2026, 05:04 +05:30): offline Maven verify passed 298 tests with zero failures, errors or skips, and built the JAR. The full suite includes real local production sockets, two-player traversal and final arrival activation. Offscreen menu/finale previews and a separate live-control/fade timing probe passed. Native desktop and two-physical-laptop Wi-Fi/Firewall acceptance remain pending.
