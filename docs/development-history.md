# Development milestone history

Archived on 13 November 2026 from the previous README. These entries record
successive development stages, historical test counts and checks pending at those
stages. They are not the current feature list or setup guide. Later entries supersede
earlier entries. Use the root README and networking contract for current behavior.

---

# Convergence Maze (EC5205)

A cooperative Java socket game by Harshan J.J., Rathishan M. and Anusikan S.
The agreed game now has **two players**, one on each route; both win or lose together.
Java 17+, Maven, Swing, TCP port 5000. No application runtime libraries are required;
JUnit is used only for development tests.

## Current milestone: dungeon theme, stone edging and static player artwork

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
  collection, route-specific key offerings and floor views for collected keys/consumed clues.
- Six one-shot clues: each guides the other route's matching choice, with neutral
  submission feedback and retained server-side hints. Neither player is told correctness.
- Clues share the six unavoidable choice tiles. Entry is allowed; departure waits
  for your own submission and the matching incoming hint. A persistent label explains
  what is missing. Early hints count and trap returns never relock released checkpoints.
- Three sequential shared final questions and a static jar indicator: either player
  answers, and three correct answers win for both while chat remains available.
  The jar decorates a visible floor beside F, using only the authorised 5 x 5 view.
  The compact timer/checkpoint header reserves no jar space; the maze stays centred
  at the largest square fitting beside chat and above visible question controls.
- The existing-width sidebar separates Notifications above Team Chat with an adjustable
  vertical divider, initially about one-third/two-thirds. Both histories wrap and scroll
  independently. New entries follow only when you are at the bottom. Team Chat has its
  own input and Send button; hints and game/connection notices stay in Notifications.
- Warm brown brick imagery decorates only the unused area outside the largest-fit maze
  square. Sand textures cover existing floor/start cells; the existing forest-green grass
  texture fills every blocked wall cell completely. Grass-looking walls remain impassable.
  There is no new grass tile type or walkable terrain. Dark surfaces, restrained gold
  borders, readable text and explicit button/focus
  states theme the sidebar, question controls, timer and checkpoint line. No map tiles,
  server rules or protocols are changed by this cosmetic pass.

**This is an exploration build, not a complete round.** On both routes, stand on
keys 1-9 or clues 1-3 and press E for a private question in a nonmodal answer panel.
QuestionBank now loads categorized pools of 50 KEY, 20 CLUE and 10 FINAL prompts.
It assigns 18 key and six clue questions from their own categories without replacement,
plus three final questions, stable for the lifetime of the server's game state.
Wrong key answers allow unlimited retries without a time penalty. Each route's keys
{1,2,3}, {4,5,6} and {7,8,9} permit opening only its gates 1, 2 and 3 respectively.
Collecting keys does not open a gate. Approach its adjacent corridor cell, press E,
then choose **Place Keys** in the goblin gatekeeper panel. The server checks the exact
key set, route, active interaction and proximity before opening once. The keys remain
recorded as collected progress. Open gates retain their pillars and two opened leaves.
Cancel or move away to end an interaction; press E to reopen the same object's question.
One valid clue submission consumes it even when wrong; the other player receives an
absolute direction at their matching choice without learning whether the hint is correct.
Consumed clues render as floor, retaining their logical choice/checkpoint identity.
At a checkpoint, blocked movement keeps the question open. E, answering and chat stay
available; cancellation, blanks and rejected answers do not satisfy submission. Either
valid clue outcome counts. Release uses retained server facts, without requiring the
partner at the matching checkpoint or a delivery acknowledgement.
Once both connected players finish all their gates and enter the shared centre,
either can stand on F and press E. The same final session opens for both, with one
blank per answer letter and jar progress from 0/3 to 3/3. Final answers may contain
multiple alphabetic words, trimmed and case-insensitive, with single internal spaces.
The protocol supplies only total letters excluding spaces, so blanks do not reveal word
boundaries. Accurate word grouping needs a separately coordinated protocol extension.
Wrong answers retry freely without
deducting time. Closing the panel does not reset progress; reopening restores it.
At 3/3, both see: "Congratulations! The gate to a world of wonders is open. Your adventure begins!"
Movement and further answers stop; chat stays open. Detailed jar-fill and gate-opening
animations are deferred to the visuals milestone. No additional world is implemented.
The first pass adds textured environments and reusable gaming-style controls; vessel artwork,
object sprites and animations remain future visual milestones listed below.

The shared timer starts at 20:00 only after both connected players press Ready.
Traps deduct 60 seconds. Victory or timeout ends the round for both players; the result
screen offers Play Again (request a fresh lobby), Main Menu, and View Game / Chat.
The server owns reset and never starts another countdown without both Ready.

Heartbeat detection and token recovery are integrated in the networking backend.
The UI disables gameplay and displays the recovery status; the backend pauses the
shared timer and allows 30 seconds after detection to recover. A live client can
reconnect automatically; restarting the program loses its in-memory token. Leaving
a hosted session stops that server and disconnects both players. Leaving a joined
session does not free its server-side seat; starting another session may require
the host to restart. See docs/networking/CONTRACT.md for the backend contract.

