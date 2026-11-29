package edu.uic.cs342.poker.client;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;

/**
 * Game screen. Shows what the server has sent and lets the player send BET, PLAY and FOLD.
 * Buttons are only enabled when the action is allowed, and they disable again
 * while the client waits for the server's reply.
 */
public class GameController {
    private final ClientContext context;

    @FXML private Label playerLabel;
    @FXML private Label connectionPill;
    @FXML private Button disconnectButton;
    @FXML private HBox lostBanner;
    @FXML private Label lostText;
    @FXML private Button reconnectButton;
    @FXML private Button backButton;
    @FXML private Label step0;
    @FXML private Label step1;
    @FXML private Label step2;
    @FXML private HBox statusBar;
    @FXML private Label statusTag;
    @FXML private Label statusText;
    @FXML private HBox dealerCards;
    @FXML private Label dealerInfo;
    @FXML private HBox playerCards;
    @FXML private Label handNameLabel;
    @FXML private TextField anteField;
    @FXML private TextField pairPlusField;
    @FXML private Label anteHint;
    @FXML private Label pairPlusHint;
    @FXML private Label playAmount;
    @FXML private Button betButton;
    @FXML private Button playButton;
    @FXML private Button foldButton;
    @FXML private Label winningsLabel;
    @FXML private Label wagerAnte;
    @FXML private Label wagerPairPlus;
    @FXML private Label wagerPlay;
    @FXML private ListView<String> messageList;

    public GameController(ClientContext context) {
        this.context = context;
    }

    @FXML
    private void initialize() {
        onlyDigits(anteField);
        onlyDigits(pairPlusField);
        anteField.setAccessibleText("Ante, 5 to 25 dollars");
        pairPlusField.setAccessibleText("Pair Plus, optional, 5 to 25 dollars");
        anteField.textProperty().addListener((o, a, b) -> refresh());
        pairPlusField.textProperty().addListener((o, a, b) -> refresh());
        messageList.setPlaceholder(new Label("No messages yet"));
        messageList.setFocusTraversable(false);
        context.state().addListener(this::refresh);
        refresh();
    }

    // ---------- buttons ----------

    @FXML
    private void handleBet() {
        ClientGameState s = context.state();
        if (s.getPhase().equals("ROUND_OVER")) {
            context.newRound();
            return;
        }
        if (!betValid()) {
            return;
        }
        context.placeBet(read(anteField), read(pairPlusField));
    }

    @FXML
    private void handlePlay() {
        context.play();
    }

    @FXML
    private void handleFold() {
        context.fold();
    }

    @FXML
    private void handleDisconnect() {
        context.leave();
    }

    @FXML
    private void handleReconnect() {
        context.reconnect();
    }

    @FXML
    private void handleBackToConnect() {
        context.leave();
    }

    // ---------- drawing ----------

