package dev.kestrel.protocol;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReplyTest {

    private static String encoded(Reply reply) {
        return new String(reply.encode(), StandardCharsets.UTF_8);
    }

    @Test
    void simpleString() {
        assertEquals("+OK\r\n", encoded(Reply.OK));
    }

    @Test
    void error() {
        assertEquals("-ERR boom\r\n", encoded(Reply.error("ERR boom")));
    }

    @Test
    void integer() {
        assertEquals(":42\r\n", encoded(Reply.integer(42)));
    }

    @Test
    void bulkString() {
        assertEquals("$5\r\nAnkit\r\n", encoded(Reply.bulk("Ankit")));
    }

    @Test
    void emptyBulkString() {
        assertEquals("$0\r\n\r\n", encoded(Reply.bulk("")));
    }

    @Test
    void bulkStringLengthCountsBytesNotCharacters() {
        // "₹100" is 4 characters but 6 bytes in UTF-8 (₹ takes 3 bytes).
        assertEquals("$6\r\n₹100\r\n", encoded(Reply.bulk("₹100")));
    }

    @Test
    void nullBulkString() {
        assertEquals("$-1\r\n", encoded(Reply.bulk(null)));
    }
}