User-confirmed manual checks: collecting keys 1-9 and opening Gates 1-3 on both routes.
The user also confirmed clue interaction works manually, without confirming every
clue scenario. For this milestone, the user reported tested gameplay working and the
maze size correct, and confirmed the sidebar layout and adjustable divider. These broad
confirmations do not verify every individual scenario; see the hand-off checklist.

## Run in Windows / IntelliJ

1. Open `pom.xml` as a Maven project. Set the project JDK to 17 or newer.
2. Build using the Maven `verify` action (or `mvn verify` in a configured terminal).
3. Run `com.convergence.client.ClientMain`. It opens the main menu; a separate server
   process is not required when using Host Game.
4. Click Play. Enter your name, then Host Game. The lobby displays the host IP.
5. Run ClientMain again (Allow multiple instances) or on the second laptop. Click Play,
   enter a different name and the host IP (127.0.0.1 on the same laptop), then Join Game.
6. Both players click Ready. Gameplay and the shared countdown start together.
7. Use arrows/WASD and E; chat stays separate from Notifications. At an outcome,
   Play Again returns both players to a fresh lobby where both must press Ready again.
8. For two laptops, use the same Wi-Fi/hotspot and allow inbound TCP 5000 on the host
   if Windows Firewall asks. No live two-laptop result is claimed by this UI milestone.

CLI from the repository root, after compilation:

```powershell
java -cp target/classes com.convergence.server.GameServer
java -cp target/classes com.convergence.client.ClientMain 127.0.0.1 PlayerA
```

Run the server and each client in separate terminals. Swing requires a graphical display.
Tests launch temporary servers on OS-assigned ports and do not need a display or port 5000.

## Development-only answer shortcut

Disabled by default. In IntelliJ, open **Run > Edit Configurations**, duplicate the
GameServer Application configuration and name it **Server - TEST MODE shortcuts**.
Keep main class `com.convergence.server.GameServer`; set **Program arguments** to:

```text
--dev-shortcuts
```

Start this server, then the two normal ClientMain configurations (`127.0.0.1 PlayerA`
and `127.0.0.1 PlayerB`). The server prints a clear TEST MODE warning. Stand on each
own key/clue, press E and submit `qqq`; it counts as correct only for a valid current
interaction. At the eligible finale, submit `qqq` separately for each of the three
questions. Surrounding whitespace is allowed; `QQQ`, `qqqq` and extra words are not
shortcuts. Ordinary correct answers still work. Checkpoints and all validation remain.

For normal play, the assessed demo and submission, stop that server and use a normal
GameServer configuration with **empty Program arguments** (or only the numeric port).
Removing the argument requires restarting the server. Clients cannot enable the mode;
in normal mode `qqq` is checked as an ordinary answer. The default port remains 5000;
no shared gameplay configuration is changed.

This saves answer lookup, not traversal. It is not a finale-preview or recovery feature.
Closing a client keeps its reserved server slot/progress, but a replacement client cannot
reclaim it; restart the server and both clients for a fresh development session.
An automatic completed-route finale preview is only proposed in the foundation hand-off,
not implemented. Shortcut runs do not replace normal-answer full gameplay testing.

## Agreed rules and remaining features

- Implemented for all nine keys on each route: stand on your own key tile and press E.
  Only that player can submit its active answer while still on the tile. Correct answers
  collect once; wrong answers retain the question for unlimited retries without a penalty.
- Each route's keys 1–3, 4–6 and 7–9 must be explicitly offered at gates 1, 2 and 3 respectively.
- Implemented: **A's Clue n helps B's Choice n; B's Clue n helps A's Choice n.** Submit once per
  clue per round, then disable it. Correct answer sends a correct direction to the other
  player; wrong answer sends a wrong direction. Both outcomes show the answering player:
  "Clue submitted. A direction has been sent to your partner."
  The partner sees only the numbered direction. Only stepping on a trap costs a minute.
- Clues and choices share matching route/number identities at A (4,3), (16,9), (26,3)
  and B (4,43), (16,37), (26,43), using zero-based row/column coordinates. Former clue
  tiles are floor; all other geometry is preserved. No lives or rescue systems.
- Implemented: Ready-based countdown, shared timeout loss and lobby UI integration.
- Implemented: shared-centre visibility remains limited to the 5 x 5 view. Both connected
  players must finish all route gates and currently be in the centre to open or answer
  the three-question finale. Either can answer; correct answers atomically fill one third
  of the shared jar. Stale/duplicate answers cannot skip questions. At 3/3 both win.
- Shared outcomes, result navigation, explicit return to lobby and fresh-round reset
  use the networking backend. A new round keeps the map and players, clears progress
  and assigns new questions. Position-only GameState.restart() is not the round reset.
- Heartbeat failure pauses gameplay/time; automatic token recovery restores authoritative
  progress. The UI shows pause/retry status and suppresses repeated restored hints.
- Mid-round restart agreement is not supplied by the current backend. Play Again is
  available after an outcome; no local-only restart or unsupported command is sent.

## Next visual milestones (not implemented)

