package edu.uic.cs342.poker.protocol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The text protocol shared by the server and the client.
 * One message per line. Fields are separated by '|'. Card lists use ','.
 * Full description: docs/PROTOCOL.md
 */
public final class Protocol {
    public static final int DEFAULT_PORT = 5555;

    // client -> server
    public static final String JOIN = "JOIN";
    public static final String BET = "BET";
    public static final String PLAY = "PLAY";
    public static final String FOLD = "FOLD";
    public static final String NEW_ROUND = "NEW_ROUND";
    public static final String QUIT = "QUIT";

    // server -> client
    public static final String WELCOME = "WELCOME";
    public static final String STATE = "STATE";
    public static final String CARDS = "CARDS";
    public static final String RESULT = "RESULT";
    public static final String ERROR = "ERROR";
    public static final String GOODBYE = "GOODBYE";

    // error codes
    public static final String E_MALFORMED = "MALFORMED";
    public static final String E_UNKNOWN = "UNKNOWN_COMMAND";
    public static final String E_NOT_JOINED = "NOT_JOINED";
    public static final String E_BAD_NAME = "BAD_NAME";
    public static final String E_NAME_TAKEN = "NAME_TAKEN";
    public static final String E_INVALID_BET = "INVALID_BET";
    public static final String E_WRONG_PHASE = "WRONG_PHASE";
    public static final String E_SERVER = "SERVER_ERROR";

    private Protocol() {
    }

    /** Splits a line into a Message. Throws IllegalArgumentException for an empty line. */
    public static Message parse(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Empty message");
        }
        String[] parts = line.trim().split("\\|", -1);
        String type = parts[0].trim().toUpperCase();
        List<String> fields = new ArrayList<>(Arrays.asList(parts).subList(1, parts.length));
        return new Message(type, fields);
    }

    /** Player names: 1 to 16 letters or numbers (so they can never contain '|' or a newline). */
    public static boolean isValidName(String name) {
        return name != null && name.matches("[A-Za-z0-9]{1,16}");
    }

    /** Makes free text safe to put in a field. */
    public static String clean(String text) {
        return text == null ? "" : text.replace('|', '/').replace('\n', ' ').replace('\r', ' ');
    }

    // ---------- client messages ----------

    public static String join(String name) {
        return JOIN + "|" + name;
    }

    public static String bet(int ante, int pairPlus) {
        return BET + "|" + ante + "|" + pairPlus;
    }

    // ---------- server messages ----------

    public static String welcome(int clientId, String name) {
        return WELCOME + "|" + clientId + "|" + name;
    }

    /** STATE|phase|ante|pairPlus|play|winnings|anteCarried|text */
    public static String state(String phase, int ante, int pairPlus, int play, int winnings,
                               boolean anteCarried, String text) {
        return STATE + "|" + phase + "|" + ante + "|" + pairPlus + "|" + play + "|" + winnings
                + "|" + anteCarried + "|" + clean(text);
    }

    /** CARDS|KH,KS,4D|handName */
    public static String cards(List<String> cardCodes, String handName) {
        return CARDS + "|" + String.join(",", cardCodes) + "|" + clean(handName);
    }

    /**
     * RESULT|outcome|playerHand|dealerCards|dealerHand|dealerQualified|anteChange|playChange|
     *        pairPlusChange|roundTotal|winnings
     */
    public static String result(String outcome, String playerHand, List<String> dealerCards, String dealerHand,
                                boolean dealerQualified, int ante, int play, int pairPlus, int roundTotal,
                                int winnings) {
        return RESULT + "|" + outcome + "|" + clean(playerHand) + "|" + String.join(",", dealerCards) + "|"
                + clean(dealerHand) + "|" + dealerQualified + "|" + ante + "|" + play + "|" + pairPlus + "|"
                + roundTotal + "|" + winnings;
    }

    public static String error(String code, String text) {
        return ERROR + "|" + code + "|" + clean(text);
    }

    public static String goodbye(String reason) {
        return GOODBYE + "|" + clean(reason);
    }
}
