package edu.uic.cs342.poker.client;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;

/** Start screen: Start Game goes to the Connection screen, How to Play shows the rules, Exit closes the app. */
public class StartController {
    private final ClientContext context;

    @FXML private HBox logoCards;
    @FXML private Button startButton;
    @FXML private StackPane rulesPanel;
    @FXML private Button closeRulesButton;

    public StartController(ClientContext context) {
        this.context = context;
    }

    @FXML
    private void initialize() {
        logoCards.getChildren().addAll(CardView.front("AS"), CardView.front("KH"), CardView.front("QD"));
        Platform.runLater(() -> startButton.requestFocus());
    }

    @FXML
    private void handleStart() {
        context.navigator().show(Screen.CONNECT);
    }

    @FXML
    private void handleHowToPlay() {
        rulesPanel.setManaged(true);
        rulesPanel.setVisible(true);
        closeRulesButton.requestFocus();
    }

    @FXML
    private void handleCloseRules() {
        rulesPanel.setVisible(false);
        rulesPanel.setManaged(false);
        startButton.requestFocus();
    }

    @FXML
    private void handleExit() {
        // nothing to lose yet: not connected, no game in progress
        Platform.exit();
    }
}