- Implemented on the menu branch: Main Menu, Host/Join, Ready Lobby, Game and Result.
  Controls use HostedServer, NetworkClient and ClientSession; no wire-format changes.
- Three front-facing avatar cards select Azure, Crimson or Amber; the server shares
  the chosen appearance independently of route A/B. Random selection is also available.
- Golden keys with server-confirmed collection animations.
- Route gates progressing from black to silver steel; a gold final gate with opening animation.
- Combined H/clue checkpoint glowing edges: suggested gold while waiting and brief green
  on release. Release styling must never reveal clue correctness.
- Reddish-purple elixir vessel with animated 0/3-3/3 filling.
- Directional/walking animations for the approved blue Player A and crimson Player B designs.
  Separate static transparent idle sprites are now implemented; the boards are never loaded.

The static environment pass uses five generated standalone PNG resources under
`src/main/resources/textures/environment/`: grass, sand-path, side-bricks, maze-wall
and charcoal-stone.
The built-in imagegen tool generated separate full-surface materials from the approved
palette, not crops of either reference board. Full prompts are recorded in that directory's
`generation-prompts.json`. This follows the material direction rather than claiming an
exact reproduction. Cached images and fixed world anchors prevent repaint/camera flicker.
Object colours/labels remain placeholders until individual replacement artwork is ready.
PlayerAssets caches separate transparent blue-hooded A and crimson-caped B PNGs under
`src/main/resources/sprites/players/`, with full built-in imagegen prompts recorded there.
PlayerSpriteRenderer aligns feet consistently, adds soft ground shadows and separates
both identities side-by-side on a shared tile. Only the current VIEW and server POS entries
produce sprites; HIDE_PLAYERS clears the partner. Occupied object labels use a small badge
above the artwork. There are no walking animations or visibility/network changes.

Directional animation remains blocked on production-ready assets. Two generated blue-player
atlas trials repeated stride silhouettes and drifted between foot baselines; neither is loaded
by the game. Both characters still use the approved static artwork. Before animation is wired,
coordinate explicit STEP/SNAP/HOLD metadata for VIEW/POS with the networking owner: the current
coordinate-only messages cannot reliably distinguish an adjacent teleport from a normal step.
See the foundation hand-off for the proposed contract and asset requirements.

The stone maze-wall PNG is retained as an unused asset; the active wall appearance is grass.
Grass/path edges now add charcoal-black contact shadows and a narrow irregular fringe over sand.
The renderer's single tuning block defaults to 32% peak opacity and a smooth fade over
5% of a tile from the visible fringe edge, keeping the contact darkening out from under grass.
Upper-left lighting makes shadows cast down/right stronger. The separate edge renderer
uses only visible neighbours, combines corner shadows without darkening twice, and leaves
adjacent grass tiles seamless. Object placeholders and player markers remain unobscured.
The edge pass is now joined into one premultiplied-alpha overlay before resizing, removing
per-tile filtering seams and transparent-green colour bleed. A separate weak frame shadow
fades inward only beside actual brick margins. It adds no map walls or internal tile borders,
does not shrink the square, and is painted below labels, the jar and sprites.

StoneEdgingRenderer adds small charcoal-textured stones only along known grass-to-sand
boundaries, with occasional moss overlap. Shapes and texture samples are world-anchored;
rounded corners require visible adjoining paths, and the middle of each passage stays clear.
The stones reuse the grass edge's existing contact shadow. Their standalone cached material
is charcoal-stone.png; its built-in imagegen prompt is included with the other textures.
The player renderer's existing shadow is now a flatter charcoal oval tied to the feet,
with a soft outward fade and a slight lower-right offset. Static character assets are unchanged.

The theme/environment passes are automatically checked; live focus, hover, resizing and
two-client checks remain unverified until explicitly confirmed. Earlier user confirmations
refer to the pre-polish gameplay, maze size and sidebar, not this new appearance.

## Team starting points

| Owner | Files / next task |
|---|---|
| Harshan | `game/*`, map resources, UI classes except `NetworkClient`; keys/gates/clues integrated; owns visibility rules and permitted updates, coordinating routing and future recovery integration with networking |
| Networking owner (Rathishan or Anusikan) | `GameServer`, `ClientHandler`, `Lobby`, `NetworkClient`; transport and handler wiring implement Harshan's visibility/update-routing requirements; coordinate Ready and recovery contracts |
| Features owner (other teammate) | `GameTimer`, `QuestionBank`, `ChatRelay`, `questions.txt`; question assignment/checking, countdown and reset contracts |
| Shared | Coordinate `Protocol.java`, `GameConfig.java` and test/dependency changes before parallel work |

The merged features branch supplies categorized questions, countdown and validated chat.
Formal networking/features role selection remains to be recorded; preserve teammate work.
See [the foundation hand-off](docs/two-player-foundation.md) for map resources,
protocol changes, test coverage and the next integration sequence.

## Git workflow

Work on a feature branch, test, open a pull request and get teammate review before
merging into `main`. Preserve existing changes before updating branches; do not
replace the repository with the older ZIP. Keep `main` runnable.


