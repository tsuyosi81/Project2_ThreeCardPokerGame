package edu.uic.cs342.poker.protocol;

import java.util.List;

/** One parsed protocol line: a type like "BET" plus its fields. */
public record Message(String type, List<String> fields) {

    public int size() {
        return fields.size();
    }

    public String field(int index) {
        if (index >= fields.size()) {
            throw new IllegalArgumentException(type + " is missing field " + (index + 1));
        }
        return fields.get(index);
    }

    public int intField(int index) {
        try {
            return Integer.parseInt(field(index).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(type + " field " + (index + 1) + " must be a whole number");
        }
    }
}
