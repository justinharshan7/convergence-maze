# Convergence Maze (EC5205)

A cooperative Java socket game by Harshan J.J., Rathishan M. and Anusikan S.
Two players follow separate routes, exchange clues and complete a shared finale.
Both players win or lose together. Java 17+, Maven, Swing/Java2D and TCP port 5000.
JUnit is used for development tests; there are no application runtime libraries.

This README describes the current local implementation. Earlier milestone notes,
historical test counts and asset decisions are preserved in
[development history](docs/development-history.md). Implementation and automated
coverage do not imply that every manual acceptance scenario has been confirmed.

## Run in Windows / IntelliJ

1. Open `pom.xml` as a Maven project and choose a JDK, version 17 or newer.
2. Run Maven `verify` (or `mvn verify` from the project root).
3. Run `com.convergence.client.ClientMain` to open the moonlit introduction; choose Enter the Maze.
4. Select an avatar, click Continue, read How to Play and choose Understood, then enter your name and choose Host Game.
   Host starts one server and connects its own player; the lobby displays the LAN IP.
5. Open ClientMain on the second laptop (or another instance on this laptop).
   Select an avatar, click Continue and Understood, enter a name and the host IP, then Join Game.
   Use `127.0.0.1` only when both clients run on the server's computer.
6. Both connected players press Ready. The shared 20:00 countdown starts together.
7. Use arrows/WASD to walk and E to interact. Team Chat has its own input and Send button.
8. After timeout/recovery failure, Play Again returns both players to a fresh lobby; both must Ready again.
   After victory, the Land of Wonders page stays until Back to Main Menu is chosen.
   Main Menu leaves the session. On the host, leaving stops the server for both players.
   A partner's departure does not dismiss an already-earned victory page.

For two laptops, connect both to the same Wi-Fi/hotspot. Allow the host's Java
application through Windows Firewall on the intended network, or allow inbound
TCP 5000 on the host. The displayed IP must belong to the adapter reachable from
the other laptop. Client isolation, hotspot routing or the wrong adapter can prevent
connection. Live two-laptop and Firewall acceptance remain pending.

An optional standalone server can be run in a separate terminal after compilation:

```powershell
java -cp target/classes com.convergence.server.GameServer
java -cp target/classes com.convergence.client.ClientMain 127.0.0.1 PlayerA
```

With an existing standalone server, both clients choose Join. Do not start Host Game
on a port already used by that server. Swing requires a graphical desktop.

## Gameplay and progression

- Route A is allocated to the first player and route B to the second. A third player
  is rejected. Each route has nine keys, three gates, three clues/choices and three traps.
  The map is fixed and mirrored; it is not randomly generated each round.
- Players walk freely within permitted stone corridors. The server owns positions,
  speed and foot collision with grass, route boundaries and closed gates.
  Keys and clues retain their numbered interaction areas.
- Stand on a key and press E. Correct server-checked answers collect it once.
  Wrong key answers retry freely without a time penalty. Optional question hints
  are available for word-answer key, clue and finale questions. Numeric-answer
  questions have no hint button. Requesting guidance does not grant progress or
  consume a clue; the player must still submit their answer.
- Collecting keys does not open gates. Approach the corresponding gate, press E,
  and choose Place Keys. Gates 1, 2 and 3 require keys 1–3, 4–6 and 7–9 respectively.
  The server validates ownership, active interaction, distance and the exact key set.
  Keys remain recorded; open gates retain their pillars and two opened leaves.
- Each clue is submitted once, including a wrong answer. A's Clue n helps B's
  Choice n and vice versa. The answering player gets neutral feedback, and the
  partner gets a numbered direction without being told whether it is correct.
  At a checkpoint, departure waits for your own submission and the incoming direction.
  Early hints count; returning from a trap does not relock a released checkpoint.
- A trap returns only the affected player to its choice and subtracts 60 seconds
  from the shared clock. There are no health, hearts, lives or rescue mechanics.
- Once both connected players finish all three route gates and enter the centre,
  either player can stand anywhere inside the golden circle and click the circle
  or press E to open three sequential shared final questions.
  Either player may answer; wrong answers retry freely. Stale/duplicate submissions
  cannot skip questions. Final answers accept alphabetic words with spaces and
  case-insensitive matching. Blanks show total letters, not word boundaries.
