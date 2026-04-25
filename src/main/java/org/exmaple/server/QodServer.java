package org.exmaple.server;

import com.google.gson.Gson;
import org.exmaple.model.Quote;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class QodServer implements Runnable {
    private static final int PORT = 8081;
    private static final Gson GSON = new Gson();

    private final List<Quote> staticQuotes = List.of(
            new Quote("Do one thing every day that scares you.", "Eleanor Roosevelt"),
            new Quote("Stay hungry, stay foolish.", "Steve Jobs"),
            new Quote("Simplicity is the soul of efficiency.", "Austin Freeman"),
            new Quote("Action is the foundational key to all success.", "Pablo Picasso")
    );

    public static void main(String[] args) {
        new QodServer().run();
    }

    @Override
    public void run() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("QodServer listening on http://localhost:" + PORT);
            while (true) {
                Socket client = serverSocket.accept();
                new Thread(() -> handleClient(client)).start();
            }
        } catch (IOException e) {
            throw new RuntimeException("Unable to start QodServer", e);
        }
    }

    private void handleClient(Socket client) {
        try (client;
             InputStream in = client.getInputStream();
             OutputStream out = client.getOutputStream()) {

            String requestLine = readLine(in);
            if (requestLine == null || requestLine.isBlank()) {
                return;
            }

            // Consume headers up to the blank line.
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                // no-op
            }

            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "";
            String path = parts.length > 1 ? parts[1] : "";

            if ("GET".equals(method) && "/qod".equals(path)) {
                sendQodResponse(out);
            } else {
                sendResponse(out, "404 Not Found", "text/plain; charset=UTF-8", "Not found");
            }
        } catch (IOException ignored) {
            // Ignore broken connections from clients.
        }
    }

    private void sendQodResponse(OutputStream out) throws IOException {
        Quote selectedQuote = staticQuotes.get(ThreadLocalRandom.current().nextInt(staticQuotes.size()));
        String jsonBody = GSON.toJson(new QodResponse(selectedQuote.getText(), selectedQuote.getAuthor()));
        sendResponse(out, "200 OK", "application/json; charset=UTF-8", jsonBody);
    }

    private void sendResponse(OutputStream out, String status, String contentType, String body) throws IOException {
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 " + status + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Connection: close\r\n"
                + "\r\n";

        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(bodyBytes);
        out.flush();
    }

    private String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                buffer.write(b);
            }
        }

        if (b == -1 && buffer.size() == 0) {
            return null;
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private record QodResponse(String quote, String author) {
    }
}


