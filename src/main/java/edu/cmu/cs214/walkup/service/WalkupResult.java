package edu.cmu.cs214.walkup.service;

import edu.cmu.cs214.walkup.domain.Booking;
import edu.cmu.cs214.walkup.domain.WaitlistEntry;

/**
 * What happened to a walk-up: the room was free and the requester has it, or
 * the room was taken and the requester is queued for it.
 */
public sealed interface WalkupResult {

    /** The request that produced this result. */
    String requestId();

    /**
     * The outcome as the API reports it: {@code "booked"} or
     * {@code "waitlisted"}.
     */
    String disposition();

    /** The room was free over the requested window. */
    record Booked(Booking booking) implements WalkupResult {

        @Override
        public String requestId() {
            return booking.requestId();
        }

        @Override
        public String disposition() {
            return "booked";
        }
    }

    /** The room was already held over part of the requested window. */
    record Waitlisted(WaitlistEntry entry) implements WalkupResult {

        @Override
        public String requestId() {
            return entry.requestId();
        }

        @Override
        public String disposition() {
            return "waitlisted";
        }
    }
}