    private void refresh() {
        ClientGameState s = context.state();
        boolean lost = s.isConnectionLost();
        boolean busy = s.isWaiting() || lost;
        String phase = s.getPhase();
        boolean betting = phase.equals("BETTING");
        boolean deciding = phase.equals("DECIDING");

        playerLabel.setText("· " + s.getPlayerName() + " (#" + s.getClientId() + ")");
        setPill(connectionPill, lost, s);
        disconnectButton.setDisable(lost);
        lostBanner.setVisible(lost);
        lostBanner.setManaged(lost);
        lostText.setText("Connection lost. " + s.getLostReason() + " Your current round was not finished.");

        // steps
        int current = betting ? 0 : (deciding ? 1 : 2);
        Label[] steps = {step0, step1, step2};
        String[] names = {"Bet", "Decide", "Result"};
        for (int i = 0; i < 3; i++) {
            steps[i].setText((i < current ? "✓ " : "") + (i + 1) + " " + names[i]);
            toggle(steps[i], "step-current", i == current);
            toggle(steps[i], "step-done", i < current);
        }

        // cards
        playerCards.getChildren().clear();
        dealerCards.getChildren().clear();
        for (int i = 0; i < 3; i++) {
            if (s.getCards().size() == 3) {
                playerCards.getChildren().add(CardView.front(s.getCards().get(i)));
            } else {
                playerCards.getChildren().add(CardView.slot());
            }
            dealerCards.getChildren().add(deciding ? CardView.back() : CardView.slot());
        }
        handNameLabel.setText(s.getHandName());
        dealerInfo.setText(deciding ? "The dealer's cards stay hidden until you decide"
                : "Dealer qualifies with Queen-high or better");

        // bet fields
        if (!betting) {
            setTextIfDifferent(anteField, s.getAnte() > 0 ? String.valueOf(s.getAnte()) : "");
            setTextIfDifferent(pairPlusField, s.getPairPlus() > 0 ? String.valueOf(s.getPairPlus()) : "");
        } else if (s.isAnteCarried()) {
            setTextIfDifferent(anteField, String.valueOf(s.getAnte()));
        }
        anteField.setDisable(!betting || busy || s.isAnteCarried());
        pairPlusField.setDisable(!betting || busy);
        boolean badAnte = betting && !s.isAnteCarried() && !anteField.getText().isEmpty() && !validAnte(read(anteField));
        boolean badPP = betting && !validPairPlus(read(pairPlusField));
        toggle(anteField, "field-error", badAnte);
        toggle(pairPlusField, "field-error", badPP);
        setHint(anteHint, !betting ? "Locked" : (s.isAnteCarried() ? "Carried over from last round" : (badAnte ? "Enter $5–$25" : "$5–$25")), badAnte);
        setHint(pairPlusHint, !betting ? (s.getPairPlus() > 0 ? "Locked" : "No bet") : (badPP ? "Enter $5–$25, or leave blank" : "Optional · leave blank to skip"), badPP);
        playAmount.setText(deciding && s.getAnte() > 0 ? "$" + s.getAnte() : "—");

        // buttons
        betButton.setText(phase.equals("ROUND_OVER") ? "New Round" : "Place Bet");
        betButton.setDisable(busy || deciding || (betting && !betValid()));
        playButton.setText(deciding ? "Play $" + s.getAnte() : "Play");
        playButton.setDisable(!deciding || busy);
        foldButton.setDisable(!deciding || busy);

        // side panel (all values from the server)
        winningsLabel.setText(Money.total(s.getWinnings()));
        wagerAnte.setText(s.getAnte() > 0 && !betting ? "$" + s.getAnte() : "—");
        wagerPairPlus.setText(s.getPairPlus() > 0 && !betting ? "$" + s.getPairPlus() : "—");
        wagerPlay.setText(s.getPlay() > 0 ? "$" + s.getPlay() : (deciding ? "$" + s.getAnte() + " if you Play" : "—"));
        messageList.getItems().setAll(s.getServerMessages());
        if (!messageList.getItems().isEmpty()) {
            messageList.scrollTo(messageList.getItems().size() - 1);
        }

        // status bar
        if (lost) {
            setStatus("OFFLINE", "Not connected. Reconnect to keep playing.", "status-err");
        } else if (!s.getErrorText().isEmpty()) {
            setStatus("REJECTED", s.getErrorText() + " Nothing was charged. Fix it and try again.", "status-err");
        } else if (badAnte) {
            setStatus("ERROR", "Your Ante must be between $5 and $25. You entered $" + anteField.getText() + ".", "status-err");
        } else if (badPP) {
            setStatus("ERROR", "Pair Plus must be between $5 and $25, or left blank.", "status-err");
        } else if (s.isWaiting()) {
            setStatus("WAIT", "Waiting for the server…", "status-info");
        } else if (deciding) {
            setStatus("NEXT", "Your cards are dealt. Play (bet $" + s.getAnte() + " more) or Fold (lose your $"
                    + s.getAnte() + " Ante" + (s.getPairPlus() > 0 ? " and $" + s.getPairPlus() + " Pair Plus" : "") + ").", "status-info");
        } else if (betting) {
            String text = "Enter your Ante ($5–$25) and an optional Pair Plus bet, then press Place Bet.";
            if (s.isAnteCarried()) {
                text = "Your $" + s.getAnte() + " Ante carried over from last round. Add Pair Plus if you like, then press Place Bet.";
            }
            setStatus("NEXT", text, "status-info");
        } else {
            setStatus("NEXT", s.getStatusText(), "status-info");
        }
    }

    // ---------- helpers ----------

    private boolean betValid() {
        ClientGameState s = context.state();
        boolean anteOk = s.isAnteCarried() || validAnte(read(anteField));
        return anteOk && validPairPlus(read(pairPlusField));
    }

    // quick checks for feedback only; the server checks every bet again
    private static boolean validAnte(int a) {
        return a >= 5 && a <= 25;
    }

    private static boolean validPairPlus(int p) {
        return p == 0 || validAnte(p);
    }

    private static int read(TextField f) {
        String t = f.getText();
        return (t == null || t.isEmpty()) ? 0 : Integer.parseInt(t);
    }

    private static void onlyDigits(TextField f) {
        f.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("\\d{0,3}") ? c : null));
    }

    private static void setTextIfDifferent(TextField f, String text) {
        if (!f.getText().equals(text)) {
            f.setText(text);
        }
    }

    private void setStatus(String tag, String text, String style) {
        statusTag.setText(tag);
        statusText.setText(text);
        statusBar.getStyleClass().removeAll("status-info", "status-ok", "status-err");
        statusBar.getStyleClass().add(style);
    }

    static void setPill(Label pill, boolean lost, ClientGameState s) {
        pill.getStyleClass().removeAll("pill-ok", "pill-err", "pill-mute");
        if (lost) {
            pill.setText("\u25CF Disconnected");
            pill.getStyleClass().add("pill-err");
        } else {
            pill.setText("\u25CF Connected \u00B7 " + s.getHost() + ":" + s.getPort());
            pill.getStyleClass().add("pill-ok");
        }
    }

    private static void setHint(Label hint, String text, boolean error) {
        hint.setText(text);
        toggle(hint, "hint-error", error);
    }

    static void toggle(Node node, String styleClass, boolean on) {
        node.getStyleClass().remove(styleClass);
        if (on) {
            node.getStyleClass().add(styleClass);
        }
    }
}
