package edu.uic.cs342.poker.client;

import edu.uic.cs342.poker.protocol.Protocol;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.VBox;

/** Connection screen: host, port, name and Connect. */
public class ConnectController {
    private final ClientContext context;

    @FXML private TextField hostField;
    @FXML private TextField portField;
    @FXML private TextField nameField;
    @FXML private Label hostHint;
    @FXML private Label portHint;
    @FXML private Label nameHint;
    @FXML private Button connectButton;
    @FXML private Label statusLabel;
    @FXML private Label connectionPill;
    @FXML private VBox errorBox;
    @FXML private Label errorTitle;
    @FXML private Label errorText;

    public ConnectController(ClientContext context) {
        this.context = context;
    }

    @FXML
    private void initialize() {
        ClientGameState s = context.state();
        portField.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("\\d{0,5}") ? c : null));
        nameField.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("[A-Za-z0-9]{0,16}") ? c : null));
        hostField.setText(s.getHost());
        portField.setText(String.valueOf(s.getPort()));
        nameField.setText(s.getPlayerName());

        hostField.textProperty().addListener((o, a, b) -> refresh());
        portField.textProperty().addListener((o, a, b) -> refresh());
        nameField.textProperty().addListener((o, a, b) -> {
            // the player is fixing a rejected name: clear that error
            if (context.state().nameRejected) {
                context.state().nameRejected = false;
                context.state().connectError = "";
            }
            refresh();
        });
        s.addListener(this::refresh);
        refresh();
        Platform.runLater(() -> nameField.requestFocus());
    }

    @FXML
    private void handleConnect() {
        if (!fieldsValid() || context.state().isConnecting()) {
            return;
        }
        context.connect(hostField.getText().trim(), Integer.parseInt(portField.getText()), nameField.getText());
    }

    private void refresh() {
        ClientGameState s = context.state();
        boolean hostOk = !hostField.getText().isBlank();
        boolean portOk = validPort();
        boolean nameOk = Protocol.isValidName(nameField.getText());
        boolean failed = !s.getConnectError().isEmpty();

        setError(hostField, hostHint, failed && !s.isNameRejected(), "e.g. localhost or 192.168.1.20", null);
        setError(portField, portHint, (!portField.getText().isEmpty() && !portOk) || (failed && !s.isNameRejected()),
                "1024–65535", !portField.getText().isEmpty() && !portOk ? "Enter a port from 1024 to 65535" : null);
        setError(nameField, nameHint, s.isNameRejected(), "1–16 letters or numbers",
                s.isNameRejected() ? "Choose a different name" : null);

        connectButton.setDisable(!(hostOk && portOk && nameOk) || s.isConnecting());
        connectButton.setText(s.isConnecting() ? "Connecting…" : (failed ? "Try Again" : "Connect"));

        errorBox.setVisible(failed);
        errorBox.setManaged(failed);
        errorText.setText(s.getConnectError());
        errorTitle.setText(s.isNameRejected() ? "The server rejected your name." : "Could not connect.");

        if (s.isConnecting()) {
            statusLabel.setText("Connecting to " + s.getHost() + ":" + s.getPort() + "…");
        } else if (failed) {
            statusLabel.setText("Status: not connected.");
        } else {
            statusLabel.setText("Status: not connected. Enter the server details and press Connect.");
        }
        connectionPill.setText(s.isConnecting() ? "● Connecting…" : "● Not connected");
    }

    private boolean fieldsValid() {
        return !hostField.getText().isBlank() && validPort() && Protocol.isValidName(nameField.getText());
    }

    private boolean validPort() {
        try {
            int p = Integer.parseInt(portField.getText());
            return p >= 1024 && p <= 65535;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static void setError(TextField field, Label hint, boolean error, String normal, String errorHint) {
        field.getStyleClass().remove("field-error");
        hint.getStyleClass().remove("hint-error");
        hint.setText(normal);
        if (error) {
            field.getStyleClass().add("field-error");
            if (errorHint != null) {
                hint.setText(errorHint);
                hint.getStyleClass().add("hint-error");
            }
        }
    }
}
