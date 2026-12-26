package dev.kestrel.protocol;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InlineParserTest {

    @Test
    void splitsOnSpaces() {
        assertEquals(List.of("SET", "name", "Ankit"), InlineParser.parse("SET name Ankit"));
    }

    @Test
    void ignoresExtraSpacesAndTabs() {
        assertEquals(List.of("GET", "name"), InlineParser.parse("  GET \t  name  "));
    }

    @Test
    void blankLineGivesNoWords() {
        assertEquals(List.of(), InlineParser.parse("   "));
    }

    @Test
    void quotesKeepSpacesInsideOneWord() {
        assertEquals(List.of("SET", "greeting", "hello world"),
                InlineParser.parse("SET greeting \"hello world\""));
    }

    @Test
    void emptyQuotesGiveAnEmptyWord() {
        assertEquals(List.of("SET", "k", ""), InlineParser.parse("SET k \"\""));
    }

    @Test
    void escapesInsideQuotes() {
        assertEquals(List.of("say \"hi\"\n\\"), InlineParser.parse("\"say \\\"hi\\\"\\n\\\\\""));
    }

    @Test
    void unclosedQuoteIsAnError() {
        assertThrows(ProtocolException.class, () -> InlineParser.parse("SET k \"oops"));
    }
}
