package dev.kestrel.command;

import dev.kestrel.protocol.Reply;
import dev.kestrel.store.DataStore;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Looks up a command by name, checks its number of arguments, and runs it.
 *
 * <p>The map is filled once at startup and only read afterwards, so a plain {@link HashMap}
 * is safe to share between client threads.
 */
public final class CommandRegistry {

    private final Map<String, Command> commands = new HashMap<>();

    /** A registry with every built-in command, working on {@code store}. */
    public static CommandRegistry withDefaults(DataStore store) {
        CommandRegistry registry = new CommandRegistry();
        registry.register(new PingCommand());
        registry.register(new EchoCommand());
        registry.register(new SetCommand(store));
        registry.register(new GetCommand(store));
        registry.register(new DelCommand(store));
        registry.register(new ExistsCommand(store));
        return registry;
    }

    public void register(Command command) {
        commands.put(command.name(), command);
    }

    /**
     * Runs one request.
     *
     * @param words the command name followed by its arguments, e.g. {@code [SET, name, Ankit]}
     */
    public Reply execute(List<String> words) {
        if (words.isEmpty()) {
            return Reply.error("ERR empty command");
        }

        String name = words.getFirst();
        Command command = commands.get(name.toUpperCase(Locale.ROOT));
        if (command == null) {
            return Reply.error("ERR unknown command '" + name + "'");
        }

        int arity = command.arity();
        boolean wrongCount = arity > 0 ? words.size() != arity : words.size() < -arity;
        if (wrongCount) {
            return Reply.error("ERR wrong number of arguments for '"
                    + command.name().toLowerCase(Locale.ROOT) + "' command");
        }

        try {
            return command.execute(words.subList(1, words.size()));
        } catch (RuntimeException e) {
            // A bug in one command must never crash the client's connection or the server.
            return Reply.error("ERR " + e.getMessage());
        }
    }
}
