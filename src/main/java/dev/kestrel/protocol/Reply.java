package dev.kestrel.protocol;

import java.nio.charset.StandardCharsets;

/**
 * A reply the server sends back to a client, in RESP (REdis Serialization Protocol) format.
 *
 * <p>RESP marks each reply's type with its first byte and ends each line with {@code \r\n}:
 * <pre>
 *   +OK\r\n              simple string   (short status messages)
 *   -ERR message\r\n     error
 *   :42\r\n              integer
 *   $5\r\nAnkit\r\n      bulk string     (length in BYTES, then the data)
 *   $-1\r\n              null            ("this key does not exist")
 * </pre>
 *
 * <p>Using a {@code sealed} interface means these five records are the only reply types that
 * can exist, so the compiler can check that code handling replies covers every case.
 */
public sealed interface Reply {

    Reply OK = new SimpleString("OK");
    Reply PONG = new SimpleString("PONG");
    Reply NULL = new NullBulkString();

    /** The exact bytes to write to the socket. */
    byte[] encode();

    record SimpleString(String value) implements Reply {
        @Override
        public byte[] encode() {
            return ascii("+" + value + "\r\n");
        }
    }

    record ErrorReply(String message) implements Reply {
        @Override
        public byte[] encode() {
            return ascii("-" + message + "\r\n");
        }
    }

    record IntegerReply(long value) implements Reply {
        @Override
        public byte[] encode() {
            return ascii(":" + value + "\r\n");
        }
    }

    record BulkString(String value) implements Reply {
        @Override
        public byte[] encode() {
            // The length prefix counts bytes, not characters: "₹" is 1 char but 3 bytes in UTF-8.
            byte[] payload = value.getBytes(StandardCharsets.UTF_8);
            byte[] header = ascii("$" + payload.length + "\r\n");
            byte[] out = new byte[header.length + payload.length + 2];
            System.arraycopy(header, 0, out, 0, header.length);
            System.arraycopy(payload, 0, out, header.length, payload.length);
            out[out.length - 2] = '\r';
            out[out.length - 1] = '\n';
            return out;
        }
    }

    record NullBulkString() implements Reply {
        @Override
        public byte[] encode() {
            return ascii("$-1\r\n");
        }
    }

    static Reply error(String message) {
        return new ErrorReply(message);
    }

    static Reply integer(long value) {
        return new IntegerReply(value);
    }

    static Reply bulk(String value) {
        return value == null ? NULL : new BulkString(value);
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }
}
