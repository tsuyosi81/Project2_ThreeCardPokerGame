package edu.uic.cs342.poker.server;

import edu.uic.cs342.poker.model.Card;

import java.util.List;

/** Everything the server tells a player at the end of a round. Amounts: + won, - lost. */
public record RoundResult(Outcome outcome, String playerHandName, List<Card> dealerHand, String dealerHandName,
                          boolean dealerQualified, int anteChange, int playChange, int pairPlusChange,
                          int totalWinnings) {

    public enum Outcome { WIN, LOSE, TIE, FOLDED, DEALER_NOT_QUALIFIED }

    public int roundTotal() {
        return anteChange + playChange + pairPlusChange;
    }
}
