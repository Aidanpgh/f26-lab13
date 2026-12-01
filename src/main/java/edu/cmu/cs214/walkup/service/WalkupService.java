package edu.cmu.cs214.walkup.service;

import edu.cmu.cs214.walkup.domain.Booking;
import edu.cmu.cs214.walkup.domain.Room;
import edu.cmu.cs214.walkup.domain.WaitlistEntry;
import edu.cmu.cs214.walkup.domain.WalkupRequest;
import edu.cmu.cs214.walkup.platform.PlatformClient;
import edu.cmu.cs214.walkup.store.InMemoryWalkupStore;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The book-or-waitlist decision. A walk-up gets the room when nothing already
 * held for it overlaps the window they asked for; otherwise it joins that
 * room's queue.
 *
 * <p>Invariant: one room never holds two bookings whose windows overlap.
 */
public final class WalkupService {

    private final InMemoryWalkupStore store;
    private final PlatformClient platform;
    private int nextBookingSeq = 1;
    private int nextWaitlistSeq = 1;

    public WalkupService(InMemoryWalkupStore store, PlatformClient platform) {
        this.store = store;
        this.platform = platform;
    }

    /** The rooms this service hands out. */
    public List<Room> rooms() {
        return store.rooms();
    }

    public Optional<Room> findRoom(String roomId) {
        return store.findRoom(roomId);
    }

    /**
     * Takes a walk-up for {@code room} starting at {@code startMinute} and
     * running {@code durationMinutes}. Books the room when it is free over that
     * window, otherwise queues the requester on the room's waitlist. Either way
     * the caller gets a result carrying the request id and the disposition.
     */
    public synchronized WalkupResult accept(
            Room room, String requesterName, int startMinute, int durationMinutes) {
        WalkupRequest request = new WalkupRequest(
                newRequestId(), room.id(), requesterName, startMinute, durationMinutes);

        for (Booking held : store.bookingsForRoom(room.id())) {
            if (held.overlaps(request.startMinute(), request.endMinute())) {
                return waitlist(room, request);
            }
        }
        return book(room, request);
    }

    /** The current wall-clock time as minutes since midnight. */
    public static int nowInMinutes() {
        LocalTime now = LocalTime.now();
        return now.getHour() * 60 + now.getMinute();
    }

    private WalkupResult book(Room room, WalkupRequest request) {
        Booking booking = new Booking(
                "b" + nextBookingSeq++, request.id(), room, request.requesterName(),
                request.startMinute(), request.endMinute());
        store.addBooking(booking);
        platform.queue(booking);
        return new WalkupResult.Booked(booking);
    }

    private WalkupResult waitlist(Room room, WalkupRequest request) {
        int position = store.waitlistForRoom(room.id()).size() + 1;
        WaitlistEntry entry = new WaitlistEntry(
                "w" + nextWaitlistSeq++, request.id(), room, request.requesterName(),
                request.startMinute(), request.endMinute(), position);
        store.addWaitlistEntry(entry);
        return new WalkupResult.Waitlisted(entry);
    }

    private static String newRequestId() {
        return "wr-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
