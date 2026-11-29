package edu.uic.cs342.poker.server;

import edu.uic.cs342.poker.logic.ThreeCardLogic;
import edu.uic.cs342.poker.model.Card;
import edu.uic.cs342.poker.model.Dealer;
import edu.uic.cs342.poker.model.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * One player's game against the dealer. Every connected client gets its own GameSession,
 * with its own Dealer and Deck, and only that client's ClientHandler thread uses it.
 * That is why players can never affect each other's games.
 */
public class GameSession {
    public static final int MIN_BET = 5;
    public static final int MAX_BET = 25;

    private final Player player;
    private final Dealer dealer;
    private SessionPhase phase = SessionPhase.BETTING;

    public GameSession(String playerName) {
        this(playerName, new Dealer());
    }

    // tests pass a dealer with a known deck
    public GameSession(String playerName, Dealer dealer) {
        this.player = new Player(playerName);
        this.dealer = dealer;
    }

    public SessionPhase getPhase() {
        return phase;
    }

    public Player getPlayer() {
        return player;
    }

    public static boolean isValidAnte(int amount) {
        return amount >= MIN_BET && amount <= MAX_BET;
    }

    /** Pair Plus is optional, so 0 means no bet. */
    public static boolean isValidPairPlus(int amount) {
        return amount == 0 || isValidAnte(amount);
    }

    /**
     * Records the bets and deals 3 cards to the player and 3 to the dealer.
     * If the Ante was carried over from last round, the carried Ante is kept and the ante argument is ignored.
     */
    public void placeBet(int ante, int pairPlus) {
        if (phase != SessionPhase.BETTING) {
            throw new IllegalStateException("Bets can only be placed at the start of a round.");
        }
        if (!player.isAnteCarried() && !isValidAnte(ante)) {
            throw new IllegalArgumentException("Ante must be between $5 and $25.");
        }
        if (!isValidPairPlus(pairPlus)) {
            throw new IllegalArgumentException("Pair Plus must be 0 (no bet) or between $5 and $25.");
        }
        if (!player.isAnteCarried()) {
            player.setAnteBet(ante);
        }
        player.setPairPlusBet(pairPlus);
        player.setHand(dealer.dealHand());
        dealer.dealOwnHand();
        phase = SessionPhase.DECIDING;
    }

    public RoundResult play() {
        checkDeciding();
        player.setPlayBet(player.getAnteBet());
        return finishRound();
    }

    public RoundResult fold() {
        checkDeciding();
        player.setFolded(true);
        return finishRound();
    }

    public void newRound() {
        if (phase != SessionPhase.ROUND_OVER) {
            throw new IllegalStateException("Finish the current round before starting a new one.");
        }
        player.clearForNewRound();
        phase = SessionPhase.BETTING;
    }

    public String getHandName() {
        return player.getHand().isEmpty() ? "" : ThreeCardLogic.handName(player.getHand());
    }

    public List<Card> getHand() {
        return new ArrayList<>(player.getHand());
    }

    private void checkDeciding() {
        if (phase != SessionPhase.DECIDING) {
            throw new IllegalStateException("You can only Play or Fold after your cards are dealt.");
        }
    }

    // works out every payout; the dealer's cards are only revealed here
    private RoundResult finishRound() {
        ArrayList<Card> dealerHand = dealer.getDealersHand();
        boolean qualified = ThreeCardLogic.dealerQualifies(dealerHand);
        String hand = ThreeCardLogic.handName(player.getHand());
        String dealerName = ThreeCardLogic.handName(dealerHand);
        int ante = player.getAnteBet();
        int pp = player.getPairPlusBet();

        RoundResult.Outcome outcome;
        int anteChange = 0;
        int playChange = 0;
        int ppChange = 0;

        if (player.isFolded()) {
            outcome = RoundResult.Outcome.FOLDED;
            anteChange = -ante;
            ppChange = -pp;
            player.setAnteCarried(false);
        } else {
            if (pp > 0) {
                int won = ThreeCardLogic.evalPPWinnings(player.getHand(), pp);
                ppChange = won > 0 ? won : -pp;
            }
            if (!qualified) {
                // Play bet comes back, Ante stays on the table for next round
                outcome = RoundResult.Outcome.DEALER_NOT_QUALIFIED;
                player.setAnteCarried(true);
            } else {
                player.setAnteCarried(false);
                int play = player.getPlayBet();
                int winner = ThreeCardLogic.compareHands(dealerHand, player.getHand());
                if (winner == ThreeCardLogic.PLAYER_WINS) {
                    outcome = RoundResult.Outcome.WIN;
                    anteChange = ante;
                    playChange = play;
                } else if (winner == ThreeCardLogic.DEALER_WINS) {
                    outcome = RoundResult.Outcome.LOSE;
                    anteChange = -ante;
                    playChange = -play;
                } else {
                    outcome = RoundResult.Outcome.TIE;
                }
            }
        }

        player.addWinnings(anteChange + playChange + ppChange);
        phase = SessionPhase.ROUND_OVER;
        return new RoundResult(outcome, hand, new ArrayList<>(dealerHand), dealerName, qualified,
                anteChange, playChange, ppChange, player.getTotalWinnings());
    }

    /** "KH", "10D", "AS" - how cards are written in protocol messages. */
    public static String cardCode(Card c) {
        return c.getRankText() + c.getSuit();
    }

    public static List<String> cardCodes(List<Card> cards) {
        List<String> codes = new ArrayList<>();
        for (Card c : cards) {
            codes.add(cardCode(c));
        }
        return codes;
    }
}
