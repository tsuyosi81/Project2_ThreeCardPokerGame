package edu.uic.cs342.poker.server;

import edu.uic.cs342.poker.protocol.Message;
import edu.uic.cs342.poker.protocol.Protocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Talks to one client. Each ClientHandler runs on its own worker thread:
 * it reads a line, does what it asks, and sends the reply.
 * Its GameSession is only touched by this thread.
 */
public class ClientHandler implements Runnable {
    private final int clientId;
    private final Socket socket;
    private final ClientRegistry registry;
    private final ServerEvents events;
    private final String address;

    private volatile PrintWriter out;
    private GameSession session;
    private volatile boolean closed = false;

    // read by other threads (registry snapshot), written by this thread
    private volatile String playerName = "(joining)";
    private volatile int winnings = 0;
    private volatile String phaseText = "Joining";

    public ClientHandler(int clientId, Socket socket, ClientRegistry registry, ServerEvents events) {
        this.clientId = clientId;
        this.socket = socket;
        this.registry = registry;
        this.events = events;
        this.address = socket.getInetAddress() == null ? "unknown"
                : socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
    }

    public int getClientId() {
        return clientId;
    }

    public String getPlayerName() {
        return playerName;
    }

    void setPlayerName(String name) {
        this.playerName = name;
    }

    public ClientInfo toInfo() {
        return new ClientInfo(clientId, playerName, address, winnings, phaseText);
    }

    @Override
    public void run() {
        events.onLog(LogType.CONNECTION, "Client #" + clientId + " connected from " + address);
        try {
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            String line;
            while (!closed && (line = in.readLine()) != null) {
                if (!handle(line)) {
                    break;
                }
            }
        } catch (IOException e) {
            if (!closed) {
                events.onLog(LogType.ERROR, "Client #" + clientId + " (" + playerName + ") network error: " + e.getMessage());
            }
        } finally {
            closeSocket();
            registry.remove(clientId);
            events.onLog(LogType.CONNECTION, "Client #" + clientId + " (" + playerName + ") disconnected");
            events.onClientsChanged(registry.snapshot());
        }
    }

    /** Handles one message. Returns false when the client should be disconnected. */
    private boolean handle(String line) {
        Message m;
        try {
            m = Protocol.parse(line);
        } catch (IllegalArgumentException e) {
            reject(Protocol.E_MALFORMED, e.getMessage(), line);
            return true;
        }

        try {
            if (m.type().equals(Protocol.QUIT)) {
                send(Protocol.goodbye("You left the table."));
                return false;
            }
            if (session == null && !m.type().equals(Protocol.JOIN)) {
                reject(Protocol.E_NOT_JOINED, "Send JOIN|name first.", line);
                return true;
            }
            switch (m.type()) {
                case Protocol.JOIN -> handleJoin(m, line);
                case Protocol.BET -> handleBet(m, line);
                case Protocol.PLAY -> sendResult(session.play(), "played");
                case Protocol.FOLD -> sendResult(session.fold(), "folded");
                case Protocol.NEW_ROUND -> {
                    session.newRound();
                    sendState("New round. Place your bets.");
                }
                default -> reject(Protocol.E_UNKNOWN, "Unknown command " + m.type() + ".", line);
            }
        } catch (IllegalStateException e) {
            reject(Protocol.E_WRONG_PHASE, e.getMessage(), line);
        } catch (IllegalArgumentException e) {
            reject(Protocol.E_MALFORMED, e.getMessage(), line);
        } catch (RuntimeException e) {
            // never let one bad request kill this client's thread or the server
            reject(Protocol.E_SERVER, "The server could not handle that request.", line);
        }
        return true;
    }

    private void handleJoin(Message m, String line) {
        if (session != null) {
            reject(Protocol.E_WRONG_PHASE, "You have already joined.", line);
            return;
        }
        String name = m.size() > 0 ? m.field(0).trim() : "";
        if (!Protocol.isValidName(name)) {
            reject(Protocol.E_BAD_NAME, "Names must be 1 to 16 letters or numbers.", line);
            return;
        }
        if (!registry.claimName(clientId, name)) {
            reject(Protocol.E_NAME_TAKEN, "Another player called \"" + name + "\" is already connected.", line);
            return;
        }
        session = new GameSession(name);
        send(Protocol.welcome(clientId, name));
        sendState("Welcome, " + name + ". Place your bets.");
        events.onLog(LogType.CONNECTION, "Client #" + clientId + " joined as " + name);
        events.onClientsChanged(registry.snapshot());
    }

    private void handleBet(Message m, String line) {
        if (m.size() != 2) {
            reject(Protocol.E_MALFORMED, "BET needs two numbers: the Ante and the Pair Plus (0 for none).", line);
            return;
        }
        int ante = m.intField(0);
        int pairPlus = m.intField(1);
        try {
            session.placeBet(ante, pairPlus);
        } catch (IllegalArgumentException e) {
            send(Protocol.error(Protocol.E_INVALID_BET, e.getMessage()));
            events.onLog(LogType.ERROR, playerName + " sent an invalid bet: " + line);
            return;
        }
        int realAnte = session.getPlayer().getAnteBet();
        send(Protocol.cards(GameSession.cardCodes(session.getHand()), session.getHandName()));
        sendState("Your cards are dealt. Play (bet $" + realAnte + " more) or Fold.");
        events.onLog(LogType.GAME, playerName + " bet Ante $" + realAnte + ", Pair Plus $" + pairPlus);
    }

    private void sendResult(RoundResult r, String action) {
        send(Protocol.result(r.outcome().name(), r.playerHandName(), GameSession.cardCodes(r.dealerHand()),
                r.dealerHandName(), r.dealerQualified(), r.anteChange(), r.playChange(), r.pairPlusChange(),
                r.roundTotal(), r.totalWinnings()));
        sendState("Round over. Press New Round to play again.");
        events.onLog(LogType.GAME, playerName + " " + action + " with " + r.playerHandName() + " vs dealer "
                + r.dealerHandName() + ": " + r.outcome() + " (" + signed(r.roundTotal()) + ")");
        events.onClientsChanged(registry.snapshot());
    }

    private void sendState(String text) {
        var p = session.getPlayer();
        winnings = p.getTotalWinnings();
        phaseText = session.getPhase().name();
        send(Protocol.state(session.getPhase().name(), p.getAnteBet(), p.getPairPlusBet(), p.getPlayBet(),
                p.getTotalWinnings(), p.isAnteCarried(), text));
    }

    private void reject(String code, String text, String line) {
        send(Protocol.error(code, text));
        events.onLog(LogType.ERROR, "Client #" + clientId + " (" + playerName + ") " + code + ": \""
                + Protocol.clean(line) + "\"");
    }

    /** Sends one line. synchronized because Stop (another thread) may send GOODBYE at the same time. */
    public synchronized void send(String line) {
        if (out != null) {
            out.println(line);
        }
    }

    /** Called by the server when it stops: say goodbye and close the connection. */
    public void disconnect(String reason) {
        send(Protocol.goodbye(reason));
        closeSocket();
    }

    private void closeSocket() {
        closed = true;
        try {
            socket.close();
        } catch (IOException ignored) {
            // already closed
        }
    }

    private static String signed(int amount) {
        return amount >= 0 ? "+$" + amount : "-$" + (-amount);
    }
}
