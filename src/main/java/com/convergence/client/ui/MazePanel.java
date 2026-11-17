package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.GameConfig;
import com.convergence.game.TileType;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OWNER: Member 1. Draws ONLY the 5 x 5 window around the player (fog of war).
 * The player stays in the middle. The other player is drawn only when permitted by the server.
 * TODO (Member 1): progress counters and animations.
 */
public class MazePanel extends JPanel {
    private static final int TILE = 80;
    private static final int RADIUS = GameConfig.VIEW_RADIUS;
    private static final int SIZE = 2 * RADIUS + 1;

    private final char[][] view = new char[SIZE][SIZE];
    private int myRow, myCol;
    private int[] centre;
    private Runnable onFinalInteract = () -> {};

    void setOnFinalInteract(Runnable action) { onFinalInteract = action; }

    boolean finalPromptEligible() { return hasView && centre != null && finalCompleted < 3; }

    // Invert the same camera projection used for drawing; clicks never choose a player position.

    boolean finalCircleAt(int x, int y) {
        if (!finalPromptEligible()) return false;
        Insets insets = getInsets();
        int width = getWidth() - insets.left - insets.right;
        int height = getHeight() - insets.top - insets.bottom;
        int side = Math.min(width, height);
        if (side <= 0) return false;
        double left = insets.left + (width - side) / 2.0;
        double top = insets.top + (height - side) / 2.0;
        double u = (x - left) / side, v = (y - top) / side;
        double rim = freePosition == null ? 0 : FreeCamera.RIM_TILES / FreeCamera.VISIBLE_TILES;
        if (u < rim || v < rim || u >= 1 - rim || v >= 1 - rim) return false;
        double localX = u * SIZE, localY = v * SIZE;
        if (freePosition != null) {
            long now = System.nanoTime();
            FreeCamera.Frame camera = FreeCamera.follow(freePosition.x(now), freePosition.y(now), myRow, myCol);
            localX = u * FreeCamera.VISIBLE_TILES - camera.translateX(TILE) / TILE;
            localY = v * FreeCamera.VISIBLE_TILES - camera.translateY(TILE) / TILE;
        }
        int row = (int) Math.floor(localY), col = (int) Math.floor(localX);
        if (row < 0 || row >= SIZE || col < 0 || col >= SIZE) return false;
        char kind = TileType.kind(view[row][col]);
        return (kind == TileType.PATH || kind == TileType.FINAL_PUZZLE)
                && com.convergence.common.FinaleCircle.contains(centre[0], centre[1],
                        myCol - RADIUS + localX, myRow - RADIUS + localY);
    }

    public void setCentre(int row, int col) { centre = new int[]{row, col}; repaint(); }
    public void clearCentre() { centre = null; repaint(); }

    private int myTeam;
    private final int[] avatars = {0, 1};

    public void setAvatar(int route, int avatar) {
        new com.convergence.common.AvatarChoice(1, route, avatar);
        avatars[route] = avatar; repaint();
    }
    int avatarForRoute(int route) { return avatars[route]; }
    private boolean hasView;
    private java.awt.image.BufferedImage terrain;
    private boolean terrainDirty = true;
    private FreePosition freePosition;
    private long ownMotionVersion = -1;
    private final Map<Integer, Long> mateMotionVersions = new ConcurrentHashMap<>();
    private final Map<Integer, FreePosition> freeMates = new ConcurrentHashMap<>();
    private PlayerFacing facing = PlayerFacing.DOWN;
    private final PlayerWalkState walk = new PlayerWalkState();
    private final Map<Integer, PlayerWalkState> mateWalk = new ConcurrentHashMap<>();
    private final Map<Integer, int[]> mateHistory = new ConcurrentHashMap<>();
    private final Map<Integer, Long> mateSeen = new ConcurrentHashMap<>();
    private final javax.swing.Timer walkTimer = new javax.swing.Timer(16, event -> {
        repaint();
        if (!walking(System.nanoTime())) ((javax.swing.Timer) event.getSource()).stop();
    });

    // Animation histories never determine visibility; only the live server positions do.

