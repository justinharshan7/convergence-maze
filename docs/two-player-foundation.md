# Two-player foundation hand-off

## First dungeon UI-polish milestone

Baseline: clean feature/harshan-ui-visuals at baf085c, including teammate timer/chat/question
integration and the published progression/sidebar milestone 5cce466. Harshan owns this
client-only pass. Server rules, Protocol, GameConfig, question content, JOIN/Ready timing,
chat validation and WIN/LOSE routing are unchanged by the theme work.

GameTheme owns dark surfaces, warm text, restrained gold edges and focus outlines.
DungeonButtonUI supplies normal/hover/pressed/disabled painting while retaining Swing
actions and keyboard bindings. QuestionPanel owns the existing question control layout;
GameWindow still owns message handling and action callbacks. NotificationPanel, ChatPanel,
MessageHistory and CheckpointPanel reuse the palette without changing their behaviour.
Control insets, font sizes, compact header and sidebar dimensions remain intact.

MasonryBackgroundPainter originally painted procedural brick/stone and now uses a separate
brown-brick PNG in the unused area outside the exact largest-fit centred square. It never
reads the map, changes collision, covers map tiles or reduces the square to make decoration
visible. With a square available area there is no exposed decoration. MazePanel retains
the same scale/translation, 5 x 5 data, markers, labels and jar placement beside visible F.

```mermaid
flowchart TD
    A[Inspect integrated baseline and ownership] --> B[Shared theme and reusable controls]
    B --> C[Paint masonry only outside existing square]
    C --> D[Apply theme without changing actions or protocol]
    D --> E[Offscreen rendering and Maven verification]
    E --> F{Checks pass?}
    F -->|No| G[Fix theme or rendering]
    G --> E
    F -->|Yes| H[Manual IntelliJ checks still required]
    F -->|Yes| I[Review staged changes; commit and normal feature push]
```

Implementation:

- [x] Preserve the clean integrated baseline and ownership boundaries.
- [x] Add reusable theme, button state painting and a separate question component.
- [x] Add masonry margins without changing the maze square or server visibility.
- [x] Theme notifications, chat, questions, compact timer and checkpoint feedback.
- [x] Correct integrated timer, chat, category and multiword-answer descriptions.

Automated verification:

- [x] Pre-polish integrated Maven baseline: 72 tests passed.
- [x] Final themed Maven verify: 77 tests passed; no failures, errors or skips.
- [x] git diff --check passed.
- [x] Five new offscreen tests cover clipping, centred bounds, button states, focus painting,
      preserved control dimensions, multiword input/actions and compact neutral checkpoint text.
- [x] Generated and inspected target/ui-theme-preview.png using a temporary headless harness.

The first render-test run expected route A's colour before setting a team; its setup was
corrected before the passing run. The preview is an offscreen sample, not a live client
or gameplay session. No live Swing, mouse-hover or keyboard-focus check is claimed.

Manual verification of this new appearance (not covered by earlier user confirmations):

- [ ] Hover, press, disable and keyboard-focus Answer, Cancel and Send; check readability.
- [ ] Type multiword answers and chat, use Enter/Send/Cancel, then click the maze for movement.
- [ ] Resize wide/tall/square with question controls shown/hidden; confirm largest centred
      maze, proportional markers, decorative margins and unchanged 5 x 5 visibility.
- [ ] Drag the sidebar divider; check wrapping, independent scrolling and older-entry reading.
- [ ] Check compact timer/checkpoint text, neutral clue feedback, jar, WIN and LOSE displays.

Publication (authorised by the current milestone-save request):

- Publish only the reviewed UI, assets, tests and documentation on feature/harshan-ui-visuals.
- Run full Maven verify and both working/staged whitespace checks before committing.
- Exclude rejected animation trials, target output, local IDE settings and private files.
- Report the actual commit/push results separately; manual visual checks remain unchecked.
- Do not merge or push main. The user will review the pull request separately.

## Static environment texture follow-up

Both user-approved concept boards remain references, not runtime assets or sprite sheets.
The palette/material board guides this environment pass; the blue Player A/crimson Player B
board guides the subsequent static sprites described below. No board is loaded, and no labels
or framed swatches were cropped into assets. Built-in image_gen produced four original square
full-surface PNGs;
they follow the painted palette/material direction, not a pixel-exact board reproduction.
The exact prompts and generation mode are in
`src/main/resources/textures/environment/generation-prompts.json`.

| Standalone resource in that directory | Current rendering use |
|---|---|
| grass.png | Full coverage of every existing blocked WALL cell, including privacy-mask walls |
| sand-path.png | Existing PATH and A/B start cells, including server-confirmed floor views |
| side-bricks.png | Warm brown staggered masonry with dark mortar, clipped outside the maze square |
| maze-wall.png | Retained unused stone asset; no longer used for active wall rendering |
| charcoal-stone.png | Decorative edging stones on known grass-to-sand boundaries |

There is no grass protocol type: existing impassable WALL cells now look entirely grassy.
This replaces the earlier stone faces and narrow grass fringes without changing collisions.
EnvironmentTileRenderer uses only the received 5 x 5 view and the player's supplied
coordinates. It never loads Maze or map resources. EnvironmentTextures loads/caches each
image once; fixed world anchors make samples stable across repaints and camera movement.
Margin brick sampling has a fixed panel anchor. No per-paint randomness or animation is used.
Resource replacement belongs in this directory, material mapping in the tile renderer,
and clipping in MasonryBackgroundPainter. Existing keys/gates/clues/traps/F and their
readable labels retain their current colour placeholders. Jar rendering is unchanged;
static player sprites now replace the former circles as described below.

GrassPathEdgeRenderer adds depth in a separate pass after base tiles and before the jar
and player markers. Only sand-rendered PATH/A/B cells receive the effect; coloured object
placeholders remain untouched. Known grass walls above/left cast stronger down/right
shadows, matching upper-left lighting. Charcoal-black shadows default to 32% peak opacity,
fading smoothly over 5% of a tile from the irregular fringe edge. This keeps the darkest
contact visible instead of hiding it underneath grass. The fringe still occupies roughly
2-5%; the path centre remains clear. SHADOW_RGB, SHADOW_OPACITY, SHADOW_WIDTH_RATIO and
directional LIGHTING factors are grouped in GrassPathEdgeRenderer for easy adjustment.

Each pixel takes the strongest shadow/grass coverage rather than adding overlapping
edge contributions, preventing doubled dark patches at corners. Known diagonal corners
are softened only when both adjoining cells are visible sand. Grass-to-grass joins receive
no edge pass. Unknown cells beyond the server view are never assumed: new effects may
appear when a later VIEW reveals a neighbour, but already-known edge samples use fixed
world-coordinate noise and texture anchors. Resizing scales the same tile-space effect.
No wall meaning, collision, object state, interface or asset is changed by this edge pass.

Implementation:

- [x] Generate and inspect four standalone text-free material assets and retain full prompts.
- [x] Reuse separate cached textures and rendering helpers, preserving the earlier theme work.
- [x] Map materials only to existing visual cells; preserve geometry, tile meanings and privacy.
- [x] Keep object artwork, checkpoint effects and elixir as later milestones; static players follow below.

Automated/offscreen verification:

- [x] Maven verify: 81 tests passed; zero failures, errors or skips.
- [x] Resource opacity/detail, identical repaints, world-cell stability after camera movement,
      full grass wall coverage/clipping, object-placeholder/label preservation and square bounds checked.