- Three accepted final answers fill the shared elixir and stop the countdown. The gate
  stays closed. The wizard guides both players out through either fence opening to
  the glowing seal before the north gate. Only both connected, authoritative foot
  positions on this seal trigger the shared WIN. A lone arrival waits for the partner.
  Both doors open, the camera reveals the upright gate, and the wizard celebrates
  after the opening finishes. After the 6.5-second presentation, a gentle fade leads
  to the selected pair's Land of Wonders page. The gate stays visible during the hold;
  the Wonders world is an ending scene, not an additional explorable map.
- Timeout loses the round for both players. Play Again clears progress, question
  assignments and client presentation while retaining seats and avatar reservations.
  The map stays the same, and both players must Ready before time starts again.

QuestionBank loads 50 KEY, 20 CLUE and 10 FINAL prompts. Per-round assignments
select 18 key, six clue and three final questions without replacement within categories.
Answers and assignments remain on the server. Question hints come from a separate
resource, covering all 53 word-answer prompts; the 27 numeric-answer prompts are
excluded. The wizard uses this question service, not an external AI chatbot.
Team Chat relays messages between the two human players.

## Networking and recovery

The server sends route-filtered 5×5 views. Free movement uses small STEP requests
and authoritative MOTION snapshots with offsets, facing, revisions and STEP/SNAP/HOLD.
The camera uses only received terrain. Partner positions are shared only where
permitted in the common centre; CENTRE metadata does not reveal additional terrain.

Host/Join and lobby screens reuse HostedServer, NetworkClient and ClientSession.
The networking coordinator serializes lobby, avatar selection and round transitions
on one event thread. It reports clear full-game, invalid/unreachable-host and busy-port errors.

Heartbeat sends PING every three seconds; PONG or any client message updates liveness.
Ten seconds of silence triggers disconnect detection. Disconnect during play pauses
both players and the shared timer, and starts a 60-second recovery window. The client
retries with its private token, normally every two seconds. Authoritative restoration
preserves keys, gates, clues, route hints, checkpoints, motion, questions and finale progress.
Play resumes after both players are connected and synchronization is acknowledged.
Recovery expiry ends the round with RECOVERY_FAILED.

Recovery also repairs messages missed while offline:

- A retained direction appears once even if its original delivery was missed.
  Already displayed hints are deduplicated within the current round.
- Reconnecting into a fresh lobby replays a private reset before applying restored
  state, repairing a missed Play Again. Same-round paused recovery does not reset
  open questions or typed answers.
- An ended-round reconnect receives the authoritative result before ended-lobby
  status. Duplicate result callbacks do not restart the victory transition.

Known limits: tokens are held in client memory, so restarting the application loses
the token. An absent player's seat stays reserved; if recovery is unavailable, restart
the host for a fresh session. There is no mid-round restart agreement, persistent
database, account system, TLS or host migration. Leaving a joined session does not
free the seat. This open menu window remembers its token for the same server address
and player name, so Join can reclaim that seat. Closing a hosted session stops that
server and disconnects both players.

See [networking contract](docs/networking/CONTRACT.md) for messages, callbacks and
restore ordering, and [networking guide](docs/networking/README.md) for package structure.

## Presentation

Dark stone paths, deep-green grass, buried bones/skulls, glowing pumpkins, winding
vines and sparse webs form the ruined garden. Stable world anchors and cached images
avoid regenerating decoration every repaint. Margin stone patches and foliage do
not change the map or collision. Camera borders cover the bounded view-buffer joins.

Azure, Crimson and Amber have directional gameplay artwork, walking frames, shading
and grounded shadows. Front-facing portraits are used in the menu and ending screen.
Avatar selection is separate from route assignment. The server reserves distinct
choices, the lobby marks the partner's choice unavailable, and selections persist
across recovery and Play Again. Ready locks selection until the next lobby.

The left question panel has parchment, wizard reactions and optional hints. Clue
feedback stays neutral. Key interaction prompts sit beside the character to leave
the face visible. Notifications and Team Chat have independent wrapped histories,
scrolling and an adjustable split; sidebar width adapts to the window.

The centre uses an ornate golden gate and full-width wall sections on the received
blocked bank, plus a jeweled reliquary with animated purple fill. Props have stable
centre anchors and may scroll naturally out of view. Final door leaves open to a
readable settled pose. The finale wizard faces the viewer; victory uses a laughing
raised-palms portrait. This portrait is static, with no speech or laughter audio.