    private boolean walking(long now) {
        return gateAnimation.active(now) || walk.active(now) || freePosition != null && freePosition.active(now)
                || mates.keySet().stream().anyMatch(id ->
                mateWalk.containsKey(id) && mateWalk.get(id).active(now));
    }

    private void startWalkingTimer() {
        if (isDisplayable() && walking(System.nanoTime())) walkTimer.start();
    }

    public void stopMotion() {
        walk.stop();
        mateWalk.values().forEach(PlayerWalkState::stop);
        long now = System.nanoTime();
        if (freePosition != null) freePosition.stop(now);
        freeMates.values().forEach(position -> position.stop(now));
        walkTimer.stop();
        repaint();
    }

    private final Map<Integer, PlayerFacing> mateFacing = new ConcurrentHashMap<>();

    // A local turn is cosmetic, even when the server blocks the requested step.

    public void face(PlayerFacing direction) {
        facing = direction;
        repaint();
    }

    PlayerFacing facing() {
        return facing;
    }

    PlayerFacing teammateFacing(int id) {
        return mateFacing.getOrDefault(id, PlayerFacing.DOWN);
    }
    private final Map<Integer, int[]> mates = new ConcurrentHashMap<>();
    private record SceneActor(double footY, Runnable paint) { }
    private final JarIndicator jar = new JarIndicator();
    private final FinalePresentation finale = new FinalePresentation();
    private final javax.swing.Timer finaleTimer = new javax.swing.Timer(25, event -> {
        repaint();
        if (!finale.active(System.nanoTime()) && !this.exitReady) ((javax.swing.Timer) event.getSource()).stop();
    });
    private int finalCompleted;
    private boolean gateAuthorized;
    private long gateCameraStarted;
    double finalGateOpening(long now) { return gateAuthorized ? finale.gate(now) : 0; }
    private boolean exitReady;
    private int exitCount;
    boolean exitPromptEligible() { return hasView && centre!=null && exitReady; }
    int exitCount() { return exitCount; }
    void setExitReady(int count) {
        exitReady=true; exitCount=count;
        if(isDisplayable()) finaleTimer.start();
        repaint();
    }
    void openFinalGate(boolean animate) {
        gateAuthorized=true; exitReady=false; stopMotion();
        gateCameraStarted=animate ? System.nanoTime() : 0;
        finale.openGate(animate,System.nanoTime());
        if(isDisplayable()) finaleTimer.start();
        repaint();
    }
    private final KeyCollectionEffect keyEffect = new KeyCollectionEffect();
    private final javax.swing.Timer keyTimer = new javax.swing.Timer(25, event -> {
        repaint();
        if (!keyEffect.active(System.nanoTime())) ((javax.swing.Timer) event.getSource()).stop();
    });

    // Only a server reward starts the effect; E, cancel and wrong answers never call this.

    boolean keyPromptEligible() {
        return hasView && TileType.kind(view[RADIUS][RADIUS]) == TileType.KEY
                && !keyEffect.covers(myRow, myCol, System.nanoTime());
    }

    boolean gatePromptEligible() {
        if (!hasView) return false;
        for (int[] delta : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
            if (TileType.kind(view[RADIUS + delta[0]][RADIUS + delta[1]]) == TileType.GATE) return true;
        }
        return false;
    }

    private final GateOpeningAnimation gateAnimation = new GateOpeningAnimation();

    public void gateOpened(int number) {
        gateAnimation.start(number, System.nanoTime());
        if (isDisplayable()) walkTimer.start();
        repaint();
    }

    public void keyCollected(int route, int number) {
        if (route != myTeam || !hasView) return;
        if (keyEffect.start(number, myRow, myCol, System.nanoTime()) && isDisplayable()) {
            keyTimer.start();
        }
        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (keyEffect.active(System.nanoTime())) keyTimer.start();
        startWalkingTimer();
    }

    @Override
    public void removeNotify() {
        finaleTimer.stop();
        keyTimer.stop();
        stopMotion();
        super.removeNotify();
    }