- [x] Generated and inspected target/environment-texture-preview.png offscreen.
- [x] Full-grass wall follow-up: 81 tests passed, including complete cell coverage,
      independence from neighbouring tiles, clipping and stable grass/sand camera sampling.
- [x] Generated and inspected target/grass-wall-preview.png offscreen; no live Swing check.
- [x] Grass/path depth follow-up: Maven verify passed 87 tests with no failures/errors/skips.
- [x] Six edge-rendering checks cover no seams/unknown neighbours, sand-only coverage,
      directional lighting, undoubled corners, proportional fringe and camera/repaint stability.
- [x] Generated and inspected target/grass-path-depth-preview.png offscreen; no live Swing check.
- [x] Charcoal refinement: focused Maven verify passed 20 rendering/UI tests, including
      seven edge tests covering visible opacity, smooth proportional fade and corner blending.
      Full gameplay/socket tests were not rerun for this visual-only refinement.
- [x] Final git diff --check passed.

Manual verification (not performed):

- [ ] Inspect seams/repetition and material scale while walking and resizing on both routes.
- [ ] Confirm sandy paths versus impassable grass walls remain obvious, including masked cells.
- [ ] Check readable object labels, current player markers and the jar beside F.
- [ ] Walk and resize around straight edges and corners; check subtle down/right shadows,
      irregular grass overlap, clear path centres and no doubled dark corner patches.
- [ ] Check view-perimeter edges appear only as neighbouring cells become visible, with
      stable samples for known edges and no seams between adjacent grass cells.
- [ ] Recheck sidebar proportions, history scrolling, chat/answer focus and WIN/LOSE displays.

Assets still needed for subsequent steps: transparent directional character frames for
blue A and crimson B; individual golden keys; steel route-gate states and a gold final gate;
checkpoint edge overlays; reddish-purple elixir/fill frames. Do not crop these from the
reference boards or replace the whole concept board with a tile. Gate/collection effects
must follow authoritative events; checkpoint colour must never disclose clue correctness.

## Frame, seam and static-player follow-up

ViewportFrameShadow is a screen effect, not a map object. It derives exposed edges solely
from the actual brick margins around the computed square. A charcoal gradient fades inward
over 4.5% of a tile at at most 10% opacity; frame corners use maximum coverage. Its low
strength avoids excessive stacking with grass/path contact shadows. No margin means no
frame shadow. No tile dividers or extra padding are introduced. It paints before labels,
the jar and players, preserving their readability.

The grass edge pass previously scaled individual tile overlays separately. It now joins
them in one premultiplied-alpha viewport image, explicitly clearing fully transparent
RGB values, then scales once. This removes tile-filter clamping seams and hidden-green
bleed while retaining the same irregular fringe, lighting and known-neighbour policy.
The fractional-scale test exercises joins at 139.5%; it is not a live screenshot comparison.

Static sprites are separate original transparent PNGs in `sprites/players/`:
player-a-blue.png (blue hood/navy tunic/gold clasp) and player-b-crimson.png
(crimson cape/burgundy tunic/hair tuft/silver clasp). Built-in image_gen used the approved
designs as references, not a sprite sheet. Exact prompts are stored beside the assets in
generation-prompts.json. The source PNGs are not rewritten. PlayerAssets measures visible
bounds once and prefilters into a premultiplied cached image for clean small-scale drawing.
PlayerSpriteRenderer keeps a shared foot baseline and proportional size, with a soft
ground shadow. If both occupy one tile, blue A is left and crimson B right.

MazePanel draws the local player only after an authoritative VIEW and draws partners only
from received POS entries inside the visible non-wall cells; HIDE_PLAYERS still clears them.
With exactly two routes, the partner's team is 1 minus the viewer's WELCOME team. No ID
parity, hidden position, whole-map loading or protocol extension is used. Occupied key/clue/F
labels move to a small top badge, while ordinary labels stay centred. This is only static
front-facing idle artwork; no walking frames, animation or gameplay state is added.

### Decorative stone edging and player contact shadows

StoneEdgingRenderer is a separate cosmetic helper called after GrassPathEdgeRenderer and
before the frame shadow, labels, jar and sprites. It reads only the supplied visible tiles.
Small chipped stone shapes are placed on the sand side of known cardinal grass boundaries;
diagonal rounding requires both neighbouring sand cells to be visible. Shapes merge at corners,
stay in a narrow edge strip and leave passage centres open. Object placeholders and broad
grass remain unchanged. Six stones per edge use deterministic world-coordinate variation,
with occasional grass-textured moss. One joined premultiplied overlay avoids scaling seams.

The helper reuses the existing grass contact-shadow band beneath the edging, without adding
another ground-shadow layer. EnvironmentTextures caches the new charcoal-stone.png material;
the original built-in image_gen output was copied into resources and its exact prompt appended
to textures/environment/generation-prompts.json. This is a standalone stone surface clipped
into decorative shapes, not a concept-board crop or a change to authoritative wall tiles.

PlayerSpriteRenderer.paintGroundShadow replaces its previous oval with one flattened charcoal
gradient, darkest near foot contact and fading outward. Position comes from the sprite bounds'
foot baseline, with a small lower-right lighting offset. Width follows character size, including
shared-centre slots. It does not alter the PNGs, feet anchors, movement or labels.

- [x] Implement separate visible-edge stones and cached material; preserve the existing shadows.
- [x] Refine the single player ground shadow without adding animation or movement logic.
- [x] Run 25 focused rendering tests, all passing with no failures/errors/skips.
- [x] Run full Maven verify: 102 tests, zero failures/errors/skips; git diff --check passes.
- [x] Inspect target/stone-edging-shadow-preview.png offscreen, including shared K1 and visible F/jar.
- [ ] Live-check both routes, corner joins, narrow passages and camera movement.
- [ ] Check shadow contact for both characters, same-tile separation and object labels while resizing.
- [ ] Recheck live keyboard/chat/question focus and sidebar behaviour.
- Publication was not authorised during this follow-up; the current save request authorises
  reviewed feature-branch publication as described above.

Focused checks cover known/unknown neighbours, unchanged grass/object tiles and path centres,
diagonal privacy, deterministic repaint/camera placement, varied texture/moss, joined fractional
scaling, shadow opacity/falloff, feet contact and proportional shared-slot footprints. Existing
grass edge, sprite, frame and material checks also pass. This is an offscreen preview, not a
live Swing or two-client gameplay check. No server, map, networking or protocol files changed.

The first full verify attempt stopped before tests because a generated GameThemeTest$FocusButton
class had an invalid zero magic value. Generated classes/test-classes were preserved under
target/classes-before-stone-verify and target/test-classes-before-stone-verify; Maven rebuilt
them from source and the full retry passed. No source workaround or deleted work was needed.
Existing compiler warnings about source/target 17 versus --release remain unchanged.

Commands used IntelliJ-bundled Maven with the same offline repository argument documented below:

```text
-o -Dtest=StoneEdgingRendererTest,PlayerGroundShadowTest,GrassPathEdgeRendererTest,PlayerSpriteRendererTest,EnvironmentTextureTest,ViewportFrameShadowTest test
-o verify
git diff --check
```

### Directional-animation inspection: blocked on assets

