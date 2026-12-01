package edu.cmu.cs214.walkup.domain;

/**
 * A requester waiting for a room, because it was already held over the window
 * they asked for. {@code position} is their place in that room's queue,
 * counting from 1 in arrival order.
 */
public record WaitlistEntry(
        String id, String requestId, Room room, String requesterName,
        int startMinute, int endMinute, int position) {

    public WaitlistEntry {
        if (position < 1) {
            throw new IllegalArgumentException("Waitlist position starts at 1: " + position);
        }
    }
}
