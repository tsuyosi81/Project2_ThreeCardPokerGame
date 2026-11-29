package edu.uic.cs342.poker.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The shared list of connected clients.
 *
 * Thread-safety: the map is a plain HashMap that is private to this class, and every method
 * that reads or changes it is synchronized on this registry. So only one thread at a time is
 * inside, and steps that must happen together (check a name is free AND claim it, copy the
 * whole list) happen inside a single method. The map is never handed out; callers get copies.
 * Network I/O (sending GOODBYE, closing sockets) is done on a copy, outside the lock.
 */
public class ClientRegistry {
    private final Map<Integer, ClientHandler> clients = new HashMap<>();

    public synchronized void add(ClientHandler handler) {
        clients.put(handler.getClientId(), handler);
    }

    public synchronized ClientHandler remove(int clientId) {
        return clients.remove(clientId);
    }

    public synchronized ClientHandler find(int clientId) {
        return clients.get(clientId);
    }

    public synchronized int count() {
        return clients.size();
    }

    /**
     * Gives a client a name, but only if no other client has it.
     * Checking and setting happen together, so two clients can't grab the same name at once.
     */
    public synchronized boolean claimName(int clientId, String name) {
        for (ClientHandler h : clients.values()) {
            if (h.getClientId() != clientId && name.equalsIgnoreCase(h.getPlayerName())) {
                return false;
            }
        }
        ClientHandler me = clients.get(clientId);
        if (me == null) {
            return false;
        }
        me.setPlayerName(name);
        return true;
    }

    /** A copy of every client's details, sorted by id. Safe to use after the lock is released. */
    public synchronized List<ClientInfo> snapshot() {
        List<ClientInfo> list = new ArrayList<>();
        for (ClientHandler h : clients.values()) {
            list.add(h.toInfo());
        }
        list.sort((a, b) -> Integer.compare(a.id(), b.id()));
        return list;
    }

    /** Sends GOODBYE to everyone and closes their sockets (used when the server stops). */
    public void closeAll(String reason) {
        List<ClientHandler> copy;
        synchronized (this) {
            copy = new ArrayList<>(clients.values());
        }
        for (ClientHandler h : copy) {
            h.disconnect(reason);
        }
    }
}
