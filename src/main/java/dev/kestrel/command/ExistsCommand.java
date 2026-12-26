package dev.kestrel.command;

import dev.kestrel.protocol.Reply;
import dev.kestrel.store.DataStore;

import java.util.List;

/**
 * {@code EXISTS key [key ...]}: returns how many of the keys exist.
 * Like real Redis, a key named twice is counted twice.
 */
public final class ExistsCommand implements Command {

    private final DataStore store;

    public ExistsCommand(DataStore store) {
        this.store = store;
    }

    @Override
    public String name() {
        return "EXISTS";
    }

    @Override
    public int arity() {
        return -2;
    }

    @Override
    public Reply execute(List<String> args) {
        long count = args.stream().filter(store::exists).count();
        return Reply.integer(count);
    }
}
