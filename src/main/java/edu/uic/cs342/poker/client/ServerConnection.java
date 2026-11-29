package edu.uic.cs342.poker.client;

/**
 * The client's link to the server. None of these methods may block the caller:
 * the real version does its socket work on worker threads.
 * Tests replace it with a fake so they don't need a real server.
 */
public interface ServerConnection {
    /** Starts connecting in the background. Results arrive through the listener. */
    void connect(String host, int port, ConnectionListener listener);

    /** Queues one line to be sent. Returns right away. */
    void send(String line);

    /** Sends anything still queued, then closes the connection. */
    void disconnect();
}
