package dev.kestrel.command;

import dev.kestrel.protocol.Reply;
import dev.kestrel.store.DataStore;

import java.util.List;

/**
 * {@code SET key value}: stores a value, replacing any old one.
 *
 * <p>Stage 3 adds the options real Redis has: {@code EX seconds}, {@code PX ms}, {@code NX}, {@code XX}.
 */
public final class SetCommand implements Command {

    private final DataStore store;

    public SetCommand(DataStore store) {
        this.store = store;
    }

    @Override
    public String name() {
        return "SET";
    }

    @Override
    public int arity() {
        return 3;
    }

    @Override
    public Reply execute(List<String> args) {
        store.set(args.get(0), args.get(1));
        return Reply.OK;
    }
}
