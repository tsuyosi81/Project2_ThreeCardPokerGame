package edu.uic.cs342.poker.server;

import edu.uic.cs342.poker.model.Card;
import edu.uic.cs342.poker.model.Dealer;
import edu.uic.cs342.poker.model.Deck;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameSessionTest {

    /** First 3 cards go to the player, the next 3 to the dealer. */
    private static GameSession sessionWith(Card... first6) {
        List<Card> top = Arrays.asList(first6);
        Deck deck = new Deck(new Random(0));
        deck.clear();
        deck.addAll(top);
        for (char s : new char[]{'C', 'D', 'H', 'S'}) {
            for (int v = 2; v <= 14; v++) {
                if (!top.contains(new Card(s, v))) {
                    deck.add(new Card(s, v));
                }
            }
        }
        return new GameSession("Alex", new Dealer(deck));
    }

    private static Card c(char s, int v) {
        return new Card(s, v);
    }

    @Test
    void betDealsThreeCardsAndMovesToDeciding() {
        GameSession g = new GameSession("Alex");
        g.placeBet(10, 5);
        assertEquals(3, g.getHand().size());
        assertEquals(SessionPhase.DECIDING, g.getPhase());
    }

    @Test
    void invalidBetsAreRejected() {
        GameSession g = new GameSession("Alex");
        assertThrows(IllegalArgumentException.class, () -> g.placeBet(40, 0));
        assertThrows(IllegalArgumentException.class, () -> g.placeBet(10, 3));
        assertEquals(SessionPhase.BETTING, g.getPhase());
    }

    @Test
    void actionsInTheWrongPhaseAreRejected() {
        GameSession g = new GameSession("Alex");
        assertThrows(IllegalStateException.class, g::play);
        assertThrows(IllegalStateException.class, g::newRound);
        g.placeBet(10, 0);
        assertThrows(IllegalStateException.class, () -> g.placeBet(10, 0));
    }

    @Test
    void winPaysAnteAndPlay() {
        GameSession g = sessionWith(c('H', 13), c('S', 13), c('D', 4), c('C', 12), c('D', 9), c('S', 5));
        g.placeBet(10, 5);
        RoundResult r = g.play();
        assertEquals(RoundResult.Outcome.WIN, r.outcome());
        assertEquals(25, r.roundTotal());
        assertEquals(25, r.totalWinnings());
        assertEquals("Pair", r.playerHandName());
    }

    @Test
    void foldLosesAnteAndPairPlus() {
        GameSession g = sessionWith(c('H', 13), c('S', 13), c('D', 4), c('C', 12), c('D', 9), c('S', 5));
        g.placeBet(10, 5);
        RoundResult r = g.fold();
        assertEquals(RoundResult.Outcome.FOLDED, r.outcome());
        assertEquals(-15, r.totalWinnings());
    }

    @Test
    void dealerNotQualifyingCarriesTheAnte() {
        GameSession g = sessionWith(c('H', 13), c('S', 13), c('D', 4), c('S', 11), c('H', 8), c('C', 3));
        g.placeBet(10, 0);
        RoundResult r = g.play();
        assertEquals(RoundResult.Outcome.DEALER_NOT_QUALIFIED, r.outcome());
        assertFalse(r.dealerQualified());
        assertEquals(0, r.totalWinnings());
        g.newRound();
        assertTrue(g.getPlayer().isAnteCarried());
        g.placeBet(25, 0);                          // carried Ante can't be changed
        assertEquals(10, g.getPlayer().getAnteBet());
    }

    @Test
    void twoSessionsDoNotShareCards() {
        GameSession a = new GameSession("A");
        GameSession b = new GameSession("B");
        for (int i = 0; i < 5; i++) {
            a.placeBet(5, 0);
            b.placeBet(5, 0);
            a.fold();
            b.fold();
            a.newRound();
            b.newRound();
        }
        assertEquals(-25, a.getPlayer().getTotalWinnings());
        assertEquals(-25, b.getPlayer().getTotalWinnings());
        assertNotEquals(a, b);
    }

    @Test
    void cardCodes() {
        assertEquals("KH", GameSession.cardCode(c('H', 13)));
        assertEquals("10D", GameSession.cardCode(c('D', 10)));
    }
}