## Dark garden visual milestone

### Environment and frame

Dark charcoal paving and deep-green grass replace the earlier sand/bright grass palette.
The legacy SAND material identifier now loads dark paving. Buried bones/skulls and
pumpkins decorate only visible blocked grass; decoration has no gameplay effect.
Dark textured stone margins, winding vines with mixed-size leaves and sparse seeded
webs frame the unchanged largest-fit maze square. Placement is stable across redraws.
No extra terrain, hidden tiles, map coordinates or collision rules are introduced.

### Characters and walking

Blue/crimson avatars use approved elevated painterly four-direction artwork at 64%
of tile height, with a common foot anchor, soft contact/cast shadows and side shading.
Two cached frames animate confirmed adjacent VIEW/POS steps; side poses alternate a
wide stride and narrow passing step. Idle resumes after 220 ms without another step.
Direction-key input may turn the local character even when movement is blocked, but
rejected moves do not start a new walking pulse. Trap tiles/returns, larger jumps and
WIN/LOSE stop walking. Hidden partners are never drawn from retained animation history.
All three avatars have directional/walk assets. Main-menu choices are shared by the server;
route A/B identity stays independent of the chosen appearance.

Existing messages lack movement-cause metadata: future one-tile non-trap teleports
need an explicit snap hook coordinated with networking/reset/recovery. Full round
reset must clear animation/history and confirmed-key effect state. No server or
protocol files changed in this milestone. Wall-only partner turns are not transmitted.

### Objects

- Antique gold keys are smaller, with ground shadows. Standing on a key brings it
  above the head; own-route KEY_FOUND starts an 850 ms rise/sparkle/fade effect once.
  Wrong answers and cancellation never collect or animate a reward.
- Clue/choice checkpoints use gold borders over path material; K/C/G/F number badges
  are hidden, while authoritative IDs and numbered hints remain unchanged.
- Steel route gates face their visible corridor with stone supports on known grass
  banks. Horizontal passages use a 75-degree plan angle. Open gate views retain their numbered open state and two swung leaves. The final gate is gold, with a static open pose at progress 3/3.
- Traps use a recessed stone spike pit over path ground instead of red/T placeholders.
  The existing server checkpoint return and shared 60-second deduction are unchanged.
- The existing progress jar stays near F. The reddish-purple elixir redesign,
  filling animation and shared final-gate animation remain planned.

### Verification and remaining integration

Maven offline verify passed 122 tests, with zero failures/errors/skips. Rendering checks
cover clipping, foot anchoring, privacy, walking timing, distinct side-leg silhouettes,
trap bounds and existing gameplay/socket regressions. Installed asset/game previews
were rendered and inspected. User approved the garden/frame appearance and trap design;
front/back walking was reported working. Revised side walking still needs live testing.
No new live Swing results are claimed. Check all directions, stop/wall/checkpoint
behaviour, traps, shared-centre separation, resizing, focus, chat and WIN/LOSE manually.

Asset generation records are beside the image resources. Preview files, rejected
samples and backups stay under ignored target/. No IDE settings or build output belong
in the commit. Host/Join menus, avatar selection, Ready-triggered start, full reset and
recovery remain future integration work, subject to the current teammate baseline.

Planned menu flow: Main Menu -> Host Game or Join Game -> connected lobby with both
players Ready -> Game -> Result. Host starts one server and connects its own player;
Join accepts the host address. Main menu/result/restart flows are not implemented here.


## Wizard question UI (local implementation; live checks pending)

- A small, gently pulsing key hint uses only the current authoritative centre tile.
  It hides while a question is open, on key collection, on leaving the key and after
  WIN/LOSE. It passes mouse clicks through to preserve maze click-to-focus.
- Pressing E keeps the existing INTERACT flow. Only the received server question
  reveals the approved large wizard and a parchment question panel on the left.
  The portrait and scroll are decoded/reduced once; a brief local dust entrance
  runs on opening, not on every key-tile visit. No modal dialog or gameplay pause.
- On wide windows the left column uses existing decorative wall space, retaining
  maze bounds. Smaller windows reserve a column beside the maze, which then fits
  the remaining space; parchment can scroll vertically. Server visibility is still 5x5.
- Key/clue/finale messages, free key retries, one-use neutral clues, shared finale
  progress, cancellation and movement-focus restoration reuse existing actions.
- Notifications and Team Chat use matching teal/gold frames, serif text and themed
  scrollbars. Histories, adjustable divider, 220-pixel sidebar width, Send/Enter and
  independent scroll-follow behaviour remain in place.
- UI files separate cached artwork (WizardAssets), portrait entrance (WizardPortrait),
  scroll painting (ParchmentPanel), controls (QuestionPanel/AnswerField), positioning
  (WizardPlayArea), key hint (InteractionPrompt) and sidebar frame (DungeonSectionBorder).
- No server/protocol/game-state or map edits. Menus, avatar selection, recovery and
  full reset remain separate milestones. Round reset must clear wizard/prompt end state.