    public MazePanel() {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) view[r][c] = TileType.WALL;
        }
        setPreferredSize(new Dimension(SIZE * TILE, SIZE * TILE));
        setMinimumSize(new Dimension(0, 0));

        // Clicking the maze gives it keyboard focus.

        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                requestFocusInWindow();
                if (javax.swing.SwingUtilities.isLeftMouseButton(e) && finalCircleAt(e.getX(), e.getY())) {
                    onFinalInteract.run();
                }
            }
        });
    }

    public void setTeam(int team) {
        myTeam = team;
        repaint();
    }

    /** data = the 5 rows joined with '/'. */
    public void setView(int row, int col, String data) {
        String[] incoming = data.split("/");
        boolean trap = incoming.length > RADIUS && incoming[RADIUS].length() > RADIUS
                && TileType.kind(incoming[RADIUS].charAt(RADIUS)) == TileType.TRAP;
        boolean leavingTrap = hasView
                && TileType.kind(view[RADIUS][RADIUS]) == TileType.TRAP;
        walk.observe(row, col, !hasView || trap || leavingTrap, System.nanoTime());
        if (hasView && !trap && !leavingTrap) {
            facing = PlayerFacing.afterStep(facing, row - myRow, col - myCol);
        }
        terrainDirty = true;
        myRow = row;
        myCol = col;
        hasView = true;
        startWalkingTimer();
        String[] rows = data.split("/");
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                boolean ok = r < rows.length && c < rows[r].length();
                view[r][c] = ok ? rows[r].charAt(c) : TileType.WALL;
            }
        }
        repaint();
    }

    public void setTeammate(int id, int row, int col) {
        long now = System.nanoTime();
        int[] previous = mateHistory.get(id);
        boolean stale = now - mateSeen.getOrDefault(id, now) > 500_000_000L;
        PlayerFacing old = teammateFacing(id);
        mateFacing.put(id, previous == null || stale ? PlayerFacing.DOWN
                : PlayerFacing.afterStep(old, row - previous[0], col - previous[1]));
        mateWalk.computeIfAbsent(id, unused -> new PlayerWalkState())
                .observe(row, col, previous == null || stale, now);
        mateHistory.put(id, new int[]{row, col});
        mateSeen.put(id, now);
        mates.put(id, new int[]{row, col});
        startWalkingTimer();
        repaint();
    }

    public void setMotion(boolean own, int id, int row, int col, int offsetX, int offsetY,
                          PlayerFacing direction, long version, String cause) {
        if (Math.abs(offsetX) > 500 || Math.abs(offsetY) > 500) return;
        if (own && (!hasView || myRow != row || myCol != col)) return;
        int[] mate = mates.get(id);
        if (!own && (mate == null || mate[0] != row || mate[1] != col)) return;
        long previous = own ? ownMotionVersion : mateMotionVersions.getOrDefault(id, -1L);
        if (version <= previous) return;
        if (own) ownMotionVersion = version;
        else mateMotionVersions.put(id, version);
        long now = System.nanoTime();
        FreePosition position;
        PlayerWalkState animation;
        if (own) {
            if (freePosition == null) freePosition = new FreePosition();
            position = freePosition; animation = walk; facing = direction;
        } else {
            position = freeMates.computeIfAbsent(id, ignored -> new FreePosition());
            animation = mateWalk.computeIfAbsent(id, ignored -> new PlayerWalkState());
            mateFacing.put(id, direction);
        }
        double unit = GameConfig.POSITION_UNITS;
        boolean moved = position.observe(col + 0.5 + offsetX / unit,
                row + 0.5 + offsetY / unit, cause.equals("SNAP"), now);
        if (moved) animation.step(now);
        else if (!cause.equals("STEP")) animation.stop();
        startWalkingTimer();
        repaint();
    }

    // New rounds discard old revisions and effects so fresh low-numbered motion is accepted.

    void resetRound() {
        stopMotion();
        clearPlayers();
        ownMotionVersion = -1;
        freePosition = null;
        hasView = false;
        centre = null;
        facing = PlayerFacing.DOWN;
        finalCompleted = 0;
        gateAuthorized=false; gateCameraStarted=0; exitReady=false; exitCount=0;
        jar.setProgress(0);
        finale.update(0, false, System.nanoTime());
        finaleTimer.stop();
        keyTimer.stop();
        keyEffect.reset();
        gateAnimation.clear();
        for (char[] row : view) java.util.Arrays.fill(row, TileType.WALL);
        terrainDirty = true;
        repaint();
    }

    public void clearPlayers() {
        mates.clear();
        freeMates.clear();
        mateMotionVersions.clear();
        mateFacing.clear();
        mateHistory.clear();
        mateSeen.clear();
        mateWalk.clear();
        repaint();
    }

    // HIDE_PLAYERS hides immediately; a following POS may reuse a recent visible step history.

    public void beginPlayerRefresh() {
        mates.clear();
        repaint();
    }

    public void setFinalProgress(int completed) { setFinalProgress(completed, false); }

    public void setFinalProgress(int completed, boolean animate) {
        // A full jar arms the arrival seal; movement stops only when the gate is authorized.
        finalCompleted = Math.max(0, Math.min(3, completed));
        jar.setProgress(completed);
        finale.update(completed, animate, System.nanoTime());
        if (isDisplayable() && finale.active(System.nanoTime())) finaleTimer.start();
        repaint();
    }

    // Decorate only a visible floor beside F, without hiding either player's marker.

    private void paintFinalJar(Graphics2D graphics) {
        if (centre == null) return;
        int row = centre[0] - myRow + RADIUS + com.convergence.common.FinaleLayout.JAR_ROW_OFFSET;
        int col = centre[1] - myCol + RADIUS + com.convergence.common.FinaleLayout.JAR_COL_OFFSET;
        if (row >= 0 && row < SIZE && col >= 0 && col < SIZE
                && TileType.kind(view[row][col]) == TileType.PATH) {
            jar.paint(graphics, (int) Math.round((col + com.convergence.common.FinaleLayout.JAR_X_SHIFT) * TILE),
                    row * TILE, (int)Math.round(TILE * com.convergence.common.FinaleLayout.JAR_SCALE), finale.fill(System.nanoTime()));
        }
    }

    private Color colorOf(char t) {
        switch (TileType.kind(t)) {
            case TileType.WALL: return new Color(34, 100, 34);
            case TileType.KEY: return new Color(240, 190, 30);
            case TileType.GATE: return new Color(120, 150, 200);
            case TileType.TRAP: return new Color(200, 40, 40);
            case TileType.CLUE: return new Color(140, 70, 200);
            case TileType.CHOICE: return new Color(250, 235, 190);
            case TileType.FINAL_PUZZLE: return Color.BLACK;
            default: return new Color(232, 222, 190);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Insets insets = getInsets();
        int width = getWidth() - insets.left - insets.right;
        int height = getHeight() - insets.top - insets.bottom;
        int side = Math.min(width, height);
        if (side <= 0) return;

        Rectangle2D square = new Rectangle2D.Double(insets.left + (width - side) / 2.0,
                insets.top + (height - side) / 2.0, side, side);
        MasonryBackgroundPainter.paint((Graphics2D) g, getWidth(), getHeight(), square);
        int frameEdges = ViewportFrameShadow.visibleEdges(getWidth(), getHeight(), square);
        int terrainSide = freePosition == null ? side
                : (int) Math.ceil(side * SIZE / FreeCamera.VISIBLE_TILES);
        ensureTerrain(terrainSide);

        // Keep drawing in tile coordinates so labels and markers scale together.
        Graphics2D grid = (Graphics2D) g.create();
        try {
            grid.translate(insets.left + (width - side) / 2.0,
                    insets.top + (height - side) / 2.0);
            double scale = side / (double) (SIZE * TILE);
            grid.scale(scale, scale);
            grid.clip(new Rectangle2D.Double(0, 0, SIZE * TILE, SIZE * TILE));
            grid.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            // The outer received tiles buffer the camera; only confirmed motion drives its position.

            if (freePosition != null) {
                long now = System.nanoTime();
                FreeCamera.Frame camera = FreeCamera.follow(freePosition.x(now),
                        freePosition.y(now), myRow, myCol);
                if(gateAuthorized) {
                    double t=gateCameraStarted==0 ? 1 : Math.max(0,Math.min(1,
                            (now-gateCameraStarted)/700_000_000.0));
                    double ease=t*t*(3-2*t);
                    // Reveal the complete upright gate within the same received five rows.
                    camera=new FreeCamera.Frame(camera.x(),Math.max(FreeCamera.VISIBLE_TILES/2-FreeCamera.RIM_TILES,camera.y()-.25*ease));
                }
                double zoom = SIZE / FreeCamera.VISIBLE_TILES;
                grid.scale(zoom, zoom);
                grid.translate(camera.translateX(TILE), camera.translateY(TILE));
            }
            paintGrid(grid, frameEdges);
        } finally {
            grid.dispose();
        }
        if (freePosition != null) {
            Graphics2D frame = (Graphics2D) g.create();
            try {
                frame.translate(square.getX(), square.getY());
                frame.scale(side / (double) (SIZE * TILE), side / (double) (SIZE * TILE));
                FreeCamera.paintRim(frame, SIZE * TILE);
                ViewportFrameShadow.paint(frame, SIZE * TILE, TILE, frameEdges);
            } finally {
                frame.dispose();
            }
        }
    }

    private void drawLabel(Graphics2D g, String text, int row, int col) {
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(text, col * TILE + (TILE - metrics.stringWidth(text)) / 2,
                row * TILE + (TILE - metrics.getHeight()) / 2 + metrics.getAscent());
    }

    private String labelFor(char tile) {
        char kind = TileType.kind(tile);
        // Artwork identifies keys and checkpoints; numbers stay in server metadata and hints.

        if (kind == TileType.KEY || kind == TileType.CLUE || kind == TileType.CHOICE
                || kind == TileType.GATE || kind == TileType.OPEN_GATE || kind == TileType.FINAL_PUZZLE
                || kind == TileType.TRAP) {
            return null;
        }
        int number = TileType.number(tile);
        if (number > 0) {
            String prefix = kind == TileType.KEY ? "K" : kind == TileType.GATE ? "G" : "C";
            return prefix + number;
        }
        return kind == TileType.TRAP || kind == TileType.CHOICE || kind == TileType.FINAL_PUZZLE
                ? String.valueOf(kind) : null;
    }

    private boolean playerOnTile(int row, int col) {
        if (!hasView || TileType.kind(view[row][col]) == TileType.WALL) return false;
        if (row == RADIUS && col == RADIUS) return true;
        return mates.values().stream().anyMatch(position -> position[0] == myRow + row - RADIUS
                && position[1] == myCol + col - RADIUS);
    }

    // Occupied object labels move to a small top badge rather than hiding behind the sprite.

    private void paintOccupiedLabel(Graphics2D graphics, String label, int row, int col) {
        FontMetrics metrics = graphics.getFontMetrics();
        int x = col * TILE + 3, y = row * TILE + 2;
        graphics.setColor(new Color(248, 232, 197, 240));
        graphics.fillRoundRect(x, y, metrics.stringWidth(label) + 6, metrics.getHeight() + 2, 4, 4);
        graphics.setColor(Color.BLACK);
        graphics.drawString(label, x + 3, y + 1 + metrics.getAscent());
    }

    // Cache the detailed environment at screen resolution; only actors redraw each motion frame.

    private void ensureTerrain(int side) {
        if (terrain == null || terrain.getWidth() != side) {
            terrain = new java.awt.image.BufferedImage(side, side,
                    java.awt.image.BufferedImage.TYPE_INT_RGB);
            terrainDirty = true;
        }
        if (!terrainDirty) return;
        Graphics2D g = terrain.createGraphics();
        try {
            g.scale(side / (double) (SIZE * TILE), side / (double) (SIZE * TILE));
            paintTerrain(g);
        } finally {
            g.dispose();
        }
        terrainDirty = false;
    }

    private void paintTerrain(Graphics2D g) {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                boolean environment = EnvironmentTileRenderer.paint(g, view, r, c,
                        myRow + r - RADIUS, myCol + c - RADIUS, TILE);
                if (!environment) {
                    g.setColor(colorOf(view[r][c]));
                    g.fillRect(c * TILE, r * TILE, TILE, TILE);
                }
            }
        }

        GrassPathEdgeRenderer.paint(g, view, myRow - RADIUS, myCol - RADIUS, TILE);
        StoneEdgingRenderer.paint(g, view, myRow - RADIUS, myCol - RADIUS, TILE);

        // Sparse props stay in known blocked grass and never cover interactive objects.

        GardenDecorationRenderer.paint(g, view, myRow - RADIUS, myCol - RADIUS, TILE);

    }

    private void paintGrid(Graphics2D g, int frameEdges) {
        g.drawImage(terrain, 0, 0, SIZE * TILE, SIZE * TILE, null);
        if (freePosition == null) ViewportFrameShadow.paint(g, SIZE * TILE, TILE, frameEdges);

        // Paint visible object artwork before players, keeping their ground continuous.

        for (int row = 0; row < SIZE; row++) for (int col = 0; col < SIZE; col++) {
            boolean key = TileType.kind(view[row][col]) == TileType.KEY;
            if (key && (playerOnTile(row, col)
                    || keyEffect.covers(myRow + row - RADIUS, myCol + col - RADIUS,
                    System.nanoTime()))) continue;
            if (TileType.kind(view[row][col]) == TileType.TRAP) {
                TrapArtworkRenderer.paint(g, col * TILE, row * TILE, TILE);
            }
            MazeObjectRenderer.paint(g, view[row][col], col * TILE, row * TILE, TILE);

        }
        if (centre == null) CentreGroundRenderer.paint(g, view, TILE);
        else CentreGroundRenderer.paint(g, view, TILE,
                centre[0] - myRow + RADIUS, centre[1] - myCol + RADIUS);
        if(centre!=null) {
            FinaleEnclosure.paint(g,view,centre[0]-myRow+RADIUS,centre[1]-myCol+RADIUS,TILE,false);
            if(exitReady) FinaleEnclosure.paintExit(g,view,centre[0]-myRow+RADIUS,centre[1]-myCol+RADIUS,TILE);
        }
        GateSceneRenderer.paint(g, view, TILE, gateAuthorized,
                number -> gateAnimation.progress(number, System.nanoTime()),
                finalGateOpening(System.nanoTime()), centre == null);
        if (centre != null) {
            FinalGateBoundaryRenderer.paint(g, view, centre[0] - myRow + RADIUS,
                    centre[1] - myCol + RADIUS, TILE, finalGateOpening(System.nanoTime()));
        }
        for (int row = 0; row < SIZE; row++) for (int col = 0; col < SIZE; col++) {
            String label = labelFor(view[row][col]);
            if (label != null && !playerOnTile(row, col)) {
                char kind = TileType.kind(view[row][col]);
                if (kind == TileType.KEY || kind == TileType.CLUE || kind == TileType.CHOICE) {
                    paintOccupiedLabel(g, label, row, col);
                    continue;
                }
                g.setColor(TileType.kind(view[row][col]) == TileType.FINAL_PUZZLE
                        ? Color.WHITE : Color.BLACK);
                drawLabel(g, label, row, col);
            }
        }
        // Feet determine whether a player belongs behind or in front of the solid pedestal.

        java.util.List<SceneActor> actors = new java.util.ArrayList<>();
        boolean sharedTile = false;
        for (var mate : mates.entrySet()) {
            int[] m = mate.getValue();
            int dr = m[0] - myRow + RADIUS;
            int dc = m[1] - myCol + RADIUS;
            if (hasView && dr >= 0 && dr < SIZE && dc >= 0 && dc < SIZE
                    && TileType.kind(view[dr][dc]) != TileType.WALL) {
                boolean overlap = dr == RADIUS && dc == RADIUS;
                sharedTile |= overlap;
                int otherTeam = 1 - myTeam;
                long now = System.nanoTime();
                int frame = mateWalk.containsKey(mate.getKey())
                        ? mateWalk.get(mate.getKey()).frame(now) : -1;
                FreePosition position = freeMates.get(mate.getKey());
                if (position != null) {
                    double footX = (position.x(now) - myCol + RADIUS) * TILE;
                    double footY = (position.y(now) - myRow + RADIUS) * TILE;
                    actors.add(new SceneActor(footY, () -> PlayerSpriteRenderer.paintFree(g, avatars[otherTeam],
                            footX, footY, TILE, teammateFacing(mate.getKey()), frame)));
                } else {
                    actors.add(new SceneActor((dr + .89) * TILE, () ->
                            PlayerSpriteRenderer.paint(g, avatars[otherTeam], dc * TILE, dr * TILE, TILE,
                                    overlap ? (otherTeam == 0 ? -1 : 1) : 0, teammateFacing(mate.getKey()), frame)));
                }
            }
        }
        if (hasView && TileType.kind(view[RADIUS][RADIUS]) != TileType.WALL) {
            long now = System.nanoTime();
            if (freePosition != null) {
                double footX = (freePosition.x(now) - myCol + RADIUS) * TILE;
                double footY = (freePosition.y(now) - myRow + RADIUS) * TILE;
                actors.add(new SceneActor(footY, () -> PlayerSpriteRenderer.paintFree(g, avatars[myTeam],
                        footX, footY, TILE, facing, walk.frame(now))));
            } else {
                int slot = sharedTile ? (myTeam == 0 ? -1 : 1) : 0;
                actors.add(new SceneActor((RADIUS + .89) * TILE, () ->
                        PlayerSpriteRenderer.paint(g, avatars[myTeam], RADIUS * TILE, RADIUS * TILE, TILE,
                                slot, facing, walk.frame(now))));
            }
        }
        actors.add(new SceneActor(centre == null ? Double.NEGATIVE_INFINITY
                : (centre[0] - myRow + RADIUS + com.convergence.common.FinaleLayout.JAR_ROW_OFFSET + .94 * com.convergence.common.FinaleLayout.JAR_SCALE) * TILE, () -> paintFinalJar(g)));
        actors.sort(java.util.Comparator.comparingDouble(SceneActor::footY));
        actors.forEach(actor -> actor.paint().run());
        if(centre!=null) FinaleEnclosure.paint(g,view,centre[0]-myRow+RADIUS,
                centre[1]-myCol+RADIUS,TILE,true);

        // Draw held keys last, so the character cannot hide them. Clip to the maze viewport.

        Graphics2D floating = (Graphics2D) g.create();
        try {
            floating.clip(new Rectangle2D.Double(0, 0, SIZE * TILE, SIZE * TILE));
            for (int row = 0; row < SIZE; row++) for (int col = 0; col < SIZE; col++) {
                if (TileType.kind(view[row][col]) == TileType.KEY && playerOnTile(row, col)
                        && !keyEffect.covers(myRow + row - RADIUS,
                        myCol + col - RADIUS, System.nanoTime())) {
                    double x = col + 0.25, y = row - 0.19;
                    if (row == RADIUS && col == RADIUS && freePosition != null) {
                        long now = System.nanoTime();
                        x = freePosition.x(now) - myCol + RADIUS - 0.25;
                        y = freePosition.y(now) - myRow + RADIUS - 1.08;
                    }
                    MazeObjectRenderer.paintFloatingKey(floating, x * TILE, y * TILE, TILE * 0.5);
                }
            }
            keyEffect.paint(floating, myRow - RADIUS, myCol - RADIUS,
                    SIZE, SIZE, TILE, System.nanoTime());
        } finally {
            floating.dispose();
        }
        for (int row = 0; row < SIZE; row++) for (int col = 0; col < SIZE; col++) {
            String label = labelFor(view[row][col]);
            if (label != null && playerOnTile(row, col)) paintOccupiedLabel(g, label, row, col);
        }
    }
}
