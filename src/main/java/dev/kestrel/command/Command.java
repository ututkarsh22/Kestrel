package dev.kestrel.command;

import dev.kestrel.protocol.Reply;

import java.util.List;

/**
 * One server command, such as GET or SET (the Command design pattern).
 *
 * <p>Each command lives in its own small class, and {@link CommandRegistry} maps names to
 * them. Adding a new command means writing one class and registering it: no giant
 * if/else or switch to edit.
 */
public interface Command {

    /** The command name in upper case, e.g. {@code "GET"}. */
    String name();

    /**
     * How many words the command takes, counting its own name (the Redis convention):
     * a positive N means exactly N words, a negative -N means at least N words.
     * GET is 2 ({@code GET key}); DEL is -2 ({@code DEL key [key ...]}).
     */
    int arity();

    /**
     * Runs the command.
     *
     * @param args the words after the command name (already checked against {@link #arity()})
     */
    Reply execute(List<String> args);
}
