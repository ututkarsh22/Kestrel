package dev.kestrel.command;

import dev.kestrel.protocol.Reply;

import java.util.List;

/** {@code ECHO message}: sends the message back. */
public final class EchoCommand implements Command {

    @Override
    public String name() {
        return "ECHO";
    }

    @Override
    public int arity() {
        return 2;
    }

    @Override
    public Reply execute(List<String> args) {
        return Reply.bulk(args.getFirst());
    }
}
