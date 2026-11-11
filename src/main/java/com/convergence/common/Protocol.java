package com.convergence.common;

/**
 * SHARED. The language between client and server.
 * One line of text per message:  COMMAND arg1 arg2 ...   (no spaces inside an argument,
 * except the last one, e.g. chat text).
 * Change only after telling the team.
 *
 * FOG OF WAR: the server never sends the whole maze. Each player gets only the 5 x 5 tiles around
 * them (VIEW). The other player's position (POS) is visible only inside the shared centre.
 */
public class Protocol {
    public static final int PORT = GameConfig.PORT;

    // ---- Client -> Server ----
    public static final String JOIN = "JOIN";           // JOIN <name>
    // STEP sends only a direction, never a client-selected position. STOP selects free mode.
    // MOTION <id> <row> <col> <offsetX> <offsetY> <facing> <version> <STEP|SNAP|HOLD>
    // Offsets use GameConfig.POSITION_UNITS per tile; route privacy is unchanged.

    public static final String STEP = "STEP";
    public static final String MOTION = "MOTION";
    public static final String MOVE = "MOVE";           // MOVE <UP|DOWN|LEFT|RIGHT>
    public static final String INTERACT = "INTERACT";   // player pressed E on a key or clue
    public static final String ANSWER = "ANSWER";       // ANSWER <questionId> <text>  (key or clue answer)
    // Optional question guidance; requester only. HINT remains the partner's route direction.

    public static final String REQUEST_HINT = "REQUEST_HINT"; // REQUEST_HINT <active question ID>
    public static final String QUESTION_HINT = "QUESTION_HINT"; // QUESTION_HINT <id> <guidance>
    public static final String CANCEL = "CANCEL";       // CANCEL <questionId>
    public static final String INTERACTION = "INTERACTION"; // <id-or-> <status> <message>; requester only

    // CLUE_SUBMITTED closes the question after either valid clue outcome, without correctness.
    // Message: "Clue submitted. A direction has been sent to your partner."
    // UNAVAILABLE/INVALID preserve the question and clue; CONSUMED rejects repeat E.
    // Both players receive neutral feedback. A stale answer never consumes a clue.

    public static final String CHAT = "CHAT";           // CHAT <text>  (server sends: CHAT <name> <text> to everyone)

    // ---- Server -> Client ----
    public static final String WELCOME = "WELCOME";     // WELCOME <playerId> <team 0=A 1=B>
    public static final String FULL = "FULL";           // game already has 2 players
    public static final String LOBBY = "LOBBY";         // LOBBY <count>
    public static final String START = "START";         // game begins
    public static final String VIEW = "VIEW";           // VIEW <myRow> <myCol> <row1/row2/.../row5>  (5 x 5 tiles around me; keys 1-9, gates a-c, clues d-f)
    public static final String POS = "POS";             // POS <playerId> <row> <col>  (only a visible player in the shared centre)
    public static final String HIDE_PLAYERS = "HIDE_PLAYERS"; // clear cached partner positions before fresh POS messages
    public static final String QUESTION = "QUESTION";   // QUESTION <id> <kind KEY|CLUE> <text>
    public static final String HINT = "HINT";           // HINT At Choice <n>, go <direction>.

    // HINT goes only to the other route, using absolute screen directions.
    // It includes no correctness flag, answer, opposing position or hidden map tiles.

    // CHECKPOINT <number-or-0> <submitted 0|1> <hintReady 0|1> <released 0|1>
    // Player-only status changes; zero clears the display. No movement-repeat chat messages.

    public static final String CHECKPOINT = "CHECKPOINT";
    public static final String KEY_FOUND = "KEY_FOUND"; // KEY_FOUND <team> <keyNumber 1-9>
    public static final String GATE_OPEN = "GATE_OPEN"; // GATE_OPEN <team> <gateNumber 1-3>
    public static final String TIME = "TIME";           // TIME <secondsLeft>  (sent to everyone, also after a trap)
    public static final String TRAP = "TRAP";           // TRAP <playerId>  sent to that player's team: back to the choice block
    // Finale ANSWER/CANCEL uses <sessionId>:<questionId> as the existing ID field.
    // INTERACTION feedback uses that ID and RETRY, INVALID, STALE, NOT_READY or FINISHED.
    // Successful answers use FINAL_ADVANCED/FINAL_WON; opening uses FINAL_OPEN.


    // FINAL_PUZZLE <sessionId> <questionId> <completed> <total> <letters> <prompt>

    public static final String FINAL_PUZZLE = "FINAL_PUZZLE";

    // FINAL_PROGRESS <sessionId> <completed> <total>; both clients, monotonic progress

    public static final String FINAL_PROGRESS = "FINAL_PROGRESS";
    public static final String WIN = "WIN"; // WIN <sessionId> <victory message>; exactly once
    public static final String LOSE = "LOSE";
    public static final String RESTART = "RESTART";
}
