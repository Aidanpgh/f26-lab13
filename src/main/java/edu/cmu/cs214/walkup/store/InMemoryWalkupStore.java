package edu.cmu.cs214.walkup.store;

import edu.cmu.cs214.walkup.domain.Booking;
import edu.cmu.cs214.walkup.domain.Room;
import edu.cmu.cs214.walkup.domain.WaitlistEntry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Everything the service knows, held in memory: the room catalog, the bookings
 * made so far, and the waitlist. A restart forgets all of it, which is fine for
 * same-day walk-ups.
 *
 * <p>The HTTP layer serves requests on several threads, so every method here is
 * synchronized.
 */
public final class InMemoryWalkupStore {

    private final Map<String, Room> rooms = new LinkedHashMap<>();
    private final List<Booking> bookings = new ArrayList<>();
    private final List<WaitlistEntry> waitlist = new ArrayList<>();

    public InMemoryWalkupStore(List<Room> catalog) {
        for (Room room : catalog) {
            rooms.put(room.id(), room);
        }
    }

    /** A store holding the rooms the lobby kiosks can hand out. */
    public static InMemoryWalkupStore withLobbyRooms() {
        return new InMemoryWalkupStore(List.of(
                new Room("WEH-5202", "Wean 5202", 40),
                new Room("WEH-5310", "Wean 5310", 12),
                new Room("GHC-4401", "Gates 4401", 24),
                new Room("GHC-6115", "Gates 6115", 8),
                new Room("POS-146", "Posner 146", 120),
                new Room("TEP-2700", "Tepper 2700", 16)));
    }

    /** The catalog, in the order it was configured. */
    public synchronized List<Room> rooms() {
        return List.copyOf(rooms.values());
    }

    public synchronized Optional<Room> findRoom(String roomId) {
        return Optional.ofNullable(rooms.get(roomId));
    }

    public synchronized void addBooking(Booking booking) {
        bookings.add(booking);
    }

    /** The bookings held for one room, oldest first. */
    public synchronized List<Booking> bookingsForRoom(String roomId) {
        return bookings.stream().filter(b -> b.room().id().equals(roomId)).toList();
    }

    public synchronized void addWaitlistEntry(WaitlistEntry entry) {
        waitlist.add(entry);
    }

    /** The waiters queued for one room, in arrival order. */
    public synchronized List<WaitlistEntry> waitlistForRoom(String roomId) {
        return waitlist.stream().filter(w -> w.room().id().equals(roomId)).toList();
    }
}
