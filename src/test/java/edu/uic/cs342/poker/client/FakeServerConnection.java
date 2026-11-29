package edu.uic.cs342.poker.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A pretend server for TestFX tests. It never opens a socket: the test decides
 * exactly which messages "arrive" and when, so results never depend on network timing.
 */
public class FakeServerConnection implements ServerConnection {
    public final List<String> sent = Collections.synchronizedList(new ArrayList<>());
    public int connectCount = 0;
    public boolean failNextConnect = false;
    public boolean disconnected = false;
    private ConnectionListener listener;

    @Override
    public void connect(String host, int port, ConnectionListener listener) {
        this.listener = listener;
        connectCount++;
        disconnected = false;
        if (failNextConnect) {
            failNextConnect = false;
            listener.onConnectFailed("Connection refused");
        } else {
            listener.onConnected();
        }
    }

    @Override
    public void send(String line) {
        sent.add(line);
    }

    @Override
    public void disconnect() {
        disconnected = true;
    }

    /** Pretend the server sent this line. */
    public void serverSends(String line) {
        listener.onMessage(line);
    }

    /** Pretend the connection dropped. */
    public void dropConnection() {
        listener.onDisconnected("The server closed the connection.");
    }

    public String lastSent() {
        synchronized (sent) {
            return sent.isEmpty() ? null : sent.get(sent.size() - 1);
        }
    }
}