The animation follow-up inspected the existing renderer and authoritative position messages.
No animation, timer, gameplay or protocol implementation was added. Approved static PNGs
remain untouched, and no experimental atlas is referenced by application code.

PlayerAssets currently caches a single image per team; PlayerSpriteRenderer draws its static
pose and ground shadow. MazePanel.setView updates the camera/local position immediately;
setTeammate stores only currently permitted POS entries, and clearPlayers handles HIDE_PLAYERS.
GameWindow dispatches those updates on the Swing event thread. ClientHandler sends VIEW after
JOIN, successful movement, trap return and progression changes; refreshVisiblePlayers sends
HIDE_PLAYERS followed by permitted POS messages. GameState.move, sendPlayerBackToChoice and
restart control ordinary steps, trap relocation and position-only restart respectively.

Current VIEW/POS have coordinates but no movement cause. TRAP identifies the affected player
only for that route, so coordinate distance alone cannot safely distinguish an adjacent
teleport from a normal step. The smallest proposed shared-interface change is:

```text
VIEW <myRow> <myCol> <fiveRows> <STEP|SNAP|HOLD>
POS <playerId> <row> <col> <STEP|SNAP|HOLD>
```

STEP means a server-accepted cardinal step; SNAP means initial placement, trap return,
restart or another relocation; HOLD means a refresh without movement. First appearance must
always snap. Metadata authorises no movement and exposes no extra map data. Protocol,
ClientHandler/GameServer, client parsing and socket tests must change together, coordinated
with the networking owner. No proposed fields have been added to the live protocol.

Two built-in image_gen trials produced blue-character 4-by-4 sheets, but visual review found
repeated stride silhouettes rather than reliable opposing-leg cycles. Both canvases were
1254 by 1254 pixels, not exactly divisible into four equal cells. An alpha-bounds audit using
313-pixel cells measured foot-baseline spreads of 19 pixels and 16 pixels respectively
(6.1% and 5.1% of a cell). They are rejected samples, not usable animation assets.
Ignored target/directional-player-a-probe.png and directional-player-a-correction.png retain
the samples; target/directional-player-probe-prompts.json retains the exact prompts. Generated
originals also remain in the generator's output directory. Target files are disposable.

Required replacement assets: one transparent atlas per approved blue/crimson character,
with an exact equal-cell grid and manifest defining frame size, direction order and one
shared foot anchor. Each direction needs an idle pose plus at least three genuine walking
poses with complementary leg/arm motion, consistent elevated game perspective and proportions.
Do not compensate for bad frames by stretching, rotating or bouncing static artwork.

Once valid assets exist, separate cached atlas loading, elapsed-time animation state and
drawing. Interpolate only explicitly confirmed ordinary steps, retain idle facing, snap
relocations, clip to the current authorised view, and stop repaint timers when removed/closed.
HIDE_PLAYERS must remove visibility immediately without unnecessarily restarting an animation
when a fresh permitted POS in the same update still describes the same visible partner.

- [x] Inspect current static renderer, position updates and networking coordination need.
- [x] Generate and reject two atlas trials after visual/alpha-bounds review.
- [x] Run IntelliJ-bundled Maven offline verify: 95 tests, zero failures/errors/skips.
- [x] Run git diff --check successfully; existing pending application work is preserved.
- [ ] Obtain consistent walking/idle atlases for both approved character designs.
- [ ] Coordinate and test explicit movement-cause metadata before animation integration.
- [ ] Implement and test animation, interpolation, snapping and timer lifecycle.
- [ ] Live-check four directions, stopping, blocked moves, traps, resizing and focus.
- Publication was not authorised during this inspection; the current save request authorises
  the completed static UI milestone, without implementing or publishing animation trials.

Verification command (PowerShell):

```powershell
& 'C:/Program Files/JetBrains/IntelliJ IDEA 2026.2.2/plugins/maven-plugin/lib/maven3/bin/mvn.cmd' `
    "-Dmaven.repo.local=$env:USERPROFILE\.m2\repository" -o verify
