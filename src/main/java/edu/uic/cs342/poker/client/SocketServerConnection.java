package edu.uic.cs342.poker.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * The real TCP connection.
 * - "client-network" thread: connects, then reads lines until the socket closes.
 * - "client-writer" thread: sends lines one at a time, in order.
 * The JavaFX thread only ever queues work here, so the window never freezes.
 */
public class SocketServerConnection implements ServerConnection {
    private static final int CONNECT_TIMEOUT_MS = 5000;

    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "client-writer");
        t.setDaemon(true);
        return t;
    });
    private volatile Socket socket;
    private volatile PrintWriter out;
    private volatile boolean closing = false;

    @Override
    public void connect(String host, int port, ConnectionListener listener) {
        Thread network = new Thread(() -> run(host, port, listener), "client-network");
        network.setDaemon(true);
        network.start();
    }

    private void run(String host, int port, ConnectionListener listener) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            socket = s;
            out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            listener.onConnected();

            String line;
            while ((line = in.readLine()) != null) {
                listener.onMessage(line);
            }
            if (!closing) {
                listener.onDisconnected("The server closed the connection.");
            }
        } catch (IOException e) {
            if (socket == null) {
                listener.onConnectFailed(e.getMessage());
            } else if (!closing) {
                listener.onDisconnected("The connection was lost (" + e.getMessage() + ").");
            }
        } finally {
            closeQuietly(s);
            writer.shutdown();
        }
    }

    @Override
    public void send(String line) {
        try {
            writer.execute(() -> {
                PrintWriter o = out;
                if (o != null) {
                    o.println(line);
                }
            });
        } catch (RejectedExecutionException e) {
            // connection already closed; nothing to send to
        }
    }

    @Override
    public void disconnect() {
        closing = true;
        try {
            // queued after any pending sends, so a QUIT goes out before the socket closes
            writer.execute(() -> closeQuietly(socket));
            writer.shutdown();
        } catch (RejectedExecutionException e) {
            closeQuietly(socket);
        }
    }

    private static void closeQuietly(Socket s) {
        if (s == null) {
            return;
        }
        try {
            s.close();
        } catch (IOException ignored) {
            // already closed
        }
    }
}
