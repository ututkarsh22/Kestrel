package dev.kestrel.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * A tiny command-line client for trying Kestrel by hand:
 * {@code java -cp target/classes dev.kestrel.cli.KestrelCli [host] [port]}.
 *
 * <p>Type a command, see the reply. From stage 2 on you can use the official
 * {@code redis-cli} instead.
 */
public final class KestrelCli {

    public static void main(String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6379;

        try (Socket socket = new Socket(host, port);
             BufferedReader server = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = socket.getOutputStream();
             BufferedReader keyboard = new BufferedReader(
                     new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            String prompt = host + ":" + port + "> ";
            System.out.print(prompt);
            String line;
            while ((line = keyboard.readLine()) != null) {
                if (!line.isBlank()) {
                    out.write((line + "\r\n").getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    String reply = readReply(server);
                    if (reply == null) {
                        System.out.println("(connection closed)");
                        return;
                    }
                    System.out.println(reply);
                    if (line.trim().equalsIgnoreCase("quit")) {
                        return;
                    }
                }
                System.out.print(prompt);
            }
        }
    }

    /** Reads one RESP reply and formats it the way redis-cli does. */
    private static String readReply(BufferedReader in) throws IOException {
        String line = in.readLine();
        if (line == null || line.isEmpty()) {
            return line;
        }
        String body = line.substring(1);
        return switch (line.charAt(0)) {
            case '+' -> body;
            case '-' -> "(error) " + body;
            case ':' -> "(integer) " + body;
            case '$' -> body.equals("-1") ? "(nil)" : "\"" + in.readLine() + "\"";
            default -> line;
        };
    }
}
