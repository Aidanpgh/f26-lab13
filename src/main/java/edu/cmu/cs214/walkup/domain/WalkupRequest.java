package edu.cmu.cs214.walkup.domain;

/**
 * Someone standing in the lobby asking for a room for the next
 * {@code durationMinutes} minutes.
 *
 * <p>{@code startMinute} is minutes since midnight (600 = 10:00), so the
 * window this request covers is the half-open interval
 * {@code [startMinute, startMinute + durationMinutes)}. A window that runs
 * past midnight simply carries past 1440; walk-ups are same-day and short,
 * so nothing here wraps.
 */
public record WalkupRequest(
        String id, String roomId, String requesterName, int startMinute, int durationMinutes) {

    /** The longest window a walk-up may ask for, in minutes. */
    public static final int MAX_DURATION_MINUTES = 240;

    public WalkupRequest {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Request id must not be blank");
        }
        if (roomId == null || roomId.isBlank()) {
            throw new IllegalArgumentException("Request must name a room");
        }
        if (requesterName == null || requesterName.isBlank()) {
            throw new IllegalArgumentException("Request must name a requester");
        }
        if (startMinute < 0) {
            throw new IllegalArgumentException("Start minute must not be negative: " + startMinute);
        }
        if (durationMinutes < 1 || durationMinutes > MAX_DURATION_MINUTES) {
            throw new IllegalArgumentException(
                    "Duration must be between 1 and " + MAX_DURATION_MINUTES
                            + " minutes: " + durationMinutes);
        }
    }

    /** The exclusive end of the requested window, in minutes since midnight. */
    public int endMinute() {
        return startMinute + durationMinutes;
    }
}
