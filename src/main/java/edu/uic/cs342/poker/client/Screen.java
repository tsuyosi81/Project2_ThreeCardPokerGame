package edu.uic.cs342.poker.client;

/** The client's screens and their FXML files. */
public enum Screen {
    START("start.fxml"),
    CONNECT("connect.fxml"),
    GAME("game.fxml"),
    RESULTS("results.fxml");

    private final String fxml;

    Screen(String fxml) {
        this.fxml = fxml;
    }

    public String fxml() {
        return fxml;
    }
}
