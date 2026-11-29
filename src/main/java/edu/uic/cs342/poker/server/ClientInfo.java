package edu.uic.cs342.poker.server;

/** A read-only copy of one client's details, safe to hand to the UI thread. */
public record ClientInfo(int id, String name, String address, int winnings, String phase) {

    @Override
    public String toString() {
        String money = winnings < 0 ? "-$" + (-winnings) : "$" + winnings;
        return "#" + id + "  " + name + "   " + address + "   winnings " + money + "   " + phase;
    }
}
