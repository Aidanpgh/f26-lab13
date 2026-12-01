package edu.cmu.cs214.walkup.platform;

import edu.cmu.cs214.walkup.domain.Booking;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Sends bookings on to the CampusReserve platform so the rest of the system
 * sees what the lobby handed out.
 *
 * <p>The API key comes from the {@code PLATFORM_API_KEY} environment variable.
 * When that variable is unset the client is inert: {@link #enabled()} is false,
 * {@link #queue(Booking)} drops what it is given, and this service runs on its
 * own with no upstream at all.
 */
public final class PlatformClient {

    /** Environment variable holding the platform API key. */
    public static final String API_KEY_VARIABLE = "PLATFORM_API_KEY";

    private final String apiKey;
    private final Deque<Booking> pending = new ArrayDeque<>();

    /** A client configured from the process environment. */
    public static PlatformClient fromEnvironment() {
        return new PlatformClient(System.getenv(API_KEY_VARIABLE));
    }

    /** A client using {@code apiKey}; null or blank leaves the client inert. */
    public PlatformClient(String apiKey) {
        this.apiKey = (apiKey == null || apiKey.isBlank()) ? null : apiKey.trim();
    }

    /** Is an API key configured? */
    public boolean enabled() {
        return apiKey != null;
    }

    /**
     * Holds {@code booking} for the next sync to the platform. Does nothing
     * when no API key is configured.
     */
    public synchronized void queue(Booking booking) {
        if (apiKey != null) {
            pending.addLast(booking);
        }
    }

    /** The bookings waiting to go upstream, oldest first. */
    public synchronized List<Booking> pending() {
        return List.copyOf(pending);
    }
}