Generated assets and their prompt records live under `src/main/resources/`.
Preview images, rejected samples and build output remain under ignored `target/`.

## Development-only testing

Development flags belong to GameServer and are off by default. Normal Host starts
a normal server. For answer shortcuts, launch a separate server with:

```text
--dev-shortcuts
```

The exact trimmed lowercase answer `qqq` is accepted only for a valid active
key/clue/finale question. It does not bypass traversal, checkpoints or Place Keys.
Uppercase QQQ, qqqq and extra words are ordinary answers.

To test the centre without traversing both routes, duplicate the GameServer run
configuration, name it Finale Test and use these Program arguments:

```text
--dev-finale-preview --dev-shortcuts
```

Stop any old server on port 5000 first. Start Finale Test, open two normal clients,
choose Join with `127.0.0.1` in both, then both Ready. The server prepares both routes
through existing answers/offerings and places both players on F, with the finale
unopened at 0/3. Click inside the golden circle or press E and answer each question. Play Again repeats
preview preparation only after both Ready. Startup and in-game notices identify test mode.

For a normal-answer acceptance run, remove both flags and restart the server (or
use normal Host). A preview/shortcut run does not replace full-route testing.

## Verification and remaining acceptance

Run `mvn verify` to build and execute the unit, production-socket and offscreen
Swing tests. Test servers use OS-assigned ports and do not need a live window.
Coverage includes progression, traps, privacy, concurrent answers, movement,
avatar reservations, heartbeat/reconnect, clock pause, fresh rounds and presentation.
Recovery regressions also cover missed hints, duplicate outcomes and a real client
missing Play Again while offline. See the latest verification record below.

Manual acceptance still needs:

1. Two real laptops on the intended Wi-Fi/hotspot, including Firewall and host IP.
2. Full normal-answer gameplay and live disconnect/reconnect, recovery expiry and replay.
3. Centre third answer through fill, both gate leaves opening, wizard welcome and result transition.
4. Live keyboard focus, resizing, chat and performance on the target computers.

Earlier user confirmations cover broad movement/gameplay and portions of the visual
work; they do not verify every individual scenario above. Automated and offscreen
checks are reported separately from live acceptance.

## Source responsibilities and workflow

| Area | Starting points |
|---|---|
| Gameplay and UI | `game/*`, `client/*`, map resources; coordinate shared visibility and restore rules |
| Networking | `net/*`, `GameServer`, `ClientHandler`, `NetworkClient`; transport, lobby, heartbeat and lifecycle |
| Question/timer/chat services | `QuestionBank`, `GameTimer`, `ChatRelay`, question resources |
| Shared interfaces | Coordinate changes to `Protocol.java`, `GameConfig.java`, message contracts and dependencies |

Preserve teammates' work. Use feature branches, verify changes and get review before
merging into main. Do not replace the repository with an older ZIP. Detailed historical
handoff notes remain in [the foundation handoff](docs/two-player-foundation.md).
Committing, pushing and merging require the project's agreed approval; this local
recovery correction does not perform those actions.


Recovery-only verification (13 November 2026): offline Maven verify passed **258 tests**,
with zero failures, errors or skipped tests. This includes seven new regression
tests for the recovery corrections. Build output includes the game JAR. No live
two-laptop or graphical acceptance is claimed. Changes remain local and uncommitted.


Word-answer hint update (13 November 2026): the server sends private
`QUESTION_HINT_AVAILABLE <active-id> <0|1>` metadata after a question and alongside
shared final questions/restoration. The client shows Need a hint? only for an eligible
current question. Hint requests remain server-validated and read-only. Rebuild and
restart both clients and the server together for this additional metadata.


Word-hint verification (13 November 2026): full offline Maven verify passed **262 tests**,
zero failures, errors or skipped tests, including word-answer hint coverage, numeric
exclusion, clue preservation, availability rendering and requester-only socket routing.
Live visual acceptance remains pending. Nothing committed or pushed.