git diff --check
```

These passing regressions exercise the current static renderer and gameplay; they do not
verify unimplemented animation. No live Swing checks were performed for this inspection.

Verification and remaining manual work:

- [x] Generate and inspect both separate transparent character assets; retain original files/prompts.
- [x] Add cached loading, foot alignment, ground shadows and shared-tile separation.
- [x] Add margin-only frame fading and a joined seam-safe grass edge pass.
- [x] Final Maven verify after sprite prefiltering: 95 tests passed; no failures/errors/skips.
- [x] git diff --check passed; no server, map or protocol changes in this follow-up.
- [x] Inspect target/static-player-frame-final-preview.png offscreen, including shared F occupancy.

The initial sprite test's red-colour predicate also counted skin and boots; it was narrowed
to crimson before the passing runs. Tests cover asset transparency/cache, matching foot
baselines, visibility/clearing, shared-tile separation, occupied labels, margin-only frame
fading and fractional-scale seams. No live Swing or two-client check is claimed.

Manual verification (still required):

- [ ] Live-check both clients on private routes and in the centre, including the same F tile.
- [ ] Check feet/scale, occupied key/clue badges, shadow subtlety, jar and identities while resizing.
- [ ] Inspect former green lines at fractional window sizes and all frame orientations.
- [ ] Recheck focus, chat/answer controls, scrolling and WIN/LOSE behaviour.

Next visual milestones (deferred unless explicitly marked complete):

- [ ] Main Menu, Connection/Ready Lobby, Game and Result screens. Navigation, Ready,
      restart agreement, full reset and recovery require server coordination; no dummy buttons.
- [ ] Golden keys with collection animation triggered by authoritative KEY_FOUND.
- [ ] Route gates black-to-silver steel; final gate gold with opening animation.
- [ ] Combined H/clue checkpoint glowing edges: suggested waiting gold and brief release
      green, based only on checkpoint release, never answer correctness.
- [ ] Reddish-purple elixir vessel with animated 0/3-3/3 filling.
- [x] Static front-facing human sprites; keep game rules separate from renderers.
- [ ] Directional/walking sprite animation and object artwork.

## Key, gate and clue integration contract

The current integration supports keys 1-9 and clues 1-3 on both routes with 24 distinct
assignments: 18 KEY and six CLUE prompts from their separate categories in QuestionBank.
The resource has 50 KEY, 20 CLUE and 10 FINAL prompts. Answers remain
server-side. GameState owns pending interactions, answer eligibility, collection and
gate checks; ClientHandler only dispatches and routes results. GameConfig is unchanged;
NetworkClient's compatible disconnect callback is documented in the sidebar section.
Networking/features owners should retain these interfaces
when adding later milestones; their individual teammate assignments remain undecided.

- Existing: `QUESTION <id> <KEY|CLUE> <prompt>`, `ANSWER <id> <text>`,
  `KEY_FOUND <route> <number>`, `GATE_OPEN <route> <gateNumber 1-3>`.
- Retained from Gate 1: `CANCEL <id>` and requester-only
  `INTERACTION <id-or-> <status> <message>`.
- Statuses: RETRY (same active ID and prompt, unlimited, no time penalty), CANCELLED,
  STALE, EMPTY and COLLECTED. Clues add CLUE_SUBMITTED, CONSUMED,
  UNAVAILABLE and INVALID. Successful movement emits CANCELLED with
  `-` and invalidates any pending interaction. Blocked movement does not cancel.
- IDs are interaction tokens, distinct from stable key/question assignments. A stale
  answer or cancellation cannot affect a newer interaction. Reward events go only
  to the route; refreshed VIEW renders collected keys and consumed clues as floor; open gates use j-l.
- `GameState.interact/answer/cancel` return typed `Interaction` results. Answer text
  is checked using QuestionBank.check; handlers and UI contain no reward rules.
- No wire fields, Protocol constants, GameConfig values or UI changes are needed for
  gates 2-3. The game-owned `Interaction.openedGate()` accessor returns the gate
  opened by a reward, or zero. ClientHandler forwards it without calculating key groups.
  Networking/features owners should keep this contract when extending interactions.

Gate 1 requires this route's explicit keys {1,2,3}; Gate 2 requires {4,5,6};
Gate 3 requires {7,8,9}. A total count or the other route's keys cannot unlock a gate. Keys must be offered nearby with E and Place Keys.
Key/gate coordinates and tile rendering are unchanged; clue relocation is below.
MazePanel additionally paints the static jar beside visible F as described later.

## One-shot clue contract and direction mapping

Stand on your own combined clue/choice tile and press E.
A-Clue-n guides B-Choice-n, and the reverse.
Each valid nonblank submitted answer consumes that clue, regardless of correctness.
Cancellation, movement away, blank answers and rejected/stale submissions do not consume it.
Keys retain unlimited free wrong-answer retries. Neither clue outcome changes time.

## Cooperative checkpoint contract

All six clues now occupy their matching choices. Coordinates are zero-based row/column:

| Number | Route A | Route B | Former clue tiles, now floor |
|---|---|---|---|
| 1 | (4,3) | (4,43) | (2,2), (2,44) |
| 2 | (16,9) | (16,37) | (17,9), (17,37) |
| 3 | (26,3) | (26,43) | (25,3), (25,43) |

No other geometry changes. Each checkpoint cuts access to its branch key and trap;
both routes can reach successive clues after the previous stage without deadlock.
The existing correct/wrong first-step directions below remain valid.

Maze retains both logical CLUE and CHOICE identities, with CLUE as the physical `?`
and primary interaction/view object. Only the same route/number CLUE-CHOICE pair may
overlap, in either metadata loading order. Unrelated overlaps, duplicates and unmatched
aliases are rejected. `Maze.choiceAt()` finds the logical checkpoint; numbered CHOICE
lookup remains available for trap return. Consumed clues display as floor without losing
their checkpoint identity.

GameState allows entry but blocks departure until the player's own clue is consumed
AND the matching incoming hint exists in accepted server state. These facts are monotonic
for the GameState: either valid answer counts, early hints count, and trap returns cannot
relock a released checkpoint. No co-location, partner presence or delivery acknowledgement
is required for release. Existing unavailable-recipient submission rejection still applies.
Blocked movement does not cancel a pending question. E, answers and chat remain available;
cancellation, blanks, stale/forged or rejected submissions do not release the checkpoint.

Shared protocol addition, requiring coordinated client/server rebuild:

```text
CHECKPOINT <number-or-0> <submitted 0|1> <hintReady 0|1> <released 0|1>
```

The status describes only the recipient's current checkpoint. Number 0 clears the label;
it uses `0 0 0 1` and does not represent a round reset. ClientHandler compares immutable
GameState.Checkpoint snapshots after joins, movement and accepted clues, sending only
changed status to the relevant player. Held movement keys produce no repeated feedback,
chat, cancellation or view messages. HINT remains numbered and contains no correctness.
The separate CheckpointPanel shows whether to answer, wait for the matching hint, or leave;
it does not calculate release rules. Network I/O stays outside the game-state lock.

Position-only restart preserves checkpoint progress through consumed clues and accepted
hints, alongside existing finale progress. Full round reset must clear both retained facts,
pending interactions and final assignments/progress, and reset publication/status caches.
Recovery must restore those facts, positions and pending questions, then synchronise private
CHECKPOINT status, numbered retained HINTs and the final snapshot. No separate mutable
checkpoint release flag or acknowledgement is needed. Global pause, token recovery and
automatic replay remain unfinished networking work.

## Clue feedback and directions

- Answering socket: `INTERACTION <id> CLUE_SUBMITTED Clue submitted. A direction has been sent to your partner.`
  Both outcomes use this same neutral status/message and close the nonmodal panel.
  This replaces the former correctness-revealing statuses; neither player is told correctness.
- Other route only: `HINT At Choice <n>, go <direction>.` It contains no correctness
  flag, answer, opposing position or hidden map data. GameWindow displays it in Notifications.
- Repeated E on a consumed clue: `INTERACTION - CONSUMED <message>`.
- A blank clue answer returns `INVALID`; an unavailable sender/recipient returns
  `UNAVAILABLE`. Both preserve the pending question and clue for a later submission.
- `GameState.Interaction` now carries question kind and an optional immutable Hint.
  `ClientHandler` routes the typed result; gameplay rules stay in GameState/Clue.
  These semantics are documented in shared Protocol; rebuild client/server together.

Directions mean the first step from the recipient's numbered choice in absolute screen
coordinates. Clue.directionFor is keyed by recipient route, not the clue owner's route.
Map tests follow each branch with the original junction blocked, proving the correct
branch reaches the next key and the wrong branch reaches the linked trap.

| Recipient route | Choice | Correct | Wrong |
|---|---|---|---|
| A | 1 | DOWN | RIGHT |
| B | 1 | DOWN | LEFT |
| A | 2 | DOWN | LEFT |
| B | 2 | DOWN | RIGHT |
| A | 3 | RIGHT | DOWN |
| B | 3 | LEFT | DOWN |

Interim disconnect handling is deliberately limited. GameState tracks detected presence;
ClientHandler marks its player unavailable on EOF/error. Submission checks presence and
atomically stores the accepted hint before routing, so a later disconnect cannot erase it.
No network I/O runs under the game-state lock. `hintsForRoute()` returns retained immutable
hint state for future recovery integration. There is no acknowledgement, automatic replay,
token reconnection or delivery guarantee. Undetected disconnects may still race with acceptance.

Confirmed networking milestone (not implemented): after either disconnect is detected,
pause gameplay/timer for BOTH players, reject movement and answer submissions during
the pause, and preserve keys, gates, consumed clues, hints and pending questions.
Allow 30 seconds from detection for server-issued-token reconnection. Resume only after
both clients are connected and synchronised; otherwise end the round and return to the
lobby. Presence updates here do not implement that pause or reset pending questions.

## Shared three-question finale and jar

This replaces the proposed single-riddle finale. Both connected players must have all
three of their own gates open and currently be in the shared centre. Either presses E
on F to open the same session for both. F remains owned by SHARED (-1); GameState
handles it before private-route checks. Final eligibility adds no separate clue-count
check and does not require both players on F; normal traversal requires the checkpoints.
Ordinary 5 x 5 masking and centre-only player visibility remain unchanged.

The existing QuestionBank loads ten `FINAL|prompt|answer` entries from questions.txt.
They form a dedicated pool, separate from the KEY and CLUE pools and their 24 assignments.
GameState selects three distinct prompts once; FinalPuzzle stores them and owns shared progress.
Final answers accept one or more ASCII alphabetic words with single internal spaces,
trimmed and case-insensitive comparison. Internal spaces remain significant.
Only prompts and answer letter counts are sent; stored answers remain server-side.
Letter counts exclude spaces. The current client displays a flat sequence of blanks;
it cannot infer word boundaries such as 4/2/5 for "deck of cards" from a total of 11.
Accurate grouped blanks require a separately coordinated mask or word-length protocol
extension; this cosmetic pass does not change the shared message format.

Exact line protocol (client and server must be rebuilt together):

```text
FINAL_PROGRESS <sessionId> <completed> <total>
FINAL_PUZZLE <sessionId> <questionId> <completed> <total> <letters> <prompt>
ANSWER <sessionId>:<questionId> <text>
CANCEL <sessionId>:<questionId>
INTERACTION <sessionId>:<questionId> <status> <message>
WIN <sessionId> Congratulations! The gate to a world of wonders is open. Your adventure begins!
```

- Total is 3. Session IDs are server-generated UUID-based tokens; question IDs are
  q1, q2 and q3. The combined answer token binds both identities. A new token is required
  after every correct answer; stale simultaneous submissions cannot advance the next question.
- FINAL_PROGRESS and FINAL_PUZZLE are broadcast together on opening/reopening and each
  correct nonterminal answer. The terminal update is FINAL_PROGRESS at 3/3 followed by
  one WIN per client. No fourth question is sent.
- Feedback goes to the submitter: FINAL_OPEN, FINAL_ADVANCED, FINAL_WON, RETRY,
  INVALID, STALE, NOT_READY or FINISHED. RETRY keeps the same question without delay
  or a time penalty. INVALID rejects nonalphabetic input or malformed spacing without advancement.
- Eligibility is rechecked on submissions. A disconnected or out-of-centre player makes
  submissions NOT_READY, retaining assignments/progress. This is not global disconnect pause.
- CANCEL closes only the local panel and preserves progress. Either player can reopen
  the current shared question through E on F when eligible.
- At 3/3, GameState blocks movement and further answers; chat remains available. Both
  panels show the exact WIN message above. No post-victory lobby/reset is implemented.

Only allocated player connections receive final frames; unjoined sockets receive none.
GameState serialises question validation and progress mutations. FinalPuzzle.Snapshot
is immutable and contains no answer. GameServer.publishFinal serialises final frames,
suppresses delayed snapshots with lower progress and emits victory only once. Network
I/O occurs after the game-state lock is released. GameWindow also rejects regressing
progress and preserves typed text when the same question is reopened remotely.

Narrow integration hooks: GameState.finalEligible(), finalSnapshot(), isWon() and
outcome() (ACTIVE/WON). This outcome is deliberately not a replacement for lobby/round
phases. The integrated timer counts down during final questions and stops on shared
victory. At zero, LOSE is broadcast, ClientHandler blocks movement/interactions/answers,
and GameWindow closes the question panel and posts a notification; chat remains usable.
Full loss/lobby/reset state is not implemented. Future recovery must restore the session,
current question and jar progress alongside keys, gates, clues, hints and pending state.
GameServer currently starts the timer after two completed JOINs. The confirmed target
is two Ready players, requiring networking/features coordination. This theme does not
change that known integration gap. Lobby/Ready, restart agreement, coordinated disconnect
pause, token recovery and full reset remain server-owned integration work.

Position-only restart retains final assignments/progress and victory. A future full
round reset must recreate final assignments/session, clear progress/outcome and reset
GameServer's final-publication tracking, along with ordinary progression and questions.

JarIndicator is a separate static renderer for empty, one-third, two-thirds and full,
with numeric 0/3-3/3 progress. MazePanel paints it on an unoccupied visible floor beside
F, only while F is present in the server-provided view. It never consults the whole map,
occupies hidden tiles or replaces a player marker. If no suitable visible floor is
available, the decoration is omitted; the question panel still shows numeric progress.
The timer and checkpoint feedback share one compact header row, with no jar reservation.
Question controls sit below the maze beside chat. MazePanel scales and centres the largest
square in the remaining width/height; markers, labels and jar scale together. Blank side
backgrounds now receive brown-brick imagery; existing floors and walls receive separate static
environment textures. Objects remain placeholders; static character sprites replace player circles.
Detailed jar-fill and shared final-gate animations are deferred
to the visuals milestone. No other world or new map is built.

## Notifications and Team Chat sidebar

GameWindow keeps the existing 220-pixel sidebar width and available height. A vertical
JSplitPane places Notifications above Team Chat, initially about one-third/two-thirds,
with an adjustable divider and 80/120-pixel section minimums. The frame minimum height
reserves those minima and the compact header. No maze/header space is added for notices;
the responsive centred square, question controls, checkpoint label and in-view jar remain.

NotificationPanel contains gameplay/connection history. ChatPanel retains player chat,
with Enter and Send sharing one submission action below its history. MessageHistory
shares wrapping/scroll behaviour without sharing documents or scroll positions. Appends
follow the bottom only when the reader was there and has not moved before the deferred
scroll; reading older entries does not get interrupted. Histories last for the window's
lifetime and are not capped or persisted to disk.

GameWindow routes by protocol type, never by displayed words:

| Destination | Existing message types |
|---|---|
| Notifications | HINT, KEY_FOUND, GATE_OPEN, TRAP, INTERACTION, WIN, WELCOME, FULL |
| Team Chat | CHAT only, retaining the server's player-name/text formatting |
| Existing controls | VIEW/POS/HIDE_PLAYERS, TIME, QUESTION, CHECKPOINT, FINAL_PROGRESS/FINAL_PUZZLE |

Existing movement-generated CANCELLED feedback remains suppressed to avoid flooding.
Each history entry is appended once to its destination; there is no local chat echo.
The integrated ChatRelay rejects unjoined/blank messages, sanitises line breaks and caps
message text at 200 Unicode code points without splitting surrogate pairs. It keeps
authoritative sender identity and broadcasts to both players including the sender.
The current input has no counter; the server truncates overlong text silently.
Interaction feedback still updates the question controls where appropriate. Numbered
hints remain in notification history, and neutral clue feedback is unchanged.

Client-only networking coordination: NetworkClient.connect gains an optional Runnable
onDisconnect callback, called once on detected EOF/error. Its previous overload remains
compatible. GameWindow posts that callback on the Swing event thread into Notifications,
and reports initial connection failure there. This adds no protocol command or gameplay
state and does not implement heartbeat detection, pause, token recovery or reconnection.
The networking owner should preserve the callback when integrating recovery. Live
disconnect/focus/routing checks remain manual; automated component checks are not GUI tests.

## Development-only answer shortcuts

ServerOptions parses the optional numeric port and explicit `--dev-shortcuts` flag,
in either order. Default is OFF, including GameServer's no-argument/port constructors
and QuestionBank's no-argument constructor. Unknown, duplicate and invalid options fail.
The flag is not in shared GameConfig, the wire protocol or a client setting.
GameServer injects a configured QuestionBank and prints a startup TEST MODE warning.

Only when enabled, QuestionBank.check accepts exactly `qqq` after trimming; uppercase,
extra letters and extra words do not trigger it. Normal answer comparison remains intact.
GameState still validates the player, route, tile, pending ID, availability and unconsumed
state before checking an ordinary answer. Final answers still require the current session
and question, both connected players in the centre and every route gate. Successful
answers use the same reward/hint/final advancement code; concurrent or stale submissions
cannot duplicate rewards or skip a final question. No answers or shortcut controls go
to clients. A shortcut clue produces the correct direction but only neutral feedback.

IntelliJ steps (available now):

1. Open Run > Edit Configurations. Create/keep a normal Application named `Server - Normal`,
   main class `com.convergence.server.GameServer`, module classpath for this Maven project,
   working directory the project root, and empty Program arguments.
2. Duplicate it as `Server - TEST MODE shortcuts`; set Program arguments to `--dev-shortcuts`.
   Stop any server already using port 5000 before starting it. Confirm the TEST MODE warning.
3. Run ClientMain twice, allowing multiple instances: `127.0.0.1 PlayerA` and
   `127.0.0.1 PlayerB`. Walk the normal routes, press E and answer `qqq` at each object.
   Cooperate at checkpoints. Finish both routes, enter the centre and press E on F.
   Answer each of the three current final questions separately; no question is skipped.
4. To disable, stop the test server and both clients, then run `Server - Normal` with
   empty arguments and fresh clients. Use normal mode for full gameplay checks,
   the assessed demo and submission. Do not distribute an enabled test configuration.

## Finale preview inspection and proposal (not implemented)

ClientHandler marks disconnected players unavailable and removes only the handler.
GameState keeps their slots, progress, hints and final state; JOIN allocates new players
and has no name/token reattachment. Restarting a client therefore does not restore that
player. With two allocated slots, a replacement receives FULL. Restarting the server
clears everything. Position-only restart is not exposed as a client recovery command.

The smallest proposed preview is a separate, default-off server launch option
`--dev-finale-preview`. It is NOT accepted by the current parser and must not be used yet.
Proposed files: ServerOptions and GameServer for explicit launch/warning; a narrow
GameState.prepareFinalePreview hook for authoritative seeding; ClientHandler/GameServer
for synchronising both initial VIEW/status snapshots after the second real JOIN; this
hand-off and focused state/socket tests. Coordinate networking and game owners.

After two actual players join, the proposed hook would use existing question assignments,
interact/answer services and server-held answers to complete keys/clues for both routes,
then place A on F (6,23) and B on shared floor (6,24). No fake connection, forced gate
flag, alternate question bank or network cheat command is needed. Clues produce retained
hints and checkpoint release through ordinary rules. Final progress remains 0/3 and
unopened until E; all three final questions and eligibility checks stay interactive.

If separately authorised and implemented, beginner launch steps would be: duplicate
`Server - Normal` as `Server - TEST MODE finale preview`, set Program arguments to
`--dev-finale-preview`, stop old processes, start that server, then start both normal
clients. After the second JOIN, press E on F and answer the three questions. Restart
all three processes after client UI changes; this is a fresh scenario, not reconnection.
Its startup warning must clearly say TEST MODE. Do not create this run configuration yet.

This preview would exercise finale/UI only, skipping traversal, traps and normal clue/key
answering. It would not replace full gameplay testing, preserve a closed client's session,
or implement pause, token reconnection, lobby or full reset. The implemented `qqq` shortcut
only saves answer lookup; it does not perform this seeding or teleport players near F.

## Visibility and update-routing responsibility

Harshan owns the visibility rules and recipient requirements for gameplay updates,
alongside the map, progression and UI. The networking owner retains ownership of
GameServer, ClientHandler and NetworkClient and coordinates their routing/wiring with
Harshan. This does not move transport logic into GameState or gameplay rules into Swing.

Current routing matches the implementation:

- `GameState.viewFor()` supplies a masked 5 x 5 view for one player. JOIN, successful
  movement, trap return, key collection and clue consumption send an authoritative VIEW.
- QUESTION and INTERACTION feedback go only to the requesting socket; answers are
  checked server-side and never included in those messages.
- KEY_FOUND and GATE_OPEN go only to the collecting route. All three gate numbers
  use the same routing, and the collector receives a refreshed floor view.
- HINT goes only to the other route; both clue outcomes give the owner neutral acknowledgement.
- CHECKPOINT goes only to the affected player when their current checkpoint status changes.
- `visiblePlayersFor()` controls centre-only, in-range positions. After joins/movement,
  `refreshVisibility()` calls `refreshVisiblePlayers()`, clearing stale positions with
  HIDE_PLAYERS before sending allowed POS updates. Private routes stay hidden.
- Chat and TIME updates are global. TRAP notifications and checkpoint return affect
  the trapped player's route/player; the shared timer loses 60 seconds.

Coordinate future round/recovery updates against these recipient rules before changing
shared protocol fields. Full round/recovery routing remains unfinished.

Restart still resets positions only (and invalidates pending interactions), preserving
progress, clue consumption, accepted hints and assignments. Full reset/new assignments
remain future work; consumption lasts for the current GameState.
Rebuild server and clients together. No live Swing verification is implied by tests.

## Historical progression extension flow and verification checklist

```mermaid
flowchart TD
    A[Inspect Git, ownership and preserve local finale] --> B[Relocate clues; validate combined identities]
    B --> C[Block departure using consumed clue and retained hint]
    C --> D[Route private checkpoint changes; show persistent label]
    D --> E[Preserve keys, gates, privacy and three-question finale]
    E --> N[Neutral clue acknowledgement; explicit server-only development shortcut]
    N --> F[Run automated tests and diff check]
    F --> G{Checks pass?}
    G -->|No| H[Fix rules, content or tests]
    H --> F
    G -->|Yes| I[Manual IntelliJ checks on both routes]
    I --> J[Authorised feature commit and push; user reviews and merges separately]
