package dev.kestrel;

import dev.kestrel.command.CommandRegistry;
import dev.kestrel.store.DataStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Starts a real server on a free port and talks to it over TCP, like a real client would. */
class KestrelServerTest {

    private KestrelServer server;
    private Thread serverThread;

    @BeforeEach
    void start() throws IOException {
        server = new KestrelServer(0, CommandRegistry.withDefaults(new DataStore()));
        serverThread = Thread.ofPlatform().start(() -> {
            try {
                server.serve();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
    }

    @AfterEach
    void stop() throws Exception {
        server.close();
        serverThread.join(5_000);
    }

    @Test
    void basicCommandsOverTcp() throws IOException {
        try (Client c = new Client(server.port())) {
            assertEquals("+PONG\r\n", c.send("PING"));
            assertEquals("+OK\r\n", c.send("SET name Ankit"));
            assertEquals("$5\r\nAnkit\r\n", c.send("GET name"));
            assertEquals(":1\r\n", c.send("EXISTS name"));
            assertEquals(":1\r\n", c.send("DEL name"));
            assertEquals("$-1\r\n", c.send("GET name"));
            assertEquals("-ERR unknown command 'NOPE'\r\n", c.send("NOPE"));
        }
    }

    @Test
    void quotedValuesWithSpaces() throws IOException {
        try (Client c = new Client(server.port())) {
            c.send("SET greeting \"hello world\"");
            assertEquals("$11\r\nhello world\r\n", c.send("GET greeting"));
        }
    }

    @Test
    void badRequestKeepsConnectionOpen() throws IOException {
        try (Client c = new Client(server.port())) {
            assertEquals("-ERR Protocol error: unbalanced quotes in request\r\n", c.send("SET k \"oops"));
            assertEquals("+PONG\r\n", c.send("PING"));
        }
    }

    @Test
    void quitClosesTheConnection() throws IOException {
        try (Client c = new Client(server.port())) {
            assertEquals("+OK\r\n", c.send("QUIT"));
            assertNull(c.in.readLine(), "server should have closed the connection");
        }
    }

    @Test
    void clientsShareTheSameData() throws IOException {
        try (Client writer = new Client(server.port()); Client reader = new Client(server.port())) {
            writer.send("SET shared yes");
            assertEquals("$3\r\nyes\r\n", reader.send("GET shared"));
        }
    }

    @Test
    void manyClientsAtOnce() throws Exception {
        int clients = 200;
        int writesEach = 50;
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> done = new ArrayList<>();
            for (int i = 0; i < clients; i++) {
                int id = i;
                done.add(pool.submit(() -> {
                    try (Client c = new Client(server.port())) {
                        for (int n = 0; n < writesEach; n++) {
                            assertEquals("+OK\r\n", c.send("SET client:" + id + ":" + n + " v" + n));
                        }
                    }
                    return null;
                }));
            }
            for (Future<?> f : done) {
                f.get(); // rethrows any assertion failure from a client thread
            }
        }

        try (Client c = new Client(server.port())) {
            assertEquals("$3\r\nv49\r\n", c.send("GET client:199:49"));
            assertEquals(":2\r\n", c.send("EXISTS client:0:0 client:123:7"));
        }
    }

    /** A minimal test client: sends one line, reads back one complete RESP reply. */
    private static final class Client implements AutoCloseable {
        final Socket socket;
        final BufferedReader in;
        final OutputStream out;

        Client(int port) throws IOException {
            socket = new Socket("localhost", port);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = socket.getOutputStream();
        }

        String send(String line) throws IOException {
            out.write((line + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
            String first = in.readLine();
            if (first.startsWith("$") && !first.equals("$-1")) {
                return first + "\r\n" + in.readLine() + "\r\n";
            }
            return first + "\r\n";
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }
}
