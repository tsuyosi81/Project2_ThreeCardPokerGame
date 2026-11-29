package edu.uic.cs342.poker.client;

import edu.uic.cs342.poker.protocol.Message;
import edu.uic.cs342.poker.protocol.Protocol;
import javafx.application.Platform;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Receives connection events on network threads and moves each one onto the
 * JavaFX thread with Platform.runLater. There it updates ClientGameState and,
 * when needed, switches screens. This class never decides who won: it only
 * copies what the server sent.
 */
public class MessageProcessor implements ConnectionListener {
    private final ClientContext context;
    private final ServerConnection connection;

    public MessageProcessor(ClientContext context, ServerConnection connection) {
        this.context = context;
        this.connection = connection;
    }

    @Override
    public void onConnected() {
        Platform.runLater(() -> {
            if (!context.isCurrent(connection)) {
                return;
            }
            ClientGameState s = context.state();
            s.connected = true;
            context.send(Protocol.join(s.playerName));
            s.changed();
        });
    }

    @Override
    public void onConnectFailed(String reason) {
        Platform.runLater(() -> {
            if (!context.isCurrent(connection)) {
                return;
            }
            ClientGameState s = context.state();
            s.connecting = false;
            s.connected = false;
            s.connectError = "Could not connect to " + s.host + ":" + s.port
                    + ". The server may be stopped, or the address or port may be wrong.";
            context.navigator().show(Screen.CONNECT);
            s.changed();
        });
    }

    @Override
    public void onDisconnected(String reason) {
        Platform.runLater(() -> {
            if (!context.isCurrent(connection)) {
                return;
            }
            ClientGameState s = context.state();
            s.connected = false;
            s.connecting = false;
            s.waiting = false;
            if (!s.joined) {
                s.connectError = "The server closed the connection before you joined.";
                context.navigator().show(Screen.CONNECT);
            } else {
                s.connectionLost = true;
                if (s.lostReason.isEmpty()) {
                    s.lostReason = reason;
                }
                s.addMessage("Connection to the server was lost.");
            }
            s.changed();
        });
    }

    @Override
    public void onMessage(String line) {
        Platform.runLater(() -> {
            if (context.isCurrent(connection)) {
                apply(line);
            }
        });
    }

    /** Applies one server message. Runs on the JavaFX thread. */
    void apply(String line) {
        ClientGameState s = context.state();
        Message m;
        try {
            m = Protocol.parse(line);
            switch (m.type()) {
                case Protocol.WELCOME -> welcome(s, m);
                case Protocol.STATE -> state(s, m);
                case Protocol.CARDS -> cards(s, m);
                case Protocol.RESULT -> result(s, m);
                case Protocol.ERROR -> error(s, m);
                case Protocol.GOODBYE -> goodbye(s, m);
                default -> s.addMessage("Unknown message from server: " + line);
            }
        } catch (IllegalArgumentException e) {
            s.addMessage("Could not read a message from the server: " + line);
        }
        s.changed();
    }

    private void welcome(ClientGameState s, Message m) {
        s.clientId = m.intField(0);
        s.playerName = m.field(1);
        s.joined = true;
        s.connecting = false;
        s.connectionLost = false;
        s.lostReason = "";
        s.connectError = "";
        s.addMessage("Welcome, " + s.playerName + ". You are player #" + s.clientId + ".");
        context.navigator().show(Screen.GAME);
    }

    private void state(ClientGameState s, Message m) {
        s.phase = m.field(0);
        s.ante = m.intField(1);
        s.pairPlus = m.intField(2);
        s.play = m.intField(3);
        s.winnings = m.intField(4);
        s.anteCarried = Boolean.parseBoolean(m.field(5));
        s.statusText = m.field(6);
        s.waiting = false;
        if (s.phase.equals("BETTING")) {
            s.cards = new ArrayList<>();
            s.handName = "";
        }
        s.addMessage(s.statusText);
    }

    private void cards(ClientGameState s, Message m) {
        s.cards = splitCards(m.field(0));
        s.handName = m.field(1);
        s.errorText = "";
        s.addMessage("Cards dealt: " + String.join(" ", pretty(s.cards)) + " (" + s.handName + ").");
    }

    private void result(ClientGameState s, Message m) {
        ResultView r = new ResultView(m.field(0), m.field(1), splitCards(m.field(2)), m.field(3),
                Boolean.parseBoolean(m.field(4)), m.intField(5), m.intField(6), m.intField(7),
                m.intField(8), m.intField(9));
        s.lastResult = r;
        s.winnings = r.winnings();
        s.waiting = false;
        s.addMessage("Result: " + r.outcome().replace('_', ' ') + " (" + Money.signed(r.roundTotal()) + ").");
        context.navigator().show(Screen.RESULTS);
    }

    private void error(ClientGameState s, Message m) {
        String code = m.field(0);
        String text = m.size() > 1 ? m.field(1) : code;
        s.waiting = false;
        s.addMessage("Error from server: " + text);
        if (!s.joined) {
            // JOIN was refused (name taken or bad name): close this attempt and stay on Connect
            s.connectError = "The server rejected your name. " + text;
            s.nameRejected = code.equals(Protocol.E_NAME_TAKEN) || code.equals(Protocol.E_BAD_NAME);
            s.connecting = false;
            s.connected = false;
            context.dropConnection();
            context.navigator().show(Screen.CONNECT);
        } else {
            s.errorText = "The server rejected that: " + text;
        }
    }

    private void goodbye(ClientGameState s, Message m) {
        String reason = m.size() > 0 ? m.field(0) : "The server closed the connection.";
        s.lostReason = reason;
        s.addMessage(reason);
    }

    static List<String> splitCards(String field) {
        if (field.isBlank()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(field.split(",")));
    }

    private static List<String> pretty(List<String> codes) {
        List<String> out = new ArrayList<>();
        for (String c : codes) {
            out.add(CardView.label(c));
        }
        return out;
    }
}