```

Implementation:

- [x] Inspect feature branch at 146ca66 and ownership instructions; preserve local finale work.
- [x] Implement 24 stable assignments while retaining all key/gate groups.
- [x] Retain ownership, position checks, free retries, cancellation and replay rejection.
- [x] Keep authoritative floor views, all other geometry, rendering and UI boundaries.
- [x] Consume clues once; route neutral acknowledgement and other-player numbered hints.
- [x] Verify all six direction mappings against map branches.
- [x] Reject unavailable recipients without consumption; retain accepted hints.
- [x] Document shared semantics and future networking pause/recovery requirements.
- [x] Fix shared-F ownership handling without changing the map.
- [x] Select three distinct stable final questions from a separate category.
- [x] Revalidate eligibility and reject stale/duplicate answers before advancement.
- [x] Broadcast shared progress, blanks and one victory; keep chat available.
- [x] Keep static jar rendering separate and expose narrow future integration hooks.
- [x] Relocate all six clues and retain matching choice identities with validated overlaps.
- [x] Block departure until both retained facts exist; preserve pending questions on blocked moves.
- [x] Send deduplicated private CHECKPOINT status and display it in a separate UI component.
- [x] Preserve checkpoint release through trap returns and position-only restart.
- [x] Replace clue correctness statuses/text with neutral CLUE_SUBMITTED acknowledgement.
- [x] Keep qqq server-only, default-off and explicit through --dev-shortcuts; retain validation.
- [x] Document normal/test IntelliJ launch steps and the unimplemented finale-preview proposal.
- [x] Separate Notifications and Team Chat at the existing sidebar width with a draggable divider.
- [x] Reuse wrapped histories with independent scrolling, conditional following and Enter/Send.
- [x] Route game/connection notices by protocol type; keep player CHAT formatting and privacy.

Automated tests:

- [x] Checkpoint Maven verify: 38 tests passed; zero failures, errors or skips.
- [x] Checkpoint git diff --check passed.
- [x] Responsive-layout follow-up: Maven verify still passes all 38 tests.
- [x] Headless offscreen paints verify centred square bounds at 900x400, 400x900,
      800x800 and 250x180, blank margins, F-only jar and all four jar fill states.
- [x] Headless component checks verify one-line checkpoint height and hiding when inactive.
- [x] Neutral-clue/shortcut Maven verify: 46 tests passed; zero failures, errors or skips.
- [x] Neutral-clue/shortcut git diff --check passed.
- [x] Sidebar Maven verify: 50 tests passed; zero failures, errors or skips.
- [x] Sidebar git diff --check passed.

Manual tests (recorded from the user's confirmation; no additional checks are implied):

- [x] User confirmed collecting keys 1-9 on route A.
- [x] User confirmed opening Gates 1-3 on route A.
- [x] User confirmed collecting keys 1-9 on route B.
- [x] User confirmed opening Gates 1-3 on route B.
- [x] User confirmed clue interaction works manually, without specifying all scenarios.
- [x] User reported tested gameplay working and maze size correct for this milestone.
- [x] User confirmed the sidebar layout and adjustable divider.
- [ ] Manually check wrong-answer retries, cancellation/reopening and stale submissions.
- [ ] Manually check premature gate blocking, route isolation, floor rendering and passage.
- [ ] Check chat, maze focus, resizing to a 5 x 5 view and trap/checkpoint behavior.
- [ ] Confirm hints, rewards, traps, neutral feedback, connection notices and victory appear
      only in Notifications; player messages appear only in Team Chat, once per message.
- [ ] Scroll each history independently; check word wrapping, follow-at-bottom and no jump
      while reading older entries, including messages containing words such as hint/trap.
- [ ] Drag the divider and resize the window; verify section minimums and the unchanged
      sidebar width, compact header and largest centred maze with question controls shown/hidden.
- [ ] Send chat using Enter and Send; type WASD/arrows in inputs, then click the maze and
      confirm movement focus returns. Check checkpoint feedback and finale/jar displays.
- [ ] At each combined tile, enter freely; verify all departure directions wait for both facts.
- [ ] Check answer/wait/released labels, early numbered hints and no repeated held-key messages.
- [ ] Cancel/reopen, send a blank answer and chat while blocked; confirm no premature release.
- [ ] Release each checkpoint on both routes; enter its trap and leave after returning.
- [ ] On both routes, answer each clue correctly and wrongly in fresh server sessions.
- [ ] Verify only the partner sees the numbered direction; neither player sees correctness.
- [ ] Start with --dev-shortcuts, confirm TEST MODE, and exercise qqq at keys/clues/finale.
- [ ] Restart with empty server arguments; verify qqq gives normal key retry feedback.
- [ ] Check consumed floor views and cancel/reopen before submission.
- [ ] Check unavailable-recipient feedback without consumption; no recovery/pause is claimed.
- [ ] With one route incomplete or one player outside the centre, confirm F reports NOT_READY.
- [ ] Complete both routes, enter the centre, press E on F and compare both panels.
- [ ] Check answer-letter blanks, numeric progress and all four static jar states.
- [ ] Resize with and without question controls; check the centred maze, compact header,
      and jar beside visible F without expanding the authorised 5 x 5 view.
- [ ] Retry wrong answers, cancel/reopen and answer alternately from both clients.
- [ ] Move one player outside the centre, verify rejection, then return and resume progress.
- [ ] At 3/3, verify the exact shared victory message, blocked movement/answers and working chat.

Deferred visual work:

- [ ] Reddish-purple elixir vessel artwork/style near the final puzzle/gate.
- [ ] Detailed animated jar filling (visuals milestone).
- [ ] Gate-opening victory animation (visuals milestone).
- [x] Standalone environment textures for blank margins, paths and walls; object art remains future work.
- [x] Reusable gaming-style panel/control theme (first pass); further visual polish remains deferred.
- [ ] PNG artwork and visual polish; no additional world is part of this milestone.

Historical progression publication (5cce466, subsequently merged into main):

- [x] User authorised verification, review, commit and normal feature-branch push.
- [x] Published milestone included in merged main at baf085c (verified Git ancestry).

Publish only feature/harshan-two-player-map, without force. The requested commit message
is `Add cooperative checkpoints, shared finale and split game sidebar`. Actual commit,
push and final Git results belong in the publication hand-off; authorisation is not
evidence that those steps have already succeeded.

Verification used IntelliJ's bundled Maven:

```powershell
& 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.2\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' "-Dmaven.repo.local=$env:USERPROFILE\.m2\repository" -o verify
git diff --check
```

The sandbox attempt could not access the cached JUnit jar during test compilation.
The permitted checkpoint verify run passed 38 tests: 5 checkpoint, 6 clue, 5 finale,
4 game-state, 4 key progression, 4 map and 10 socket tests. The first checkpoint run
found an obsolete trap-test partner-position expectation after cooperative traversal;
it was corrected before the passing run. The prior finale run passed 32 tests.
The agent performed no live Swing or
manual finale checks. The user previously confirmed
clue interaction works manually; the individual scenarios above remain unchecked.
The responsive-layout follow-up also passed Maven verify and git diff --check.
A temporary Java harness run with `java '-Djava.awt.headless=true' -cp target/classes`
painted MazePanel into BufferedImages on the Swing event thread and checked bounds,
blank margins, visible-F jar placement/fill and compact checkpoint visibility/height.
These were automated offscreen checks, not live window, focus or visual testing.
Socket coverage walks all 18 keys and all six gates, checks premature collision and
private prompts, repeats wrong answers without changing time, rejects replays and
checks floor views. State tests additionally collect keys out of order to prove exact
key-set requirements and independent routes. Interaction cancellation/ownership and
the original map, chat, trap and allocation regressions remain covered.
Clue tests cover both outcomes for all six mappings, one-shot consumption, concurrent
submissions, 24 distinct assignments, stable cancellation/reopening, stale/forged/off-tile
and blank rejection, unavailable recipients and retained hints after a delivery race.
Socket tests assert the other player's exact HINT line with no preceding correctness
message and show both clue outcomes leave time unchanged before a trap deducts 60 seconds.
Finale tests cover all six gate prerequisites, shared-F access, both connected players
in the centre, distinct category assignments, blanks, retries, cancellation/reopening,
progress preservation through eligibility loss and position reset, stale/session IDs and
concurrent answers. The real-socket finale test traverses both routes, rejects early F,
checks free retries/time, alternates answerers, races the final answer, verifies one WIN
per client, blocks post-victory movement/answers and retains chat. Unjoined sockets receive
neither final prompts nor outcomes.

Checkpoint coverage includes loading order and overlap validation, all six unavoidable
checkpoints and floor relocations, both required facts, both clue outcomes, early hints,
blocked movement retaining pending questions, invalid/cancelled submissions, release
after trap return, and position-only restart. Real socket traversal cooperates at each
checkpoint before continuing keys/gates/finale. Dedicated socket checks assert exact
private status transitions, chat while blocked and no held-key status/cancellation flood.

The neutral-clue/shortcut extension passes 46 tests: the prior 38 plus four shortcut
state/service tests, two server-option tests and two socket tests. Both clue outcomes
assert the identical status and exact neutral text while checking the selected direction.
Shortcut tests cover disabled/default mode, exact trimmed matching, ordinary answers,
ownership, off-tile/cancelled/stale IDs, unavailable recipients, final eligibility,
concurrent exactly-once progress and the startup warning. Real sockets traverse both
routes using qqq, reject client-side enable attempts on a normal server and complete
all three interactive final questions. No live UI checks were performed for this extension.

The sidebar extension passes Maven verify with 50 tests: the existing 46 plus four
offscreen SidebarTest cases on the Swing event thread. They verify separate wrapped
histories, follow-at-bottom versus older reading, deferred user-scroll protection,
Enter/Send with no local echo, titles, fixed preferred width, initial split ratio and
usable divider limits. The initial test selected a scrollbar arrow instead of Send;
the selector was corrected before the passing run. git diff --check passed. No live
Swing, mouse-divider, keyboard-focus or end-to-end client routing checks were performed.

Future changes remain separated: layout/coordinates in maps and Maze/MapObject;
eligibility and rewards in GameState; question content/checking in QuestionBank and
questions.txt; delivery in ClientHandler/Protocol; controls in GameWindow; PNG rendering
in MazePanel with image resources. The original progression extension added no artwork;
the later UI passes add separate static environment textures; object artwork remains deferred.

## Original foundation notes

The original foundation replaced the four-player prototype with two players. Its
key-reward milestone is now extended to all nine keys and three gates on both routes.
Countdown and basic timeout loss are now integrated. Ready/lobby, restart agreement,
full round reset and session recovery remain unfinished. The original notes below
describe map and wire foundations;
the current integration contract and checklist above describe the working progression.

## Fixed map

![Two-player tile layout](map-layout.svg)

- `src/main/resources/maps/convergence.txt`: 35 rows × 47 columns. `#` is a wall,
  `.` a private corridor, `+` shared central floor, `A/B` spawns, `K/G/?/H/T/F`
  keys/gates/clues/choices/traps/final puzzle. `+` is rendered as ordinary floor.
  Combined clue/choices use `?`; `H` remains their logical metadata identity.
