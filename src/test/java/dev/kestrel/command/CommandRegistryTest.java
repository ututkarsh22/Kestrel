package dev.kestrel.command;

import dev.kestrel.protocol.Reply;
import dev.kestrel.store.DataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandRegistryTest {

    private CommandRegistry registry;

    @BeforeEach
    void setUp() {
        registry = CommandRegistry.withDefaults(new DataStore());
    }

    private Reply run(String... words) {
        return registry.execute(List.of(words));
    }

    @Test
    void ping() {
        assertEquals(Reply.PONG, run("PING"));
        assertEquals(Reply.bulk("hello"), run("PING", "hello"));
    }

    @Test
    void commandNamesIgnoreCase() {
        assertEquals(Reply.PONG, run("ping"));
        assertEquals(Reply.PONG, run("PiNg"));
    }

    @Test
    void echo() {
        assertEquals(Reply.bulk("hi there"), run("ECHO", "hi there"));
    }

    @Test
    void setThenGet() {
        assertEquals(Reply.OK, run("SET", "name", "Ankit"));
        assertEquals(Reply.bulk("Ankit"), run("GET", "name"));
    }

    @Test
    void setOverwrites() {
        run("SET", "name", "old");
        run("SET", "name", "new");
        assertEquals(Reply.bulk("new"), run("GET", "name"));
    }

    @Test
    void getMissingKeyIsNull() {
        assertEquals(Reply.NULL, run("GET", "nope"));
    }

    @Test
    void keysAreCaseSensitive() {
        run("SET", "Name", "x");
        assertEquals(Reply.NULL, run("GET", "name"));
    }

    @Test
    void delCountsOnlyKeysThatExisted() {
        run("SET", "a", "1");
        run("SET", "b", "2");
        assertEquals(Reply.integer(2), run("DEL", "a", "b", "c"));
        assertEquals(Reply.NULL, run("GET", "a"));
        assertEquals(Reply.integer(0), run("DEL", "a"));
    }

    @Test
    void existsCountsRepeatedKeys() {
        run("SET", "a", "1");
        assertEquals(Reply.integer(1), run("EXISTS", "a", "missing"));
        assertEquals(Reply.integer(2), run("EXISTS", "a", "a"));
    }

    @Test
    void unknownCommand() {
        assertEquals(Reply.error("ERR unknown command 'FLY'"), run("FLY", "away"));
    }

    @Test
    void wrongNumberOfArguments() {
        assertEquals(Reply.error("ERR wrong number of arguments for 'get' command"), run("GET"));
        assertEquals(Reply.error("ERR wrong number of arguments for 'set' command"), run("SET", "k"));
        assertEquals(Reply.error("ERR wrong number of arguments for 'del' command"), run("DEL"));
        assertEquals(Reply.error("ERR wrong number of arguments for 'ping' command"), run("PING", "a", "b"));
    }
}
