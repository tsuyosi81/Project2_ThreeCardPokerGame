package edu.uic.cs342.poker.server;

/** Where one player's round is. */
public enum SessionPhase {
    BETTING,    // waiting for BET
    DECIDING,   // cards dealt, waiting for PLAY or FOLD
    ROUND_OVER  // result sent, waiting for NEW_ROUND
}
