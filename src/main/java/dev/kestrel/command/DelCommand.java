package dev.kestrel.command;

import dev.kestrel.protocol.Reply;
import dev.kestrel.store.DataStore;

import java.util.List;

/** {@code DEL key [key ...]}: deletes keys and returns how many actually existed. */
public final class DelCommand implements Command {

    private final DataStore store;

    public DelCommand(DataStore store) {
        this.store = store;
    }

    @Override
    public String name() {
        return "DEL";
    }

    @Override
    public int arity() {
        return -2;
    }

    @Override
    public Reply execute(List<String> args) {
        long deleted = args.stream().filter(store::delete).count();
        return Reply.integer(deleted);
    }
}
