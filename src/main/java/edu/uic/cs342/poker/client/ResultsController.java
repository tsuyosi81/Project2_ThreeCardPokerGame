package edu.uic.cs342.poker.client;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;

/** Results screen. Every number on it comes from the server's RESULT message. */
public class ResultsController {
    private final ClientContext context;

    @FXML private Label playerLabel;
    @FXML private Label connectionPill;
    @FXML private HBox lostBanner;
    @FXML private Label lostText;
    @FXML private HBox banner;
    @FXML private Label bannerTag;
    @FXML private Label bannerText;
    @FXML private HBox playerCards;
    @FXML private Label playerHand;
    @FXML private HBox dealerCards;
    @FXML private Label dealerHand;
    @FXML private GridPane payoutTable;
    @FXML private Label winningsLabel;
    @FXML private Button newRoundButton;
    @FXML private Button disconnectButton;

    public ResultsController(ClientContext context) {
        this.context = context;
    }

    @FXML
    private void initialize() {
        fillResult();
        context.state().addListener(this::refreshConnection);
        refreshConnection();
        Platform.runLater(() -> newRoundButton.requestFocus());
    }

    @FXML
    private void handleNewRound() {
        context.newRound();
    }

    @FXML
    private void handleDisconnect() {
        context.leave();
    }

    @FXML
    private void handleReconnect() {
        context.reconnect();
    }

    private void refreshConnection() {
        ClientGameState s = context.state();
        boolean lost = s.isConnectionLost();
        playerLabel.setText("· " + s.getPlayerName() + " (#" + s.getClientId() + ")");
        GameController.setPill(connectionPill, lost, s);
        lostBanner.setVisible(lost);
        lostBanner.setManaged(lost);
        lostText.setText("Connection lost. " + s.getLostReason());
        newRoundButton.setDisable(lost);
        disconnectButton.setText(lost ? "Back to Connect" : "Disconnect");
    }

    private void fillResult() {
        ClientGameState s = context.state();
        ResultView r = s.getLastResult();
        if (r == null) {
            bannerText.setText("No result yet.");
            return;
        }
        for (String c : s.getCards()) {
            playerCards.getChildren().add(CardView.front(c));
        }
        for (String c : r.dealerCards()) {
            dealerCards.getChildren().add(CardView.front(c));
        }
        playerHand.setText(r.playerHand());
        dealerHand.setText(r.dealerHand() + (r.dealerQualified() ? " · Dealer qualifies" : " · Dealer does NOT qualify"));
        winningsLabel.setText(Money.total(r.winnings()));

        String total = Money.signed(r.roundTotal());
        switch (r.outcome()) {
            case "WIN" -> setBanner("YOU WIN", "Your " + r.playerHand() + " beats the dealer's " + r.dealerHand()
                    + ". You " + (r.roundTotal() >= 0 ? "win " : "end ") + total + " this round.", "status-ok");
            case "LOSE" -> setBanner("DEALER WINS", "The dealer's " + r.dealerHand() + " beats your " + r.playerHand()
                    + ". Round total " + total + ".", "status-err");
            case "TIE" -> setBanner("TIE", "You tie the dealer. Ante and Play are returned. Round total " + total + ".", "status-info");
            case "FOLDED" -> setBanner("FOLDED", "You folded and lost your Ante" + (s.getPairPlus() > 0 ? " and Pair Plus" : "")
                    + ". Round total " + total + ".", "status-err");
            default -> setBanner("PUSH", "The dealer did not qualify. Your Play bet is returned and your Ante stays for the next hand. Round total "
                    + total + ".", "status-info");
        }

        String[] head = {"BET", "AMOUNT", "RESULT", "PAYOUT"};
        for (int c = 0; c < head.length; c++) {
            payoutTable.add(cell(head[c], "cell-header"), c, 0);
        }
        boolean folded = r.outcome().equals("FOLDED");
        boolean noQualify = r.outcome().equals("DEALER_NOT_QUALIFIED");
        addRow(1, "Ante", "$" + s.getAnte(), noQualify ? "Stays for next hand" : describe(r.anteChange(), r.outcome()), r.anteChange());
        addRow(2, "Play", folded ? "—" : "$" + s.getAnte(), folded ? "Not placed" : (noQualify ? "Returned" : describe(r.playChange(), r.outcome())), r.playChange());
        addRow(3, "Pair Plus", s.getPairPlus() > 0 ? "$" + s.getPairPlus() : "No bet",
                s.getPairPlus() == 0 ? "—" : (r.pairPlusChange() > 0 ? r.playerHand() + " pays" : "Lost"), r.pairPlusChange());
        payoutTable.add(cell("This round", "cell-strong"), 0, 4);
        payoutTable.add(cell("", ""), 1, 4);
        payoutTable.add(cell("", ""), 2, 4);
        payoutTable.add(cell(Money.signed(r.roundTotal()), "cell-strong", colorFor(r.roundTotal())), 3, 4);
    }

    private void addRow(int row, String bet, String amount, String result, int change) {
        payoutTable.add(cell(bet, "cell-strong"), 0, row);
        payoutTable.add(cell(amount, ""), 1, row);
        payoutTable.add(cell(result, colorFor(change)), 2, row);
        payoutTable.add(cell(Money.signed(change), colorFor(change)), 3, row);
    }

    private static String describe(int change, String outcome) {
        if (change > 0) {
            return "Win 1:1";
        }
        if (change < 0) {
            return "Lost";
        }
        return outcome.equals("TIE") ? "Returned (tie)" : "—";
    }

    private static String colorFor(int change) {
        return change > 0 ? "text-ok" : (change < 0 ? "text-err" : "");
    }

    private static Label cell(String text, String... styles) {
        Label l = new Label(text);
        l.getStyleClass().add("cell");
        for (String st : styles) {
            if (!st.isEmpty()) {
                l.getStyleClass().add(st);
            }
        }
        l.setMaxWidth(Double.MAX_VALUE);
        l.setPrefWidth(200);
        return l;
    }

    private void setBanner(String tag, String text, String style) {
        bannerTag.setText(tag);
        bannerText.setText(text);
        banner.getStyleClass().removeAll("status-ok", "status-err", "status-info");
        banner.getStyleClass().add(style);
    }
}
