package edu.cmu.cs214.walkup.domain;

/**
 * A room handed to one requester over one half-open window
 * {@code [startMinute, endMinute)}, minutes since midnight.
 */
public record Booking(
        String id, String requestId, Room room, String requesterName,
        int startMinute, int endMinute) {

    public Booking {
        if (startMinute >= endMinute) {
            throw new IllegalArgumentException(
                    "Booking window must be non-empty: [" + startMinute + ", " + endMinute + ")");
        }
    }

    /**
     * Does this booking's window overlap {@code [otherStart, otherEnd)}? Two
     * half-open windows overlap iff each starts before the other ends, so
     * windows that merely touch (one ends exactly when the next begins) do not.
     */
    public boolean overlaps(int otherStart, int otherEnd) {
        return startMinute < otherEnd && otherStart < endMinute;
    }
}