- Manual checks: enter a key tile, press E, read/answer/retry/cancel, move away,
  test clues/finale and WIN/LOSE; resize wide/narrow; use chat, divider and scrollbars;
  verify Tab/Enter and clicking the maze restores movement focus. No live Swing
  results are claimed. Generated asset records are in sprites/ui/generation-prompts.json.

Wizard UI verification: full offline Maven verify passed 126 tests, no failures/errors/skips;
wide and narrow offscreen previews were inspected and text spacing refined.
Live keyboard/visual acceptance remains pending; changes are not committed or pushed.


### Wizard readability and feedback refinement

- Key hint uses brighter, nearly steady sans-serif lettering. Questions use wrapped,
  dark 17-point sans-serif text on parchment with one vertical scrollbar.
- The parchment overlaps the wizard base to remove the visible gap. Transparent
  overlapping components disable optimized sibling painting; the viewport uses
  simple scrolling to avoid copying stale background pixels over artwork.
- Server-confirmed key/finale answers show a pleased wizard and "Correct! Well done."
  Wrong key/finale answers show a stern wizard and "Wrong - try again."
  Clues always retain a neutral portrait and "Clue submitted." No correctness is inferred.
- Completed key/clue feedback remains for 1.6 seconds; a new question cancels that
  pending close. Answer controls are disabled during completion feedback.
- Reaction PNGs are generated separately from the approved portrait using built-in
  imagegen; source names and the expression-edit prompt are recorded with UI assets.
- Development shortcuts remain server-only and default-off. Use `--dev-shortcuts`
  (with the hyphen) on GameServer, then enter `qqq` into the normal answer field.
  The launch flag does not control client artwork or layout.
- Manual checks still needed: repeated wrong/correct answers, scrolling a long question,
  resizing/repainting while moving, clue neutrality and both finale displays.


### Optional question hints and checkpoint reminders

- The parchment offers **Need a hint?** for KEY and FINAL questions. One short hint
  appears only when requested, without collecting keys, consuming clues, advancing
  final progress or deducting time. The normal countdown continues.
- QuestionBank loads `question-hints.txt`: `exact prompt|guidance`. All current 50 KEY
  and 10 FINAL prompts have guidance. `questions.txt`, category pools, constructors,
  answer checking and selection APIs retain their existing format and behavior.
  New or reworded prompts need matching hint entries; otherwise the server reports
  that guidance is unavailable. Custom stream-loaded banks can omit hints.
- Shared interface addition: `REQUEST_HINT <active-id>` -> requester-only
  `QUESTION_HINT <active-id> <guidance>`. Server validates player/session, position,
  active token, availability and finale eligibility. Repeated requests are stable.
  Rejections use existing INTERACTION statuses. CLUE is deliberately excluded.
  Clients ignore hints for closed/replaced questions. Rebuild client/server together;
  networking and question-service owners should preserve these contracts.
- A blocked checkpoint movement produces requester-only
  `INTERACTION - CHECKPOINT_WAIT <action>`. It explains whether the player must
  answer their clue, await their partner's direction, or both. One notice per unmet
  state avoids held-key flooding, preserves the open question and leaves chat usable.
- Route gates now use near-black iron, cold highlights, pointed bars and dim reddish
  lock details with darker supports. The golden final gate remains distinct.
- Manual checks remain: hints for keys/finale, stale responses, longer parchment
  content while resizing, the three checkpoint reminders, gate visibility and focus.


### Server-authoritative free movement (working branch)

- Modern clients hold WASD/arrows to request small steps every 50 ms. Opposite and
  perpendicular keys select the most recently pressed direction; there is no diagonal
  speed bonus. Releasing keys, typing, opening questions, losing focus, disconnecting
  or receiving WIN/LOSE stops input. The server has no continuing movement intent.
- Positions retain map row/column plus signed fixed-point offsets from the cell centre.
  1000 units equal one tile; each accepted request moves up to 120 units. The server rejects
  requests closer than 45 ms apart. Clients never send target coordinates or speed.
- A 160-unit foot collision radius blocks grass, route boundaries and closed gates.
  Keys/clues remain numbered interaction areas; E works while inside the current area.
  Moving within it preserves the pending question; leaving invalidates it. An unreleased
  clue checkpoint centres and holds the player until both existing requirements are met.
- Trap entry is handled once on the server, deducting one minute and snapping back to
  the choice centre. Position-only restart also clears offsets. Existing answer rules,
  hints, gates, shared finale, chat and timer remain authoritative.
- Protocol addition: `STEP <UP|DOWN|LEFT|RIGHT|STOP>`; STOP selects free mode and
  acknowledges the position. `MOTION <id> <row> <col> <offsetX> <offsetY> <facing>
  <version> <STEP|SNAP|HOLD>` sends a monotonic authoritative revision. Modern clients
  ignore stale revisions and interpolate only confirmed nearby positions. SNAP never
  walks across the map. Old MOVE remains a compatibility path for legacy clients/tests;
  once a player selects STEP, the handler rejects MOVE for that player.
- The server sends unchanged route-filtered 5x5 VIEW data on cell changes, never extra
  tiles for rendering. A closer four-tile camera uses the outer received tiles as a
  movement buffer, with a fixed decorative vine rim. Partner MOTION follows the same shared-centre filter as
  POS; unjoined sockets receive no positions. No terrain is generated or resized.
