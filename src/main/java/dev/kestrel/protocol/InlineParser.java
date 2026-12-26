package dev.kestrel.protocol;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits one line of text into command words, for example
 * {@code SET greeting "hello world"} becomes {@code [SET, greeting, hello world]}.
 *
 * <p>Real Redis accepts this "inline" format too (it's what you type in telnet). Words are
 * separated by spaces; double quotes group words with spaces inside, and inside quotes
 * {@code \"}, {@code \\}, {@code \n}, {@code \r} and {@code \t} are escapes.
 *
 * <p>In stage 2 we add the full RESP request format, which is what {@code redis-cli} sends.
 */
public final class InlineParser {

    private InlineParser() {
    }

    /**
     * Returns the words in {@code line}; an empty list for a blank line.
     *
     * @throws ProtocolException if a quote is never closed
     */
    public static List<String> parse(String line) {
        List<String> words = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean inWord = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (inQuotes) {
                if (c == '\\' && i + 1 < line.length()) {
                    char next = line.charAt(++i);
                    current.append(switch (next) {
                        case 'n' -> '\n';
                        case 'r' -> '\r';
                        case 't' -> '\t';
                        default -> next; // covers \" and \\
                    });
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
                inWord = true;
            } else if (Character.isWhitespace(c)) {
                if (inWord) {
                    words.add(current.toString());
                    current.setLength(0);
                    inWord = false;
                }
            } else {
                current.append(c);
                inWord = true;
            }
        }

        if (inQuotes) {
            throw new ProtocolException("unbalanced quotes in request");
        }
        if (inWord) {
            words.add(current.toString());
        }
        return words;
    }
}
