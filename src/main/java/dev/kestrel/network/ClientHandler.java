package dev.kestrel.network;

import dev.kestrel.command.CommandRegistry;
import dev.kestrel.protocol.InlineParser;
import dev.kestrel.protocol.ProtocolException;
import dev.kestrel.protocol.Reply;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Serves one connected client, from connect to disconnect.
 *
 * <p>Loop: read a line, turn it into words, run the command, write the reply. Each client gets
 * its own virtual thread, so blocking on {@code readLine()} here is fine: a virtual thread that
 * waits costs almost nothing, and thousands of them can wait at once.
 */
public final class ClientHandler implements Runnable {

    private final Socket socket;
    private final CommandRegistry commands;

    public ClientHandler(Socket socket, CommandRegistry commands) {
        this.socket = socket;
        this.commands = commands;
    }

    @Override
    public void run() {
        try (socket;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = new BufferedOutputStream(socket.getOutputStream())) {

            String line;
            while ((line = in.readLine()) != null) {
                List<String> words;
                try {
                    words = InlineParser.parse(line);
                } catch (ProtocolException e) {
                    send(out, Reply.error("ERR Protocol error: " + e.getMessage()));
                    continue;
                }
                if (words.isEmpty()) {
                    continue; // blank line: nothing to do
                }

                if (words.getFirst().toUpperCase(Locale.ROOT).equals("QUIT")) {
                    send(out, Reply.OK);
                    return; // try-with-resources closes the socket
                }

                send(out, commands.execute(words));
            }
        } catch (IOException e) {
            // The client went away (closed the window, network dropped). Nothing to clean up
            // beyond what try-with-resources already closes.
        }
    }

    private static void send(OutputStream out, Reply reply) throws IOException {
        out.write(reply.encode());
        out.flush();
    }
}
