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
    public static final String MOVE = "MOVE";           // MOVE <UP|DOWN|LEFT|RIGHT>
    public static final String INTERACT = "INTERACT";   // player pressed E on a key or clue
    public static final String ANSWER = "ANSWER";       // ANSWER <questionId> <text>  (key or clue answer)
    public static final String CANCEL = "CANCEL";       // CANCEL <questionId>
    public static final String INTERACTION = "INTERACTION"; // <id-or-> <status> <message>; requester only

    // CLUE_CORRECT/CLUE_WRONG close the question after consuming a valid submission.
    // UNAVAILABLE/INVALID preserve the question and clue; CONSUMED rejects repeat E.
    // Only the answering player receives correctness. A stale answer never consumes a clue.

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

    public static final String KEY_FOUND = "KEY_FOUND"; // KEY_FOUND <team> <keyNumber 1-9>
    public static final String GATE_OPEN = "GATE_OPEN"; // GATE_OPEN <team> <gateNumber 1-3>
    public static final String TIME = "TIME";           // TIME <secondsLeft>  (sent to everyone, also after a trap)
    public static final String TRAP = "TRAP";           // TRAP <playerId>  sent to that player's team: back to the choice block
    public static final String FINAL_PUZZLE = "FINAL_PUZZLE";
    public static final String WIN = "WIN";
    public static final String LOSE = "LOSE";
    public static final String RESTART = "RESTART";
}
