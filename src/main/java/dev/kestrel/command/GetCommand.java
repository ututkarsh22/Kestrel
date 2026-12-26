package dev.kestrel.command;

import dev.kestrel.protocol.Reply;
import dev.kestrel.store.DataStore;

import java.util.List;

/** {@code GET key}: returns the value, or null if the key doesn't exist. */
public final class GetCommand implements Command {

    private final DataStore store;

    public GetCommand(DataStore store) {
        this.store = store;
    }

    @Override
    public String name() {
        return "GET";
    }

    @Override
    public int arity() {
        return 2;
    }

    @Override
    public Reply execute(List<String> args) {
        return Reply.bulk(store.get(args.getFirst()));
    }
}