- `objects.csv`: `route,type,number,row,column`; route `0` = A, `1` = B, `-1` = shared.
  Coordinates are zero-based. `MapObject.id()` provides IDs such as `A-KEY-1`.
- A occupies the left side, B the horizontal mirror, and only `+` / `F` belong to the
  shared centre. `Maze.permits` enforces route ownership for both movement and views.
- This is a tile interpretation of the supplied drawing, not a pixel transcription:
  key/clue labels beside corridors become accessible tiles as agreed with Harshan.
  The order and trap branches are retained. Review visually before polishing artwork.

| Stage | A route | Implemented gate dependency (same on mirrored B route) |
|---|---|---|
| 1 | Spawn (2,3); key 1; clue/choice 1 (4,3), trap to the right; keys 2–3; gate 1 (10,8) | Keys 1–3 |
| 2 | Key 4; clue/choice 2 (16,9), trap to the left; keys 5–6; gate 2 (22,6) | Keys 4–6 |
| 3 | Key 7; clue/choice 3 (26,3), trap downwards; keys 8–9; gate 3 (32,17) | Keys 7–9 |
| Centre | Corridor rises from gate 3 to the shared area, rows 5–8, columns 19–27; F at (6,23) | Both complete routes and connected players in the centre unlock the shared three-question finale |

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