- Networking/recovery integration must preserve offsets, facing and motion revisions,
  send a SNAP with the authoritative VIEW on restore/reset, and disable input while
  paused. This change does not implement heartbeat recovery, Ready or full round reset.
- Rebuild server and both clients together. Manual checks remain: free movement across
  both paths, wall/gate corners, checkpoint wait states, traps, keys/clues and finale,
  typing/focus/Alt-Tab, resize/camera pans and two-laptop latency. Automated checks do
  not establish live Swing smoothness or LAN performance.


### Walking speed and camera refinement

- Normal walking is now 2.4 tiles/second (120 units per 50 ms request), up from 1.6.
  Wall contact clamps the final small step to the collision boundary.
- The camera follows the same interpolated confirmed world position as the character.
  Duplicate actor targets do not restart interpolation; STOP settles with HOLD instead
  of a teleport SNAP.
- Environment artwork is cached at the actual viewport resolution and rebuilt only
  for a new VIEW or resize. Actors/objects remain dynamic. No extra map tiles are cached.
- Frame shadows stay fixed to the viewport edge. Both game sockets enable
  TCP_NODELAY for small input updates. No camera translation exposes black strips.
- Live checks still needed: walking pace, background stability, stopping, corners,
  resize/camera fog strips and performance on two laptops.


### Smooth camera and bounded view buffer

The earlier fixed-frame workaround removed black bands but caused one-tile camera jumps.
Free movement now renders a closer four-tile span inside the same largest-fit square.
The server still sends exactly 5x5 route-filtered tiles; the outer strip supplies the
camera buffer. A fixed dark-green vine rim covers 0.16 tile on each edge. Camera limits
keep every pixel inside that rim within the current authorised view, even during delayed
updates. There is no extra map request, historical terrain cache or inferred terrain.

Camera translation and actor drawing use the same interpolated world position. Changing
the VIEW origin by one cell therefore cancels the corresponding local-coordinate shift;
normal cell crossings do not recenter the camera by a full tile. Traps and restart snaps
remain immediate. Legacy tile clients keep their existing presentation.

Live checks remain: walking across several cells on both axes, immediate reversals,
stopping, traps, resizing, question controls, focus and two-laptop latency. Automated
geometry/image checks do not establish live frame rate or network smoothness.

### Overgrown viewport surround

The visible stone rim and broad masonry margins are replaced by deep-green garden
texture and winding vines. The narrow opaque foliage edge still covers the camera
buffer; mixed leaves soften its outline. Decorations remain screen-anchored and
contain no map information. Existing sparse webs are retained in the outer margins.

### Free-movement milestone verification

- [x] Maven offline verify: 150 tests passed; zero failures, errors or skips.
- [x] User reported that the updated movement and presentation work fine.
- [ ] Detailed individual manual scenarios and two-laptop latency checks remain unverified.

This general live confirmation does not mark every manual checklist item as complete.
Rebuild server and clients together for STEP/MOTION. Recovery integration must preserve
fractional offsets, facing and revisions; Ready, full reset and recovery remain separate work.

## Menu UI and lifecycle integration (12 November 2026)

ClientMain opens MenuWindow. Each screen has its own file: MainMenuScreen,
ConnectionScreen, LobbyScreen, GamePanel and EndScreen. GameWindow remains a
compatibility wrapper for DevLobbyLauncher. MenuScene/MenuAssets supply reusable
styling and cached clean background artwork; all text, inputs and buttons are real Swing.
Exact built-in imagegen prompts are recorded under sprites/menu/generation-prompts.json.

Connection work and hosted-server shutdown run off the Swing thread. An attempt identity
prevents late connection results from reopening an abandoned session. Network events
are marshalled to Swing before changing views. START/PAUSE/RESUME control input;
RETURN_LOBBY clears victory flags, question IDs, retained hint notifications, effects,
view/motion revisions and jar state before applying the server's fresh state. Chat remains
available after outcomes through View Game / Chat. Main Menu closes the session; as host
this stops the server for both players. It is not a round restart.

Verification: focused component and production-backend UI integration tests cover
validation, Ready states, phase-gated input, fresh motion revisions, restored hints and
repeated rounds. No live Swing, two-laptop or new individual manual scenarios are claimed.
Mid-round restart agreement, richer transitions and the in-game
elixir animation remain separate work.

Menu milestone checklist:
- [x] Separate main, connection, lobby, game and result components.
- [x] Existing backend actions/callbacks connected; no server/protocol changes.
- [x] Full offline verify: 219 tests passed, zero failures/errors/skips.
- [x] Final outcome text-width correction: 8 menu tests rerun and passed.
- [x] Normal/minimum-size offscreen previews rendered and inspected.
- [ ] Live two-window/IntelliJ interaction checks and two-laptop testing.
- [ ] Commit, push and review/merge.

In-game centre question behaviour works, but JarIndicator still draws the simple blue jar.
The new ending background includes the reddish-purple vessel; this does not replace the
in-game jar or implement elixir-fill/final-gate animations. Those visual tasks remain pending.


