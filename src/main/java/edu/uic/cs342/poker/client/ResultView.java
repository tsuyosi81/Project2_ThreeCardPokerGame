package edu.uic.cs342.poker.client;

import java.util.List;

/** The round result exactly as the server sent it. The client never calculates these numbers. */
public record ResultView(String outcome, String playerHand, List<String> dealerCards, String dealerHand,
                         boolean dealerQualified, int anteChange, int playChange, int pairPlusChange,
                         int roundTotal, int winnings) {
}
