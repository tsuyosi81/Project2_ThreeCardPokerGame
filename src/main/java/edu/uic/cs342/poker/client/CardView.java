package edu.uic.cs342.poker.client;

import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Draws cards from the server's card codes, like "KH" or "10D". */
public class CardView {

    public static StackPane front(String code) {
        String rank = code.substring(0, code.length() - 1);
        char suit = code.charAt(code.length() - 1);
        Label r = new Label(rank);
        r.getStyleClass().add("card-rank");
        Label s = new Label(symbol(suit));
        s.getStyleClass().add("card-suit");
        VBox box = new VBox(r, s);
        box.getStyleClass().add("card-face");
        StackPane pane = new StackPane(box);
        pane.getStyleClass().addAll("card", (suit == 'H' || suit == 'D') ? "card-red" : "card-black");
        pane.setAccessibleText(rank + " of " + suitName(suit));
        return pane;
    }

    public static StackPane back() {
        Label q = new Label("?");
        q.getStyleClass().add("card-back-mark");
        StackPane pane = new StackPane(q);
        pane.getStyleClass().addAll("card", "card-back");
        pane.setAccessibleText("Hidden card");
        return pane;
    }

    public static StackPane slot() {
        StackPane pane = new StackPane();
        pane.getStyleClass().addAll("card", "card-slot");
        return pane;
    }

    /** "K♥" for "KH". */
    public static String label(String code) {
        return code.substring(0, code.length() - 1) + symbol(code.charAt(code.length() - 1));
    }

    private static String symbol(char suit) {
        switch (suit) {
            case 'C': return "♣";
            case 'D': return "♦";
            case 'H': return "♥";
            default: return "♠";
        }
    }

    private static String suitName(char suit) {
        switch (suit) {
            case 'C': return "Clubs";
            case 'D': return "Diamonds";
            case 'H': return "Hearts";
            default: return "Spades";
        }
    }
}
