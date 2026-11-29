package edu.uic.cs342.poker.client;

/**
 * Events from a ServerConnection. These are called on NETWORK threads,
 * never on the JavaFX thread, so implementations must not touch the UI directly.
 */
public interface ConnectionListener {
    void onConnected();

    void onMessage(String line);

    void onConnectFailed(String reason);

    void onDisconnected(String reason);
}