## Explicit gate offerings and presentation update (12 November 2026)

This replaces automatic route-gate opening. All three gates on both routes use
E nearby, then **Place Keys**. A valid offering opens the two gate leaves over 1.1 seconds;
recovered/already-open gates show their settled pose. Collision is released by the server
when the offering succeeds; the cosmetic animation does not add a server delay.

- Gate 1: "You escaped! But the maze is not finished with you."
- Gate 2: "Another barrier falls. Keep going, traveller."
- Gate 3: "You have passed my final gate. The shared challenge awaits."

These are gatekeeper lines; shared victory still requires the three-question finale.
Gate state survives reconnection and clears with the existing fresh-round rebuild.
The new `GATE` interaction and `j`–`l` VIEW encoding require matching client/server builds.
See `docs/networking/CONTRACT.md` for the shared interface.

Key/nearby-gate prompts sit to the player's right, leaving the face unobstructed.
Menu/lobby cards use translucent glass-style layers; controls remain readable real Swing widgets.
Seeded broken stone patches decorate outer grass only, clipped outside the playable square.
The goblin portrait was made with built-in imagegen; its exact prompt is stored alongside
`src/main/resources/sprites/gatekeeper/goblin.png`.

- [x] Explicit offering logic, gatekeeper, two-leaf presentation and layout implementation.
- [ ] Live two-client IntelliJ checks: all six gates, retry/cancel, recovery, fresh round,
      prompt placement, glass readability and resizing. Automated results are reported in the hand-off.
- [ ] Commit and push; manual merge after review.


Gate-offering verification: IntelliJ-bundled Maven offline `verify` passed **227 tests**,
zero failures, errors or skips (12 November 2026). This includes all six explicit gate
offerings, exact key sets, wrong-player/replay/distance/cancel rejection, retained recovery
views, the existing backend fresh-round rebuild, Place Keys command wiring, offscreen
prompt/glass/clipping checks, plus existing movement, socket, heartbeat and finale tests.
The initial full run exposed two older tests assuming automatic opening; both were
updated to make an explicit offering before the final passing run. Offscreen previews
were inspected; live Swing and two-laptop checks remain unchecked. No commit/push/merge.


Gate swing correction: route gate halves now rotate about fixed hinges using the corridor projection. They no longer flatten into thin lines; both barred leaves stay visible beside their supports. Swing artwork is clipped to the received neighbouring cells, including diagonal grass beneath the leaf tops. No server, offering, collision or protocol changes were needed.


## Front-facing avatar selection (12 November 2026)

Choose Azure (blue), Crimson (red) or Amber (gold girl) before Play; Random picks one
of those same three choices. The menu uses straight-on portraits, while gameplay retains
the elevated four-direction idle/walk sheets. The selected card has a gold highlight
and an accessible selected state. Existing blue/red portraits are reused; Amber's new
front portrait and exact built-in imagegen prompt are in `sprites/players/`.

The connection sends SELECT_AVATAR after JOIN. The server's Ready event queue validates
the choice in the lobby, before the player is Ready, then shares AVATAR snapshots with
selection-capable clients. IDs: 0 Azure, 1 Crimson, 2 Amber. Route A/B rules do not change.
Each avatar is reserved to one player; conflicting choices are rejected and can be changed in the lobby.

Selections live in PlayerSession, persist through token recovery and Play Again, and
update the gameplay sprites, lobby labels and victory-page characters. They can change
again before Ready in a later lobby via the shared command. This pass offers selection
on the main menu; it does not add a second in-lobby selection control. Closing the app
still loses its in-memory token, as documented in the existing networking lifecycle.

Client/server must be rebuilt together. Existing launchers that do not select retain
route-based defaults. No avatar positions, hidden terrain, answers or tokens are added
to the appearance snapshots. No live Swing or two-laptop testing is claimed.

- [x] Three selectable front portraits and Random control.
- [x] Server validation and shared appearance in gameplay/lobby/results.
- [x] Session preservation through recovery and fresh rounds.
- [ ] Manual two-client checks: different choices, Amber's four directions, shared centre,
      reconnect, Play Again, menu keyboard focus and minimum-size layout.
- [ ] Commit, push and manual merge after review.


Avatar verification: IntelliJ-bundled Maven offline `verify` passed **235 tests**,
zero failures, errors or skips (12 November 2026). Six new avatar tests cover menu
button/accessible state, all three directional/walking sets, authoritative rendering,
invalid identities, real-socket shared choices, pre-Ready validation, duplicate choices,
token recovery and Play Again preservation. Existing game/network tests also passed.
Normal 1360x900 and minimum 960x720 menu renders were inspected. `git diff --check`
passed. These are automated/offscreen checks; no new live Swing or LAN checks are claimed.
All earlier pending menu/gate work remains preserved; nothing committed or pushed.

- [x] Avatar automated verification and offscreen layout review.


## Shared centre presentation (12 November 2026)

