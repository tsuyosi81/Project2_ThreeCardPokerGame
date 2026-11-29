package edu.uic.cs342.poker.server;

/** Kinds of lines in the server log, so the UI can color them. */
public enum LogType {
    SERVER,      // started, stopped
    CONNECTION,  // connect, disconnect
    GAME,        // bets, results
    ERROR        // network and protocol errors
}
