package edu.uic.cs342.poker.client;

/** Formats amounts for display. */
public final class Money {
    private Money() {
    }

    /** "+$25", "−$30" or "$0" */
    public static String signed(int amount) {
        if (amount > 0) {
            return "+$" + amount;
        }
        if (amount < 0) {
            return "−$" + (-amount);
        }
        return "$0";
    }

    /** "$25" or "−$30" */
    public static String total(int amount) {
        return amount < 0 ? "−$" + (-amount) : "$" + amount;
    }
}
