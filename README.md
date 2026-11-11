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
  collection, route-specific gate requirements and floor views for completed objects.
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
{1,2,3}, {4,5,6} and {7,8,9} open only its gates 1, 2 and 3 respectively.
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

The shared timer starts at 20:00 after both clients complete JOIN and counts down every
second. Traps still deduct 60 seconds. At zero the server sends LOSE, blocks movement,
interactions and answers, and the client closes its question panel and displays a loss
notification; chat remains available. Victory stops the timer. The confirmed target is
to start after BOTH players are Ready, not merely JOINed; that integration is unfinished.
Ready/lobby, restart agreement, full round reset and heartbeat/reconnection remain
server-coordinated work. Disconnected
players retain their allocated slots. Known-unavailable recipients block clue submission
without consuming it. Accepted hints stay server-side if delivery races with disconnect,
but delivery is not guaranteed. Restart the server between exploratory sessions.

User-confirmed manual checks: collecting keys 1-9 and opening Gates 1-3 on both routes.
The user also confirmed clue interaction works manually, without confirming every
clue scenario. For this milestone, the user reported tested gameplay working and the
maze size correct, and confirmed the sidebar layout and adjustable divider. These broad
confirmations do not verify every individual scenario; see the hand-off checklist.

## Run in Windows / IntelliJ

1. Open `pom.xml` as a Maven project. Set the project JDK to 17 or newer.
2. Build using the Maven `verify` action (or `mvn verify` in a configured terminal).
3. Run `com.convergence.server.GameServer`; expect `Server listening on port 5000`.
4. Run `com.convergence.client.ClientMain` twice, enabling **Allow multiple instances**.
   Use program arguments `127.0.0.1 PlayerA` and `127.0.0.1 PlayerB`.
5. Window titles identify the allocated route. Click the maze and use arrows/WASD;
   type a chat message and press Enter or Send. Read hints/game notices in Notifications.
   Stand on a red trap to exercise checkpoint return.
6. On a second laptop, replace `127.0.0.1` with the server laptop's LAN IP and allow
   inbound TCP 5000 on the server as needed. Keep a two-window local demo as fallback.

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
- Each route's keys 1–3, 4–6 and 7–9 unlock gates 1, 2 and 3 respectively.
- Implemented: **A's Clue n helps B's Choice n; B's Clue n helps A's Choice n.** Submit once per
  clue per round, then disable it. Correct answer sends a correct direction to the other
  player; wrong answer sends a wrong direction. Both outcomes show the answering player:
  "Clue submitted. A direction has been sent to your partner."
  The partner sees only the numbered direction. Only stepping on a trap costs a minute.
- Clues and choices share matching route/number identities at A (4,3), (16,9), (26,3)
  and B (4,43), (16,37), (26,43), using zero-based row/column coordinates. Former clue
  tiles are floor; all other geometry is preserved. No lives or rescue systems.
- Implemented: countdown and basic timeout loss. Not implemented: Ready/lobby integration;
  the current countdown starts on two JOINs rather than the agreed two Ready states.
- Implemented: shared-centre visibility remains limited to the 5 x 5 view. Both connected
  players must finish all route gates and currently be in the centre to open or answer
  the three-question finale. Either can answer; correct answers atomically fill one third
  of the shared jar. Stale/duplicate answers cannot skip questions. At 3/3 both win.
- Basic shared timeout loss is implemented. Result navigation, restart agreement,
  post-victory lobby/full reset and detailed animations remain unfinished.
- Networking milestone, not implemented: after either disconnect is detected, pause
  gameplay and the shared timer for both players, blocking movement and answers while
  preserving progression, consumed clues, hints and pending questions. Allow 30 seconds
  from detection for server-issued-token reconnection. Resume only after both clients
  are connected and synchronised; otherwise end the round and return to the lobby.
  A new round requires both connected and Ready. Current presence tracking only supports
  the interim clue policy; it does not implement this pause/recovery lifecycle.
- Not implemented: a new round using the same map with reset progress and new questions.
  The current restart helper resets positions and ordinary pending interactions only;
  keys, gates, consumed clues, incoming hints, checkpoint releases, final assignments,
  session, jar progress and victory remain intact. Full reset must clear progression;
  recovery must restore it and resend private checkpoint status and numbered hints.

## Next visual milestones (not implemented)

- Four screens: Main Menu, Connection/Ready Lobby, Game and Result. Ready, restart
  agreement, full reset and recovery must use authoritative server coordination;
  there are no placeholder navigation buttons in this cosmetic pass.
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
The dark-gold girl has matching directional/walk assets ready; avatar selection and
network avatar identity are still pending. Normal play retains blue/crimson routes.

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
  banks. Horizontal passages use a 75-degree plan angle. Unlocked gate views become
  floor. The final gate is gold, with a static open pose at progress 3/3.
- Traps use a recessed stone spike pit over path ground instead of red/T placeholders.
  The existing server checkpoint return and shared 60-second deduction are unchanged.
- The existing progress jar stays near F. The reddish-purple elixir redesign,
  filling animation and gate-opening animation remain planned.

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
