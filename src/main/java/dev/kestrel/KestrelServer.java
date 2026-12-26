package dev.kestrel;

import dev.kestrel.command.CommandRegistry;
import dev.kestrel.network.ClientHandler;
import dev.kestrel.store.DataStore;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The Kestrel server: listens on a TCP port and hands each new connection to a
 * {@link ClientHandler} running on its own virtual thread.
 *
 * <p>Run it with {@code java -jar target/kestrel.jar [port]}. The default port is 6379,
 * the same as Redis, so Redis tools find it without extra settings.
 */
public final class KestrelServer implements AutoCloseable {

    public static final int DEFAULT_PORT = 6379;
    public static final String VERSION = "0.1.0";

    private final ServerSocket serverSocket;
    private final CommandRegistry commands;
    // Virtual threads (Java 21+): cheap enough to give every client its own thread.
    private final ExecutorService clientThreads = Executors.newVirtualThreadPerTaskExecutor();
    private volatile boolean running = true;

    /**
     * Opens the port straight away, so a "port already in use" error shows up here.
     * Pass port 0 to let the operating system pick a free port (handy in tests).
     */
    public KestrelServer(int port, CommandRegistry commands) throws IOException {
        this.commands = commands;
        this.serverSocket = new ServerSocket();
        // Lets a restarted server reuse the port at once instead of waiting for the OS.
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress(port));
    }

    /** The port the server is listening on. */
    public int port() {
        return serverSocket.getLocalPort();
    }

    /** Accepts clients until {@link #close()} is called. Blocks the calling thread. */
    public void serve() throws IOException {
        while (running) {
            Socket client;
            try {
                client = serverSocket.accept();
            } catch (SocketException e) {
                if (!running) {
                    return; // close() closed the socket to stop us: a normal shutdown
                }
                throw e;
            }
            client.setTcpNoDelay(true); // send small replies immediately, don't batch them
            clientThreads.submit(new ClientHandler(client, commands));
        }
    }

    /** Stops accepting clients and disconnects everyone. */
    @Override
    public void close() throws IOException {
        running = false;
        serverSocket.close();
        clientThreads.shutdownNow();
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;

        DataStore store = new DataStore();
        KestrelServer server = new KestrelServer(port, CommandRegistry.withDefaults(store));

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                server.close();
            } catch (IOException ignored) {
                // shutting down anyway
            }
            System.out.println("Kestrel stopped.");
        }));

        System.out.printf("Kestrel %s ready on port %d (Ctrl+C to stop)%n", VERSION, server.port());
        server.serve();
    }
}
