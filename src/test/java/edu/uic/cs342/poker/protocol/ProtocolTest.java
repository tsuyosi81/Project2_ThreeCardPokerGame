package edu.uic.cs342.poker.protocol;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtocolTest {

    @Test
    void parseSplitsTypeAndFields() {
        Message m = Protocol.parse("bet|10|5");
        assertEquals("BET", m.type());
        assertEquals(10, m.intField(0));
        assertEquals(5, m.intField(1));
    }

    @Test
    void badInputIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Protocol.parse("   "));
        assertThrows(IllegalArgumentException.class, () -> Protocol.parse("BET|ten|5").intField(0));
        assertThrows(IllegalArgumentException.class, () -> Protocol.parse("BET").field(0));
    }

    @Test
    void messagesAreBuiltInTheDocumentedFormat() {
        assertEquals("JOIN|Alex", Protocol.join("Alex"));
        assertEquals("BET|10|0", Protocol.bet(10, 0));
        assertEquals("WELCOME|101|Alex", Protocol.welcome(101, "Alex"));
        assertEquals("CARDS|KH,KS,4D|Pair", Protocol.cards(List.of("KH", "KS", "4D"), "Pair"));
        assertEquals("STATE|BETTING|0|0|0|0|false|Hi", Protocol.state("BETTING", 0, 0, 0, 0, false, "Hi"));
    }

    @Test
    void namesAndTextAreKeptSafe() {
        assertTrue(Protocol.isValidName("Alex99"));
        assertFalse(Protocol.isValidName("Al|ex"));
        assertFalse(Protocol.isValidName(""));
        assertEquals("a/b c", Protocol.clean("a|b\nc"));
    }
}