Connection retry correction (13 November 2026): the menu waits for an accepted
lobby (with a bounded wait), not just a TCP socket. Full-game/rejection errors stay
visible when late background work completes and wrap within the connection card.
A new Host attempt waits for this window's previous hosted server to stop before
binding port 5000. An unrelated standalone server is never stopped automatically.
When replaying against a continuing server, use Play Again on the result page;
returning to Main Menu still leaves the session and does not free reserved seats.

Question-scroll correction: the parchment frame, both rolls, heading and answer
controls remain fixed while the question/hint body scrolls. Narrow-window spacing
keeps the controls and text clear of the lower roll. Main Menu during a session
asks Leave game / Cancel and warns the host that leaving disconnects both players.


Connection-retry verification (13 November 2026): full offline Maven verify passed **268 tests**,
zero failures, errors or skipped tests. This includes fixed parchment scrolling,
connection error persistence, join acceptance/timeout and hosting again on the same
port after timeout and shutdown. The minimum-size connection error preview was
inspected offscreen. Live Host/Join interaction and two-laptop acceptance remain
pending. Nothing was committed or pushed.


Finale-circle correction (13 November 2026): the visible gold seal and server
interaction share one ellipse in map coordinates, including fractional player
offsets. E no longer requires the single F tile. Clicking a received floor point
inside the circle sends the existing INTERACT; the server still validates the
player's position, both players' presence and completion of all six route gates.
Outside the seal, centre interaction explains how to enter the final puzzle instead
of asking for a key/clue. A bottom-of-courtyard prompt says Click inside circle or
press E. The gold surface is filled completely, with visible engraved inner rings
and spokes, clipped to received floor. CENTRE metadata keeps it world-anchored;
no additional terrain or player position is disclosed and no new wire message is added.


Finale-circle verification (13 November 2026): full offline Maven verify passed **275 tests**,
zero failures, errors or skipped tests. New checks cover multi-tile/fractional circle
interaction, eligibility, shared real-socket finale opening, camera-correct clicks,
pause gating and a fully filled floor-clipped gold seal. An offscreen courtyard
preview was inspected. Live acceptance remains pending. Nothing committed or pushed.


## Main Menu rejoin (14 November 2026)

Returning to Main Menu closes the joined socket while privately retaining that
player's token in this menu window's memory. Choose Join with the same server address
and player name to reclaim the existing slot; it does not add a third player.
The prior avatar, route and server progress remain authoritative. During recovery,
the game resumes after restoration/synchronization. After timeout or recovery expiry,
the result page is restored, where Play Again requests a fresh lobby for both players.
Returning after recovery expiry never resumes the expired round.

If the server restarted and rejects the old token as UNKNOWN, the client opens a new
socket and sends a normal JOIN. A brief BUSY response is retried within a bounded wait
while the previous socket finishes closing. No private token is displayed, logged or
written to disk. Changing address/name, using another app window or restarting the
application does not reuse this window's saved identity. Host still starts a fresh
server; leaving a hosted session still stops it. No server seat-removal, timer or
gameplay rule changed. Earlier notes requiring a server restart after every menu
exit are superseded for a saved same-window/same-address/same-name joined session.


Menu-rejoin verification (14 November 2026): full offline Maven verify passed **281 tests**,
zero failures, errors or skipped tests. Six new menu-rejoin tests cover saved-name/
address matching, timeout result restoration and Play Again, active motion recovery,
fresh JOIN after server restart, quick return while the old connection detaches,
and recovery expiry without resuming the ended round. All tests use local production
sockets/offscreen components; live graphical and two-laptop acceptance remain pending.
Nothing committed or pushed.


Centre placement/readability correction (14 November 2026): the fixed parchment
header has additional top clearance so The Final Trial does not overlap the gold
border. The elixir is now at (F-row, F-col + 2), entirely outside the circle on its
right. FinaleLayout shares that position between renderer and server. Its floor
cell is a solid pedestal for both free steps and legacy movement; players can walk
around it through the surrounding courtyard. No map file or message format changed.
Player/prop drawing is sorted by feet so players behind the pedestal do not draw
over it; the existing 0/3–3/3 purple fill and shared progress are unchanged.

The north-bank gate now uses uniform frame scaling at its natural artwork aspect
ratio, with an upright 1.5-tile height and matching wall sections. Its base remains
at the grass/stone boundary. The sprite extends upward only over received blocked
cells; camera cropping can naturally hide parts outside the current view. Both
door leaves retain their existing opening timeline and settled pose. No new world
beyond the gate is added. Rebuild/restart server and both clients for the pedestal
collision; this supersedes the older decorative-only elixir placement description.

