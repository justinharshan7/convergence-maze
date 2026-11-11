package com.convergence.net.common;

/**
 * OWNER: Rathishan M. (networking).
 * Immutable VALUE OBJECT: the lobby status of both routes, as sent in one LOBBY line:
 *
 *   LOBBY &lt;phase&gt; &lt;A-state&gt; &lt;B-state&gt; &lt;A-name&gt; &lt;B-name&gt;
 *   e.g. LOBBY LOBBY READY CONNECTED Harshan Rathishan
 *
 * The server builds it (format) and the client reads it (parse), so both sides share one format.
 * Names never contain spaces on the wire (spaces become '_'); a missing name is "-".
 */
public final class LobbyState {

    /** What one route's seat looks like. */
    public enum Seat {
        EMPTY,       // nobody has joined this route yet
        CONNECTED,   // joined and connected, not Ready
        READY,       // joined, connected and Ready
        AWAY         // joined before, but the connection is down (recovery may be running)
    }

    private final String phase;
    private final Seat routeA;
    private final Seat routeB;
    private final String nameA;
    private final String nameB;

    public LobbyState(String phase, Seat routeA, Seat routeB, String nameA, String nameB) {
        this.phase = phase == null ? "LOBBY" : phase;
        this.routeA = routeA == null ? Seat.EMPTY : routeA;
        this.routeB = routeB == null ? Seat.EMPTY : routeB;
        this.nameA = wireName(nameA);
        this.nameB = wireName(nameB);
    }

    /** The round phase name: LOBBY, PLAYING, PAUSED or ENDED. */
    public String phase() { return phase; }

    /** Seat of route 0 (A) or route 1 (B). */
    public Seat seat(int route) { return route == 0 ? routeA : routeB; }

    /** Name on route 0 (A) or route 1 (B); "-" when the seat is empty. */
    public String name(int route) { return route == 0 ? nameA : nameB; }

    public boolean bothReady() { return routeA == Seat.READY && routeB == Seat.READY; }

    /** The protocol line for this state. */
    public String toLine() {
        return NetMessage.format(NetProtocol.LOBBY, phase, routeA, routeB, nameA, nameB);
    }

    /** Reads a LOBBY line. Returns null if it is not a valid LOBBY line. */
    public static LobbyState parse(String line) {
        NetMessage message = NetMessage.parse(line);
        if (!message.command().equals(NetProtocol.LOBBY) || message.argCount() < 3) return null;
        Seat a = seatOf(message.arg(1));
        Seat b = seatOf(message.arg(2));
        if (a == null || b == null) return null;
        return new LobbyState(message.arg(0), a, b, message.arg(3), message.arg(4));
    }

    private static Seat seatOf(String text) {
        for (Seat seat : Seat.values()) if (seat.name().equals(text)) return seat;
        return null;
    }

    private static String wireName(String name) {
        if (name == null || name.isBlank()) return "-";
        return name.strip().replaceAll("\\s+", "_");
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LobbyState that && toLine().equals(that.toLine());
    }

    @Override
    public int hashCode() { return toLine().hashCode(); }

    @Override
    public String toString() { return toLine(); }
}
