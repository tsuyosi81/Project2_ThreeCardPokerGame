package edu.uic.cs342.poker.server;

import edu.uic.cs342.poker.protocol.Protocol;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Server window. The networking threads call the ServerEvents methods;
 * each one hands its work to the JavaFX thread with Platform.runLater.
 */
public class ServerController implements ServerEvents {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    @FXML private TextField portField;
    @FXML private Button startButton;
    @FXML private Button stopButton;
    @FXML private Label statusLabel;
    @FXML private Label portLabel;
    @FXML private Label clientCountLabel;
    @FXML private ListView<ClientInfo> clientList;
    @FXML private ListView<String> logList;
    @FXML private Label portError;

    private PokerServer server;

    @FXML
    private void initialize() {
        portField.setText(String.valueOf(Protocol.DEFAULT_PORT));
        portField.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("\\d{0,5}") ? c : null));
        portField.textProperty().addListener((obs, a, b) -> updateButtons());
        clientList.setPlaceholder(new Label("No clients connected"));
        logList.setPlaceholder(new Label("Server log is empty"));

        // color each log line by its type
        logList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().removeAll("log-server", "log-connection", "log-game", "log-error");
                if (empty || item == null) {
                    setText(null);
                    return;
                }
                setText(item);
                if (item.contains(" ERROR ")) {
                    getStyleClass().add("log-error");
                } else if (item.contains(" GAME ")) {
                    getStyleClass().add("log-game");
                } else if (item.contains(" CONNECTION ")) {
                    getStyleClass().add("log-connection");
                } else {
                    getStyleClass().add("log-server");
                }
            }
        });
        showStopped("Stopped");
    }

    @FXML
    private void handleStart() {
        int port = readPort();
        if (port < 0) {
            return;
        }
        startButton.setDisable(true);
        portField.setDisable(true);
        statusLabel.setText("Starting…");
        server = new PokerServer(port, this);
        server.start();   // the accept loop runs on its own thread
    }

    @FXML
    private void handleStop() {
        stopButton.setDisable(true);
        statusLabel.setText("Stopping…");
        PokerServer s = server;
        // closing sockets can take a moment, so do it off the JavaFX thread
        Thread t = new Thread(() -> {
            if (s != null) {
                s.stop();
            }
        }, "stop-thread");
        t.setDaemon(true);
        t.start();
    }

    /** Called when the window closes. */
    public void shutdown() {
        if (server != null) {
            server.stop();
        }
    }

    // ---------- ServerEvents (called from worker threads) ----------

    @Override
    public void onLog(LogType type, String text) {
        String line = LocalTime.now().format(TIME) + "  " + type + "  " + text;
        Platform.runLater(() -> {
            logList.getItems().add(line);
            logList.scrollTo(logList.getItems().size() - 1);
        });
    }

    @Override
    public void onClientsChanged(List<ClientInfo> clients) {
        Platform.runLater(() -> {
            clientList.getItems().setAll(clients);
            clientCountLabel.setText(String.valueOf(clients.size()));
        });
    }

    @Override
    public void onServerStarted(int port) {
        Platform.runLater(() -> {
            statusLabel.setText("Running");
            setStatusStyle("status-running");
            portLabel.setText(String.valueOf(port));
            startButton.setDisable(true);
            stopButton.setDisable(false);
            portField.setDisable(true);
            portError.setText("");
        });
    }

    @Override
    public void onServerStopped(String reason) {
        Platform.runLater(() -> {
            showStopped("Stopped");
            if (!reason.equals("Server stopped.")) {
                portError.setText(reason);
            }
        });
    }

    // ---------- helpers ----------

    private void showStopped(String text) {
        statusLabel.setText(text);
        setStatusStyle("status-stopped");
        portLabel.setText("—");
        clientCountLabel.setText("0");
        clientList.getItems().clear();
        portField.setDisable(false);
        stopButton.setDisable(true);
        updateButtons();
    }

    private void updateButtons() {
        boolean running = server != null && server.isRunning();
        startButton.setDisable(running || readPortQuietly() < 0);
    }

    private int readPort() {
        int port = readPortQuietly();
        if (port < 0) {
            portError.setText("Enter a port between 1024 and 65535.");
        }
        return port;
    }

    private int readPortQuietly() {
        try {
            int p = Integer.parseInt(portField.getText());
            return (p >= 1024 && p <= 65535) ? p : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void setStatusStyle(String style) {
        statusLabel.getStyleClass().removeAll("status-running", "status-stopped");
        statusLabel.getStyleClass().add(style);
    }
}