## Remaining integration work

1. Preserve the key/gate contract above and coordinate new Ready/round-phase interfaces.
   Do not duplicate game-rule checks in the UI or `ClientHandler`.
2. Integrate retained hints, detected presence and pending questions into networking's
   coordinated pause, token recovery and synchronisation lifecycle described above.
3. Coordinate Ready/round state with the existing JOIN-started countdown, then full reset and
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
  centre-only position visibility; all 18 distinct key questions; exact gate key sets even
  out of order; premature collision, independent routes, replay rejection and floor views.
- Real socket tests: isolated server subprocess on a temporary port, two joins and third
  rejection, ignored duplicate JOIN, global chat, movement/privacy, trap return with exactly
  60 seconds deducted, concurrent joins respecting capacity, all nine keys/three gates on
  both routes, private prompts, stable free retries, cancellation and forged/stale IDs.

The tests do not prove Swing visual interaction, Windows LAN connectivity, or future
question/lifecycle/reconnect behavior. Test the UI locally in IntelliJ and run the LAN
check on two laptops before the demonstration. JUnit 4.13.2 is test-only; the running
game has no new third-party dependency.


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
  banks. Horizontal passages use a 75-degree plan angle. Unlocked gate views become
  floor. The final gate is gold, with a static open pose at progress 3/3.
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

