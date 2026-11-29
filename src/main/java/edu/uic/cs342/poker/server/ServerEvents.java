package edu.uic.cs342.poker.server;

import java.util.List;

/**
 * How the networking classes report to the server window.
 * These methods are called from worker threads, so the implementation
 * (ServerController) must move the work onto the JavaFX thread with Platform.runLater.
 */
public interface ServerEvents {
    void onLog(LogType type, String text);

    void onClientsChanged(List<ClientInfo> clients);

    void onServerStarted(int port);

    void onServerStopped(String reason);
}
