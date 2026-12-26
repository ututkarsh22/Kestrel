package dev.kestrel.store;

import java.util.concurrent.ConcurrentHashMap;

/**
 * The storage engine: where every key and value lives, in memory.
 *
 * <p>Many clients are served at the same time, each on its own thread, so the map must be
 * safe to use from many threads at once. {@link ConcurrentHashMap} gives us that without
 * one big lock: threads working on different keys don't block each other.
 *
 * <p>Stage 1 stores only strings. Later stages add expiry (TTL) and other data types
 * (lists, sets, sorted sets), and this class grows to handle them.
 */
public final class DataStore {

    private final ConcurrentHashMap<String, String> data = new ConcurrentHashMap<>();

    /** Returns the value stored at {@code key}, or {@code null} if there is none. */
    public String get(String key) {
        return data.get(key);
    }

    /** Stores {@code value} at {@code key}, replacing any value that was there. */
    public void set(String key, String value) {
        data.put(key, value);
    }

    /** Removes {@code key}. Returns {@code true} if it existed. */
    public boolean delete(String key) {
        return data.remove(key) != null;
    }

    /** Returns {@code true} if {@code key} exists. */
    public boolean exists(String key) {
        return data.containsKey(key);
    }

    /** Number of keys currently stored. */
    public int size() {
        return data.size();
    }
}