### Menu integration hand-off (12 November 2026)

The client now uses a single MenuWindow with separate MainMenuScreen, ConnectionScreen,
LobbyScreen, GamePanel and EndScreen components. GameWindow is the developer-launcher
compatibility wrapper. Host/Join, Ready and Play Again use the existing HostedServer,
NetworkClient and ClientSession backend; no server rules or protocol fields changed.

GamePanel consumes START, PAUSE, recovery, RESUME, ROUND_END and RETURN_LOBBY callbacks.
Fresh-round UI reset clears won/roundEnded, finale/question identities, motion revisions,
key-effect confirmations, checkpoint display and old hint notifications. Restoration keeps
pending question UI and avoids duplicate hint notices. Chat can still be opened from Results.
Connection attempts run outside Swing and have an identity to ignore late results after Back.

The avatar cards now select shared session-owned IDs (see avatar contract below).
The current backend only accepts RETURN_LOBBY after an outcome, so no fake
mid-round restart is exposed. Leaving a host session closes it for both players; leaving a
joined session does not free its seat. Tokens remain in memory, as documented by networking.

Manual checks still required: Host/Join/Ready in two application windows, pause/reconnect
presentation, Play Again after WIN/LOSE/recovery failure, Main Menu/quit cleanup, question
focus, sidebar scrolling and wide/small layouts. Test on two laptops separately. Screenshots
are offscreen rendering evidence, not a claim of live interactive or LAN validation.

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


## Gate offering hand-off (12 November 2026)

Route keys now make a gate ready, rather than automatically opening it. `gateReady(team,n)`
checks exact key sets; `gateOpen(team,n)` checks the separately retained opened set.
`interact()` gives an adjacent own-route closed gate a pending `GATE` interaction.
`answer(..., "PLACE_KEYS")` validates connection, identity, proximity and key set, then
opens atomically once. Wrong action, insufficient keys, cancellation, distance or stale
IDs do not open it. No question-bank entry or time penalty is involved.

`Interaction.openedGate()` supplies the exact gate number. ClientHandler forwards
`GATE_OPEN` and an authoritative VIEW after acceptance, independently of KEY_FOUND.
Open gates use VIEW j/k/l, decoded as OPEN_GATE with numbers 1/2/3; collision remains
server-owned. RecoveryBatch reuses that view. FreshRound constructs a clean opened set.
All six gates use different per-stage keeper dialogue and the same offering flow.

Client presentation: a cached transparent goblin portrait, Place Keys/Cancel controls,
1.1-second opposing leaf motion, retained arch/supports and settled open poses on restore.
The animation is cosmetic; server collision opens at acceptance. The final shared golden
gate/elixir animation remains a separate pending task.

Menu cards are translucent; key prompts move to the right of the central actor. Seeded
stone patches are clipped to outer decorative grass and never change terrain or privacy.
No live Swing or two-laptop checks are claimed for this update.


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
