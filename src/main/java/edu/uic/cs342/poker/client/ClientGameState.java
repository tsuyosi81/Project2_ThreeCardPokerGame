package edu.uic.cs342.poker.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the client screens show. Only used on the JavaFX thread:
 * MessageProcessor and ClientContext change it, then call changed(),
 * and the screen controllers redraw.
 */
public class ClientGameState {
    // connection
    String host = "localhost";
    int port = 5555;
    String playerName = "";
    boolean connecting;
    boolean connected;
    boolean joined;
    boolean connectionLost;
    String lostReason = "";
    String connectError = "";
    boolean nameRejected;
    int clientId;

    // game (all values come from the server)
    String phase = "BETTING";
    int ante;
    int pairPlus;
    int play;
    int winnings;
    boolean anteCarried;
    List<String> cards = new ArrayList<>();
    String handName = "";
    String statusText = "";
    String errorText = "";
    boolean waiting;
    ResultView lastResult;
    final List<String> serverMessages = new ArrayList<>();

    private final List<Runnable> listeners = new ArrayList<>();

    public void addListener(Runnable r) {
        listeners.add(r);
    }

    public void clearListeners() {
        listeners.clear();
    }

    public void changed() {
        for (Runnable r : new ArrayList<>(listeners)) {
            r.run();
        }
    }

    /** Clears the game part before joining again. Total winnings start over with a new player. */
    void resetGame() {
        phase = "BETTING";
        ante = 0;
        pairPlus = 0;
        play = 0;
        winnings = 0;
        anteCarried = false;
        cards = new ArrayList<>();
        handName = "";
        statusText = "";
        errorText = "";
        waiting = false;
        lastResult = null;
        serverMessages.clear();
    }

    void addMessage(String text) {
        serverMessages.add(text);
        if (serverMessages.size() > 100) {
            serverMessages.remove(0);
        }
    }

    // read-only getters for the screens
    public String getHost() { return host; }
    public int getPort() { return port; }
    public String getPlayerName() { return playerName; }
    public boolean isConnecting() { return connecting; }
    public boolean isConnected() { return connected; }
    public boolean isConnectionLost() { return connectionLost; }
    public String getLostReason() { return lostReason; }
    public String getConnectError() { return connectError; }
    public boolean isNameRejected() { return nameRejected; }
    public int getClientId() { return clientId; }
    public String getPhase() { return phase; }
    public int getAnte() { return ante; }
    public int getPairPlus() { return pairPlus; }
    public int getPlay() { return play; }
    public int getWinnings() { return winnings; }
    public boolean isAnteCarried() { return anteCarried; }
    public List<String> getCards() { return cards; }
    public String getHandName() { return handName; }
    public String getStatusText() { return statusText; }
    public String getErrorText() { return errorText; }
    public boolean isWaiting() { return waiting; }
    public ResultView getLastResult() { return lastResult; }
    public List<String> getServerMessages() { return serverMessages; }
}
