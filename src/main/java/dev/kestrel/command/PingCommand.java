package dev.kestrel.command;

import dev.kestrel.protocol.Reply;

import java.util.List;

/** {@code PING [message]}: replies PONG, or echoes the message. Used to check the server is alive. */
public final class PingCommand implements Command {

    @Override
    public String name() {
        return "PING";
    }

    @Override
    public int arity() {
        return -1;
    }

    @Override
    public Reply execute(List<String> args) {
        return switch (args.size()) {
            case 0 -> Reply.PONG;
            case 1 -> Reply.bulk(args.getFirst());
            default -> Reply.error("ERR wrong number of arguments for 'ping' command");
        };
    }
}
