package org.exmaple.client;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import org.exmaple.model.Quote;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class QodSocketClient {
    private static final Gson GSON = new Gson();

    public Quote fetchQuoteOfTheDay() {
        String request = "GET /qod HTTP/1.1\r\n"
                + "Host: localhost:8081\r\n"
                + "Connection: close\r\n"
                + "\r\n";

        try (Socket socket = new Socket("localhost", 8081);
             OutputStream out = socket.getOutputStream();
             InputStream in = socket.getInputStream()) {

            out.write(request.getBytes(StandardCharsets.UTF_8));
            out.flush();

            byte[] responseBytes = readAllBytes(in);
            String response = new String(responseBytes, StandardCharsets.UTF_8);

            int bodyStart = response.indexOf("\r\n\r\n");
            if (bodyStart < 0) {
                return fallbackQuote();
            }

            String statusLine = response.split("\r\n", 2)[0];
            if (!statusLine.contains("200")) {
                return fallbackQuote();
            }

            String body = response.substring(bodyStart + 4);
            QodResponse qodResponse = GSON.fromJson(body, QodResponse.class);
            if (qodResponse == null || qodResponse.quote == null || qodResponse.author == null) {
                return fallbackQuote();
            }

            return new Quote(qodResponse.quote, qodResponse.author);
        } catch (IOException | JsonSyntaxException ex) {
            return fallbackQuote();
        }
    }

    private byte[] readAllBytes(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[2048];
        int read;
        while ((read = in.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        return buffer.toByteArray();
    }

    private Quote fallbackQuote() {
        return new Quote("No quote of the day is available right now.", "System");
    }

    private static class QodResponse {
        private String quote;
        private String author;
    }
}