- Notifications/Team Chat use a wider responsive sidebar (264-380 pixels), readable
  16px sans-serif history text, padded input and gold serif headings. The existing
  adjustable one-third/two-thirds split and independent scrolling are preserved.
- The final trial uses a cached front-facing wizard portrait. Victory switches to
  a matching joyful laughing portrait and the welcome: "Welcome to the Land of
  Wonders! Together, you have conquered the maze."
- The former blue JarIndicator is now a reddish-purple glass elixir on a pedestal,
  next to a visible F tile. Authoritative progress animates the fill in thirds.
- A decorative courtyard sigil paints only received floor. The front-facing golden
  final gate retains two leaves, which open after the accepted 3/3 update. Route
  gate rendering and server collision/progression rules are unchanged.
- The menu waits 6.5 seconds on live WIN before showing results, so the fill,
  opening and wizard welcome are visible. Main Menu/Results remain available.
  Session teardown and a fresh lobby cancel the delayed navigation.
- Restore settles the fill/gate without replay. Fresh rounds clear effects.
  No transport, shared message, server timer or map-coordinate change was needed.
- The generated composition is a design reference: the runtime uses existing
  tile coordinates and code-rendered gate/elixir artwork, not a screenshot overlay.

Manual checks still needed: two clients at the centre, all three fill steps, two
gate leaves, welcome-to-results timing, restored victory, Play Again, narrow/wide
layout, focus, chat and independent sidebar scrolling. No live Swing run is claimed.


Centre presentation verification: offline Maven verify passed **239 tests, zero
failures, errors or skips** on 12 November 2026. Four FinalePresentationTest checks
cover fill/open order, duplicate victory, restore/reset, clipped courtyard paint
and purple/alpha assets. Sidebar regression tests adopt the approved width.
Offscreen previews were inspected at 1600x950 and 960x720. No live Swing or LAN
acceptance is claimed. The earlier compile run caught duplicate removeNotify;
cleanup was merged into the existing method before the passing builds.

Victory portrait refinement: only WIN shows the joyful wizard with both open palms raised,
with the book removed. Intermediate final-question success retains the regular front
portrait. This is a static reaction pose, not a new arm/speech animation.

Viewport seam refinement: top and bottom vine stems now start from the right
corner so their horizontal run spans the full frame. This fixes the missing
horizontal foliage over the camera-buffer joins; side vines and visibility
bounds are unchanged. Live walking/resizing checks remain pending.


## Development-only finale preview

Run GameServer with `--dev-finale-preview` to skip route traversal for centre UI testing.
It is OFF by default; normal Host starts a normal server. Start this separate test
server, then use **Join** with `127.0.0.1` in both clients (do not choose Host).
Both real players must connect and press Ready. Preparation runs only at round
start and uses existing key/clue answers and gate offering rules, then places both
players on F. The final trial stays unopened at 0/3: press E and test all three
answers, fill states, gate opening, wizard welcome and results. No new network
command, recovery bypass or victory shortcut is added.

Program arguments: `--dev-finale-preview --dev-shortcuts` also enables qqq for the
three final answers. Removing `--dev-shortcuts` requires real answers. Play Again
creates a fresh round, and preview preparation repeats only after both Ready.
The server prints a TEST MODE warning and both clients receive a preview notice.
For normal play/assessment stop this server and use Host normally, or launch
GameServer with neither development flag. These flags belong to GameServer, not
ClientMain. This preview is not a substitute for a complete route acceptance run.
Centre manual testing remains unfinished until the user confirms the scenarios.


Premium centre correction: the final gate and matching gold side walls now render
only on the received blocked grass bank two rows north of F, with their base at
the actual stone/grass boundary. They no longer sit on the walkable courtyard.
Existing server wall collision keeps player feet in front, including before/after
victory; the new world remains a message, not an explorable extension. Map layout,
5x5 privacy and server progression are unchanged. The two textured door leaves
retain the server-triggered opening. Cached painterly frame/door/reliquary assets
replace the plain centre vector artwork, with generation records under sprites/finale.
The jeweled elixir retains the animated purple fill and 0/3-3/3 progress display.
Manual centre acceptance remains pending.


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


Victory visibility correction (13 November 2026): final door leaves now remain
in front of the persistent frame at a readable 65-degree open angle instead of
rotating nearly edge-on behind it. The settled open pose stays drawn during the
existing 6.5-second game-to-results interval and when revisiting View Game/Chat.
EndScreen uses the same front-facing portraits as the main-menu avatar cards,
including the selected Amber portrait, rather than elevated gameplay sprites.
Gameplay, server victory rules and routes are unchanged. Live acceptance pending.


Recovery correction (13 November 2026): missed retained clue directions now display
once after reconnection; already displayed directions are deduplicated per round.
If Play Again happened while a player was offline, reconnecting into the fresh lobby
replays a private reset before restoring state, so the next Ready/START accepts input.
An ended-round reconnect receives the authoritative outcome before LOBBY ENDED;
duplicate result callbacks do not restart victory presentation. Same-round paused
recovery retains open questions and typed answers. Existing message formats and
heartbeat/recovery timings remain unchanged. See docs/networking/CONTRACT.md.
