package edu.uic.cs342.poker.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Accepts connections. start() runs the accept loop on its own thread, and every
 * client gets a new ClientHandler thread. Nothing here runs on the JavaFX thread.
 */
public class PokerServer implements Runnable {
    private final int port;
    private final ServerEvents events;
    private final ClientRegistry registry = new ClientRegistry();
    private final AtomicInteger nextId = new AtomicInteger(101);

    private volatile ServerSocket serverSocket;
    private volatile boolean running = false;

    public PokerServer(int port, ServerEvents events) {
        this.port = port;
        this.events = events;
    }

    public void start() {
        Thread acceptThread = new Thread(this, "accept-thread");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    @Override
    public void run() {
        String reason = "Server stopped.";
        try (ServerSocket ss = new ServerSocket(port)) {
            serverSocket = ss;
            running = true;
            events.onServerStarted(port);
            events.onLog(LogType.SERVER, "Server started. Listening on port " + port);
            while (running) {
                Socket socket = ss.accept();
                int id = nextId.getAndIncrement();
                ClientHandler handler = new ClientHandler(id, socket, registry, events);
                registry.add(handler);
                Thread t = new Thread(handler, "client-" + id);
                t.setDaemon(true);
                t.start();
                events.onClientsChanged(registry.snapshot());
            }
        } catch (IOException e) {
            if (running) {
                reason = "Server error: " + e.getMessage();
                events.onLog(LogType.ERROR, reason);
            } else if (serverSocket == null) {
                reason = "Could not start on port " + port + ": " + e.getMessage();
                events.onLog(LogType.ERROR, reason);
            }
        } finally {
            running = false;
            registry.closeAll("The server was stopped.");
            events.onLog(LogType.SERVER, "Server stopped.");
            events.onClientsChanged(List.of());
            events.onServerStopped(reason);
        }
    }

    /** Stops accepting and closes every client. Closing the ServerSocket wakes up accept(). */
    public void stop() {
        running = false;
        ServerSocket ss = serverSocket;
        if (ss != null) {
            try {
                ss.close();
            } catch (IOException ignored) {
                // already closed
            }
        }
    }

    public boolean isRunning() {
        return running;
    }

    public ClientRegistry getRegistry() {
        return registry;
    }
}
