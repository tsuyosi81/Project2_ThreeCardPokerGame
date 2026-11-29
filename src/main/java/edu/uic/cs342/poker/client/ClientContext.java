package edu.uic.cs342.poker.client;

import edu.uic.cs342.poker.protocol.Protocol;

import java.util.function.Supplier;

/**
 * Ties the client together: the current connection, the game state and the navigator.
 * Controllers call these methods on the JavaFX thread; none of them block,
 * because ServerConnection does its socket work on worker threads.
 */
public class ClientContext {
    private final ClientGameState state = new ClientGameState();
    private final Supplier<ServerConnection> connectionFactory;
    private SceneNavigator navigator;
    private ServerConnection connection;

    public ClientContext(Supplier<ServerConnection> connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    public ClientGameState state() {
        return state;
    }

    public SceneNavigator navigator() {
        return navigator;
    }

    void setNavigator(SceneNavigator navigator) {
        this.navigator = navigator;
    }

    /** True if this connection is the one in use (events from an old one are ignored). */
    boolean isCurrent(ServerConnection c) {
        return c != null && c == connection;
    }

    // ---------- connecting ----------

    public void connect(String host, int port, String name) {
        dropConnection();
        state.host = host;
        state.port = port;
        state.playerName = name;
        state.connecting = true;
        state.connected = false;
        state.joined = false;
        state.connectionLost = false;
        state.connectError = "";
        state.nameRejected = false;
        state.resetGame();
        state.changed();

        connection = connectionFactory.get();
        connection.connect(host, port, new MessageProcessor(this, connection));
    }

    public void reconnect() {
        connect(state.host, state.port, state.playerName);
    }

    /** The player chose to leave: say QUIT, close, and go back to the Connection screen. */
    public void leave() {
        if (connection != null && state.connected) {
            connection.send(Protocol.QUIT);
        }
        dropConnection();
        state.connected = false;
        state.joined = false;
        state.connectionLost = false;
        state.connecting = false;
        navigator.show(Screen.CONNECT);
    }

    /** Closes the current connection on purpose; later events from it are ignored. */
    void dropConnection() {
        ServerConnection c = connection;
        connection = null;
        if (c != null) {
            c.disconnect();
        }
    }

    // ---------- game actions (the server decides what happens) ----------

    public void placeBet(int ante, int pairPlus) {
        sendAndWait(Protocol.bet(ante, pairPlus));
    }

    public void play() {
        sendAndWait(Protocol.PLAY);
    }

    public void fold() {
        sendAndWait(Protocol.FOLD);
    }

    public void newRound() {
        sendAndWait(Protocol.NEW_ROUND);
        navigator.show(Screen.GAME);
    }

    private void sendAndWait(String line) {
        if (connection == null || !state.connected || state.connectionLost) {
            return;
        }
        state.waiting = true;
        state.errorText = "";
        connection.send(line);
        state.changed();
    }

    /** Raw send, used for JOIN. */
    void send(String line) {
        if (connection != null) {
            connection.send(line);
        }
    }

    /** Called when the window closes. */
    public void shutdown() {
        if (connection != null && state.connected) {
            connection.send(Protocol.QUIT);
        }
        dropConnection();
    }
}
