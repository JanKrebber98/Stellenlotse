package de.stellenlotse.api.webhook;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Ersatz für den Mock-Service in den Integrationstests: ein echter kleiner HTTP-Server
 * (aus dem JDK) auf einem freien Port. Antworten lassen sich pro Test festlegen, z. B.
 * "zweimal 503, dann 201". So wird der echte HTTP-Client der API mitgetestet.
 */
public final class StubMockService {

    /** Eine empfangene Anfrage. */
    public record Request(String idempotencyKey, String body) {}

    private static final StubMockService INSTANCE = new StubMockService();

    private final HttpServer server;
    private final Deque<Integer> plannedStatuses = new ArrayDeque<>();
    private final List<Request> requests = new ArrayList<>();
    private int defaultStatus = 201;

    private StubMockService() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        server.createContext("/applications", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int status;
            synchronized (this) {
                requests.add(new Request(exchange.getRequestHeaders().getFirst("Idempotency-Key"), body));
                status = plannedStatuses.isEmpty() ? defaultStatus : plannedStatuses.poll();
            }
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        server.start();
    }

    public static StubMockService instance() {
        return INSTANCE;
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/applications";
    }

    /** Vor jedem Test: alles vergessen, Standardantwort 201. */
    public synchronized void reset() {
        plannedStatuses.clear();
        requests.clear();
        defaultStatus = 201;
    }

    /** Die nächsten Anfragen bekommen diese Statuscodes, danach gilt wieder die Standardantwort. */
    public synchronized void respondWith(int... statuses) {
        for (int status : statuses) {
            plannedStatuses.add(status);
        }
    }

    /** Alle Anfragen bekommen diesen Status (z. B. 503 = Dienst dauerhaft kaputt). */
    public synchronized void alwaysRespondWith(int status) {
        defaultStatus = status;
    }

    public synchronized List<Request> requests() {
        return List.copyOf(requests);
    }
}
