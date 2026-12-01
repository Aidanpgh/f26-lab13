package edu.cmu.cs214.walkup;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import edu.cmu.cs214.walkup.domain.Room;
import edu.cmu.cs214.walkup.domain.WalkupRequest;
import edu.cmu.cs214.walkup.platform.PlatformClient;
import edu.cmu.cs214.walkup.receipts.Receipts;
import edu.cmu.cs214.walkup.service.WalkupResult;
import edu.cmu.cs214.walkup.service.WalkupService;
import edu.cmu.cs214.walkup.store.InMemoryWalkupStore;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.StringJoiner;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * HTTP routes for the walk-up service on the JDK's built-in server.
 *
 * <p>Routes:
 * <ul>
 *   <li>{@code GET /api/rooms} lists the rooms the lobby can hand out</li>
 *   <li>{@code POST /api/walkup} takes a walk-up request</li>
 *   <li>{@code GET /api/receipts/<file>} returns a booking's receipt, for the
 *       kiosk printer</li>
 *   <li>every other path returns 404</li>
 * </ul>
 *
 * <p>The listen port comes from the {@code PORT} environment variable and
 * defaults to 8080.
 */
public final class ServiceMain {

    /** Port used when PORT is unset or empty. */
    static final int DEFAULT_PORT = 8080;

    /** Window a walk-up gets when the request does not ask for one. */
    static final int DEFAULT_DURATION_MINUTES = 60;

    private static final String RECEIPTS_PATH = "/api/receipts/";

    private ServiceMain() {
    }

    public static void main(String[] args) throws IOException {
        WalkupService service = new WalkupService(
                InMemoryWalkupStore.withLobbyRooms(), PlatformClient.fromEnvironment());
        HttpServer server = start(
                readPort(System.getenv("PORT")), service, Receipts.fromEnvironment());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> stop(server)));
        System.out.println("campusreserve-walkup listening on " + server.getAddress().getPort());
    }

    /**
     * Starts the service on the given port. Pass 0 for an ephemeral port (the
     * tests do).
     */
    public static HttpServer start(int port, WalkupService service, Receipts receipts)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/rooms", exchange -> handleRooms(exchange, service));
        server.createContext(
                "/api/walkup", exchange -> handleWalkup(exchange, service, receipts));
        server.createContext(RECEIPTS_PATH, exchange -> handleReceipt(exchange, receipts));
        server.createContext("/", ServiceMain::handleUnknown);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        return server;
    }

    /** Stops the server and shuts down its request threads. */
    public static void stop(HttpServer server) {
        server.stop(0);
        if (server.getExecutor() instanceof ExecutorService executor) {
            executor.shutdownNow();
        }
    }

    /** Reads a port from an environment value ({@link #DEFAULT_PORT} if unset). */
    static int readPort(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_PORT;
        }
        return Integer.parseInt(value.trim());
    }

    /** Lists the room catalog as a JSON array. */
    private static void handleRooms(HttpExchange exchange, WalkupService service)
            throws IOException {
        try (exchange) {
            if (!"GET".equals(exchange.getRequestMethod())) {
                respond(exchange, 405, error("method not allowed"));
                return;
            }
            StringJoiner rooms = new StringJoiner(",", "[", "]");
            for (Room room : service.rooms()) {
                rooms.add("{\"id\":" + Json.quote(room.id())
                        + ",\"name\":" + Json.quote(room.name())
                        + ",\"capacity\":" + room.capacity() + "}");
            }
            respond(exchange, 200, rooms.toString());
        }
    }

    /**
     * Takes a walk-up request and answers {@code 202 Accepted} with the request
     * id. The body's {@code disposition} field is {@code "booked"} when the room
     * was free and {@code "waitlisted"} when it was already held. A booking's
     * reply also has a {@code receipt} field with the receipt's file name.
     *
     * <p>The body is a JSON object with {@code room} (a room id), {@code name}
     * (who is asking), and an optional {@code minutes} (how long they want it,
     * or {@value #DEFAULT_DURATION_MINUTES} if left out). The window starts now.
     */
    private static void handleWalkup(
            HttpExchange exchange, WalkupService service, Receipts receipts)
            throws IOException {
        try (exchange) {
            if (!"POST".equals(exchange.getRequestMethod())) {
                respond(exchange, 405, error("method not allowed"));
                return;
            }
            String body = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Optional<String> roomId = Json.stringField(body, "room");
            Optional<String> name = Json.stringField(body, "name");
            if (roomId.isEmpty() || name.isEmpty()) {
                respond(exchange, 400, error("room and name are required"));
                return;
            }
            OptionalInt minutes = Json.intField(body, "minutes");
            int duration = minutes.orElse(DEFAULT_DURATION_MINUTES);
            if (duration < 1 || duration > WalkupRequest.MAX_DURATION_MINUTES) {
                respond(exchange, 400, error(
                        "minutes must be between 1 and " + WalkupRequest.MAX_DURATION_MINUTES));
                return;
            }
            Optional<Room> room = service.findRoom(roomId.get());
            if (room.isEmpty()) {
                respond(exchange, 404, error("unknown room " + roomId.get()));
                return;
            }
            int start = WalkupService.nowInMinutes();
            WalkupResult result = service.accept(room.get(), name.get(), start, duration);
            String receipt = null;
            if (result instanceof WalkupResult.Booked) {
                receipt = receipts.write(result.requestId(),
                        receiptText(name.get(), room.get(), start, start + duration));
            }
            respond(exchange, 202,
                    accepted(result, room.get(), start, start + duration, receipt));
        }
    }

    /** Returns the receipt file the kiosk printer asks for. */
    private static void handleReceipt(HttpExchange exchange, Receipts receipts)
            throws IOException {
        try (exchange) {
            if (!"GET".equals(exchange.getRequestMethod())) {
                respond(exchange, 405, error("method not allowed"));
                return;
            }
            String fileName = exchange.getRequestURI().getPath().substring(RECEIPTS_PATH.length());
            byte[] text;
            try {
                text = receipts.read(fileName);
            } catch (IOException | InvalidPathException e) {
                respond(exchange, 404, error("no such receipt"));
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            exchange.sendResponseHeaders(200, text.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(text);
            }
        }
    }

    private static void handleUnknown(HttpExchange exchange) throws IOException {
        try (exchange) {
            respond(exchange, 404, error("not found"));
        }
    }

    private static String receiptText(String name, Room room, int start, int end) {
        return "CampusReserve walk-up\n"
                + name + "\n"
                + room.name() + " (" + room.id() + ")\n"
                + clock(start) + " to " + clock(end) + "\n";
    }

    private static String clock(int minutes) {
        return String.format("%02d:%02d", (minutes / 60) % 24, minutes % 60);
    }

    private static String accepted(
            WalkupResult result, Room room, int start, int end, String receipt) {
        return "{\"requestId\":" + Json.quote(result.requestId())
                + ",\"status\":\"accepted\""
                + ",\"disposition\":" + Json.quote(result.disposition())
                + ",\"room\":" + Json.quote(room.id())
                + ",\"startMinute\":" + start
                + ",\"endMinute\":" + end
                + (receipt == null ? "" : ",\"receipt\":" + Json.quote(receipt))
                + "}";
    }

    private static String error(String message) {
        return "{\"error\":" + Json.quote(message) + "}";
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
