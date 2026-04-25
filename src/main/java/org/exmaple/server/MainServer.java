package org.exmaple.server;

import org.exmaple.client.QodSocketClient;
import org.exmaple.model.Quote;
import org.exmaple.store.QuoteStore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainServer implements Runnable {
    private static final int PORT = 8080;

    private final QuoteStore quoteStore = new QuoteStore();
    private final QodSocketClient qodClient = new QodSocketClient();

    public static void main(String[] args) {
        new MainServer().run();
    }

    @Override
    public void run() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("MainServer listening on http://localhost:" + PORT + "/quotes");
            while (true) {
                Socket client = serverSocket.accept();
                new Thread(() -> handleClient(client)).start();
            }
        } catch (IOException e) {
            throw new RuntimeException("Unable to start MainServer", e);
        }
    }

    private void handleClient(Socket client) {
        try (client;
             InputStream in = client.getInputStream();
             OutputStream out = client.getOutputStream()) {

            HttpRequest request = parseRequest(in);
            if (request == null) {
                return;
            }

            if ("GET".equals(request.method()) && "/quotes".equals(request.path())) {
                Quote qod = qodClient.fetchQuoteOfTheDay();
                String page = renderQuotesPage(qod, quoteStore.getAllQuotes());
                sendResponse(out, "200 OK", "text/html; charset=UTF-8", page);
                return;
            }

            if ("POST".equals(request.method()) && "/save-quote".equals(request.path())) {
                saveQuote(request.body());
                sendRedirect(out, "/quotes");
                return;
            }

            sendResponse(out, "404 Not Found", "text/plain; charset=UTF-8", "Not found");
        } catch (IOException ignored) {
            // Ignore broken client connections.
        }
    }

    private HttpRequest parseRequest(InputStream in) throws IOException {
        String requestLine = readLine(in);
        if (requestLine == null || requestLine.isBlank()) {
            return null;
        }

        String[] requestParts = requestLine.split(" ");
        if (requestParts.length < 2) {
            return null;
        }

        String method = requestParts[0];
        String path = requestParts[1];

        Map<String, String> headers = new HashMap<>();
        String line;
        while ((line = readLine(in)) != null && !line.isEmpty()) {
            int sep = line.indexOf(':');
            if (sep > 0) {
                String name = line.substring(0, sep).trim().toLowerCase();
                String value = line.substring(sep + 1).trim();
                headers.put(name, value);
            }
        }

        String body = "";
        if ("POST".equals(method)) {
            int contentLength = parseIntSafe(headers.get("content-length"));
            if (contentLength > 0) {
                byte[] bodyBytes = readExactBytes(in, contentLength);
                body = new String(bodyBytes, StandardCharsets.UTF_8);
            }
        }

        return new HttpRequest(method, path, body);
    }

    private void saveQuote(String formBody) {
        Map<String, String> fields = parseFormData(formBody);
        String text = fields.getOrDefault("quote", "").trim();
        String author = fields.getOrDefault("author", "").trim();

        if (!text.isEmpty() && !author.isEmpty()) {
            quoteStore.addQuote(new Quote(text, author));
        }
    }

    private Map<String, String> parseFormData(String body) {
        Map<String, String> values = new HashMap<>();
        if (body == null || body.isBlank()) {
            return values;
        }

        String[] pairs = body.split("&");
        for (String pair : pairs) {
            String[] kv = pair.split("=", 2);
            String key = urlDecode(kv[0]);
            String value = kv.length > 1 ? urlDecode(kv[1]) : "";
            values.put(key, value);
        }
        return values;
    }

    private String renderQuotesPage(Quote qod, List<Quote> quotes) {
        StringBuilder items = new StringBuilder();
        for (Quote quote : quotes) {
            items.append("<li><em>\"")
                    .append(escapeHtml(quote.getText()))
                    .append("\"</em> - ")
                    .append(escapeHtml(quote.getAuthor()))
                    .append("</li>");
        }

        if (quotes.isEmpty()) {
            items.append("<li>No quotes saved yet.</li>");
        }

        return "<!doctype html>"
                + "<html><head><meta charset=\"UTF-8\"><title>Quotes Management</title></head>"
                + "<body style=\"font-family: Arial, sans-serif; max-width: 800px; margin: 40px auto;\">"
                + "<h1>Quotes Management</h1>"
                + "<section style=\"padding: 12px; border: 1px solid #ccc; margin-bottom: 24px;\">"
                + "<h2>Quote of the day</h2>"
                + "<p><strong>\"" + escapeHtml(qod.getText()) + "\"</strong></p>"
                + "<p>- " + escapeHtml(qod.getAuthor()) + "</p>"
                + "</section>"
                + "<section style=\"margin-bottom: 24px;\">"
                + "<h2>Add new quote</h2>"
                + "<form method=\"POST\" action=\"/save-quote\">"
                + "<label for=\"quote\">Quote</label><br>"
                + "<textarea id=\"quote\" name=\"quote\" rows=\"4\" cols=\"70\" required></textarea><br><br>"
                + "<label for=\"author\">Author</label><br>"
                + "<input id=\"author\" name=\"author\" type=\"text\" size=\"40\" required><br><br>"
                + "<button type=\"submit\">Save Quote</button>"
                + "</form>"
                + "</section>"
                + "<section>"
                + "<h2>Saved quotes</h2>"
                + "<ul>" + items + "</ul>"
                + "</section>"
                + "</body></html>";
    }

    private void sendRedirect(OutputStream out, String location) throws IOException {
        String response = "HTTP/1.1 302 Found\r\n"
                + "Location: " + location + "\r\n"
                + "Content-Length: 0\r\n"
                + "Connection: close\r\n"
                + "\r\n";

        out.write(response.getBytes(StandardCharsets.UTF_8));
        out.flush();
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

    private byte[] readExactBytes(InputStream in, int len) throws IOException {
        byte[] data = new byte[len];
        int offset = 0;
        while (offset < len) {
            int read = in.read(data, offset, len - offset);
            if (read == -1) {
                throw new IOException("Unexpected end of stream while reading request body");
            }
            offset += read;
        }
        return data;
    }

    private int parseIntSafe(String value) {
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private String urlDecode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private record HttpRequest(String method, String path, String body) {
    }
}



