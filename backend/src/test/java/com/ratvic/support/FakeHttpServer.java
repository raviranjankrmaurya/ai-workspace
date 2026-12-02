package com.ratvic.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal in-process HTTP server used to exercise real provider adapters without
 * calling external APIs. Records request bodies for assertions.
 */
public class FakeHttpServer implements AutoCloseable {

    private final HttpServer server;
    private final List<String> requestBodies = new ArrayList<>();
    private final List<String> requestHeaders = new ArrayList<>();

    public FakeHttpServer(int status, String contentType, String responseBody) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> handle(exchange, status, contentType, responseBody));
        server.start();
    }

    public static FakeHttpServer sse(String body) throws IOException {
        return new FakeHttpServer(200, "text/event-stream", body);
    }

    public static FakeHttpServer html(String body) throws IOException {
        return new FakeHttpServer(200, "text/html; charset=utf-8", body);
    }

    public static FakeHttpServer json(int status, String body) throws IOException {
        return new FakeHttpServer(status, "application/json", body);
    }

    private void handle(HttpExchange exchange, int status, String contentType, String responseBody)
            throws IOException {
        requestBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        StringBuilder headerDump = new StringBuilder();
        exchange.getRequestHeaders().forEach((name, values) ->
                headerDump.append(name).append(": ").append(String.join(",", values)).append('\n'));
        requestHeaders.add(headerDump.toString());
        byte[] payload = responseBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, payload.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(payload);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public List<String> requestBodies() {
        return requestBodies;
    }

    public List<String> requestHeaders() {
        return requestHeaders;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