Centre-layout verification (14 November 2026): full offline Maven verify passed **286 tests**,
zero failures, errors or skipped tests. Checks include pedestal blocking from four
sides, walking around it, fill rendering, natural gate aspect ratio and leaf visibility.
Offscreen parchment/courtyard/closed/open gate previews were inspected. Live graphical
and two-laptop acceptance remain pending. Nothing committed or pushed.


Avatar contrast and closer elixir (14 November 2026): Azure, Crimson and Amber now
share deeper directional shading in both idle and walking artwork. At asset load,
each of the 24 walking poses matches its avatar/direction's idle shadow, midtone
and highlight luminance. Alpha and colour proportions are retained; images are
cached, with no pixel processing during repaint and no source PNG replacement.
Side-by-side previews and luminance measurements were checked for all directions.

The elixir artwork and solid one-tile pedestal rectangle move 0.25 tile inward,
to a left edge of F-col + 1.75, immediately outside the circle's rightmost rim.
FinaleLayout shares the fractional shift with rendering and free foot collision.
Legacy tile-centre movement still rejects the occupied pedestal cell. The jar
retains its size, fill/progress and depth ordering. Rebuild/restart clients and
server together so this fractional collision boundary agrees.

Latest verification (14 November 2026): full offline Maven verify passed **288 tests**,
zero failures, errors or skipped tests. All 24 walking frames match the idle tonal
range within the regression tolerance; transparency, animation silhouettes, shadows
and the closer pedestal collision checks pass. Offscreen avatar and courtyard
previews were inspected. Live acceptance remains pending. Nothing committed or pushed.


## Moonlit menu and final arrival seal (14 November 2026)

The approved introduction retains its composition, clothes and scenery, with subtle face/hair differences for both boys. Avatar selection uses separate transparent
front-facing Azure, Crimson and Amber portraits, equal teal glass cards, polished gold
frames and a highlighted selected card. Text, mouse/keyboard choices, Continue, Back,
Host/Join and Ready remain live controls. The moon remains visible as the window resizes.
Gameplay sprites/animation are separate and keep their existing elevated art and depth.

All three Wonders pairings preserve their original clothes, scenery and composition, with the same subtle boy face/hair differences as the introduction and selection portraits. Azure + Amber, Azure + Crimson
and Crimson + Amber are selected using the authoritative avatar pair in either route order.
The previous gate ending page is replaced. Victory has one upper-right Back to Main Menu
control; timeout/recovery-failure pages retain Play Again and game/chat navigation.
Returning to a game menu still requires the existing leave confirmation.

Two matching curved vine-and-flower fences surround the final circle, with equal left/right
entrances. Server foot collision blocks both rail arcs; legacy moves cannot jump across them.
The slender jar stands outside the seal at front-right, anchored at F-row+1, F-col+1.75,
with a .70-tile footprint shared by rendering and collision. This supersedes the older
one-tile jar placement notes above. Its purple fill remains server-driven, 0/3 through 3/3.
Both players must stand inside the question circle while answering the final questions.

The final arrival step adds FINAL_EXIT <sessionId> <arrivalCount>. Recovery restores this
armed stage instead of incorrectly opening the gate at 3/3. It preserves stopped time,
the full jar and player positions; normal 60-second disconnect recovery still applies.
Rebuild and restart server and both clients together for the new geometry/message.


Final local verification (14 November 2026, 05:04 +05:30): offline Maven verify passed 298 tests with zero failures, errors or skips, and built the JAR. The full suite includes real local production sockets, two-player traversal and final arrival activation. Offscreen menu/finale previews and a separate live-control/fade timing probe passed. Native desktop and two-physical-laptop Wi-Fi/Firewall acceptance remain pending.

The approved parchment How to Play card appears after avatar selection and before Host/Join.
Understood (or Enter) continues; Escape returns to selection. The card explains movement,
keys, hints, gates, clues, chat, the final question circle, the separate golden platform and
the shared timer. Screen margins use a cached blurred backdrop; baked-in buttons and text
are never mirrored. The engraved gate platform has two standing marks and a visible gap
from the question fence; its displayed position and server arrival checks share geometry.
