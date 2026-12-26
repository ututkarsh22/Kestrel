# Kestrel 🪶

A Redis-compatible in-memory database, built from scratch in **Java 25**.

Kestrel keeps data in RAM and serves it over TCP, so many clients can read and write
at the same time with very low latency, just like Redis.

> Status: **Stage 1 – core server** ✅

## Run it

```bash
mvn package                                   # build + run tests
java -jar target/kestrel.jar                  # start the server on port 6379
java -cp target/classes dev.kestrel.cli.KestrelCli   # in another terminal: interactive client
```

```
localhost:6379> SET name Ankit
OK
localhost:6379> GET name
"Ankit"
localhost:6379> DEL name
(integer) 1
```

## Commands

| Command | Description |
|---|---|
| `PING [message]` | Health check: replies `PONG` |
| `ECHO message` | Returns the message |
| `SET key value` | Stores a value |
| `GET key` | Returns the value, or nil |
| `DEL key [key ...]` | Deletes keys, returns how many existed |
| `EXISTS key [key ...]` | Counts keys that exist |
| `QUIT` | Closes the connection |

## How it works

```
client ──TCP──▶ KestrelServer ──▶ ClientHandler (one virtual thread per client)
                                     │  InlineParser: "SET name Ankit" → [SET, name, Ankit]
                                     ▼
                                CommandRegistry ──▶ SetCommand / GetCommand / ...
                                     │                     │
                                     ▼                     ▼
                              Reply (RESP bytes)     DataStore (ConcurrentHashMap)
```

- **Virtual threads** (Java 21+) give every client its own cheap thread, so the code stays
  simple and blocking while still handling thousands of connections.
- **Command pattern**: each command is a small class registered by name; Redis-style
  arity checks happen in one place.
- **RESP replies**: responses already use the real Redis wire format.

## Project layout

```
src/main/java/dev/kestrel/
├── KestrelServer.java     entry point, accepts connections
├── network/               ClientHandler: per-client read → run → reply loop
├── protocol/              RESP replies, request parsing
├── command/               one class per command + CommandRegistry
├── store/                 DataStore: the in-memory key-value map
└── cli/                   KestrelCli: tiny interactive client
```

## Roadmap

- [x] **1. Core server**: TCP, virtual threads, PING/ECHO/SET/GET/DEL/EXISTS
- [ ] **2. RESP requests**: full protocol, works with the official `redis-cli`
- [ ] **3. Expiry and benchmarks**: `EXPIRE`, `TTL`, `SET … EX`, `redis-benchmark` numbers
- [ ] **4. Persistence**: append-only file + snapshots, crash recovery
- [ ] **5. Data types**: lists, hashes, sets, sorted sets (custom skip list), pub/sub
- [ ] **6. Replication**: leader → followers
- [ ] **7. Web dashboard**: live keys, memory, ops/sec, clients
