package edu.cmu.cs214.walkup.traffic;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sends a batch of lobby walk-ups to a running walk-up service and prints what
 * each kiosk showed: who asked, booked or waitlisted, the request id, and the
 * receipt file for a booking.
 *
 * <p>Start the service first, then run this from the project root with
 * {@code mvn -q exec:java}. The runner uses the port in the {@code PORT}
 * environment variable (8080 if unset).
 */
public final class TrafficRunner {

    /** How many walk-ups to send. */
    private static final int VISITS = 16;

    private static final String[] NAMES = {
        "Ana", "Bo", "Carmen", "Dev", "Elif", "Farid", "Grace", "Hiro",
        "Iris", "Jonas", "Keiko", "Luis", "Mara", "Noor", "Otto", "Priya",
    };

    private static final Pattern ROOM_ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final Pattern REQUEST_ID = Pattern.compile("\"requestId\":\"([^\"]+)\"");
    private static final Pattern DISPOSITION = Pattern.compile("\"disposition\":\"([^\"]+)\"");
    private static final Pattern RECEIPT = Pattern.compile("\"receipt\":\"([^\"]+)\"");

    private TrafficRunner() {
    }

    public static void main(String[] args) throws InterruptedException {
        int port = readPort(System.getenv("PORT"));
        String base = "http://localhost:" + port;
        HttpClient client = HttpClient.newHttpClient();

        List<String> rooms = fetchRoomIds(client, base, port);
        if (rooms.isEmpty()) {
            System.out.println("the service reported no rooms, so there is nothing to send");
            return;
        }

        Random random = new Random();
        List<String> names = new ArrayList<>(List.of(NAMES));
        Collections.shuffle(names, random);

        for (int i = 0; i < VISITS; i++) {
            String name = names.get(i % names.size());
            String room = rooms.get(random.nextInt(rooms.size()));
            int minutes = 30 + random.nextInt(61);
            String body = "{\"room\":\"" + room + "\",\"name\":\"" + name
                    + "\",\"minutes\":" + minutes + "}";
            HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/api/walkup"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = send(client, request, port);
            if (response.statusCode() != 202) {
                System.out.println("unexpected " + response.statusCode() + ": " + response.body());
                System.exit(1);
            }
            String receipt = find(RECEIPT, response.body());
            System.out.printf("%-7s -> %-10s request %s%s%n",
                    name, find(DISPOSITION, response.body()), find(REQUEST_ID, response.body()),
                    receipt.isEmpty() ? "" : ", receipt " + receipt);
        }
        System.out.println(VISITS + " walk-ups taken.");
    }

    private static List<String> fetchRoomIds(HttpClient client, String base, int port)
            throws InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/api/rooms")).GET().build();
        HttpResponse<String> response = send(client, request, port);
        List<String> ids = new ArrayList<>();
        Matcher matcher = ROOM_ID.matcher(response.body());
        while (matcher.find()) {
            ids.add(matcher.group(1));
        }
        return ids;
    }

    private static HttpResponse<String> send(HttpClient client, HttpRequest request, int port)
            throws InterruptedException {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            System.out.println("could not reach the walk-up service on port " + port + ".");
            System.out.println("start it first (see SETUP.md), then run this again.");
            System.exit(1);
            throw new IllegalStateException("unreachable");
        }
    }

    /** The first match of {@code pattern}'s group in {@code body}, or an empty string. */
    private static String find(Pattern pattern, String body) {
        Matcher m = pattern.matcher(body);
        return m.find() ? m.group(1) : "";
    }

    private static int readPort(String value) {
        if (value == null || value.isBlank()) {
            return 8080;
        }
        return Integer.parseInt(value.trim());
    }
}
