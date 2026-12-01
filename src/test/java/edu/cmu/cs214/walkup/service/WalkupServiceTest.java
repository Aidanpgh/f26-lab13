package edu.cmu.cs214.walkup.service;

import edu.cmu.cs214.walkup.domain.Room;
import edu.cmu.cs214.walkup.platform.PlatformClient;
import edu.cmu.cs214.walkup.store.InMemoryWalkupStore;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalkupServiceTest {

    private static final int TEN_AM = 600;

    private WalkupService service;
    private Room wean;

    @BeforeEach
    void buildService() {
        service = new WalkupService(InMemoryWalkupStore.withLobbyRooms(), new PlatformClient(null));
        wean = service.findRoom("WEH-5202").orElseThrow();
    }

    @Test
    void freeRoomIsBooked() {
        WalkupResult result = service.accept(wean, "Ana", TEN_AM, 60);

        WalkupResult.Booked booked = assertInstanceOf(WalkupResult.Booked.class, result);
        assertEquals("WEH-5202", booked.booking().room().id());
        assertEquals("Ana", booked.booking().requesterName());
        assertEquals(TEN_AM, booked.booking().startMinute());
        assertEquals(TEN_AM + 60, booked.booking().endMinute());
    }

    @Test
    void overlappingWalkupLandsOnTheWaitlist() {
        service.accept(wean, "Ana", TEN_AM, 60);

        WalkupResult result = service.accept(wean, "Bo", TEN_AM + 30, 60);

        WalkupResult.Waitlisted waitlisted =
                assertInstanceOf(WalkupResult.Waitlisted.class, result);
        assertEquals("WEH-5202", waitlisted.entry().room().id());
        assertEquals("Bo", waitlisted.entry().requesterName());
        assertEquals(1, waitlisted.entry().position());
    }

    @Test
    void secondWaiterQueuesBehindTheFirst() {
        service.accept(wean, "Ana", TEN_AM, 60);
        service.accept(wean, "Bo", TEN_AM + 30, 60);

        WalkupResult result = service.accept(wean, "Cai", TEN_AM + 15, 30);

        assertEquals(2, assertInstanceOf(WalkupResult.Waitlisted.class, result).entry().position());
    }

    @Test
    void windowsThatOnlyTouchBothBook() {
        service.accept(wean, "Ana", TEN_AM, 60);

        WalkupResult result = service.accept(wean, "Bo", TEN_AM + 60, 30);

        assertInstanceOf(WalkupResult.Booked.class, result);
    }

    @Test
    void anotherRoomIsUnaffected() {
        service.accept(wean, "Ana", TEN_AM, 60);
        Room gates = service.findRoom("GHC-4401").orElseThrow();

        assertInstanceOf(WalkupResult.Booked.class, service.accept(gates, "Bo", TEN_AM, 60));
    }

    @Test
    void dispositionReportsBothOutcomes() {
        WalkupResult first = service.accept(wean, "Ana", TEN_AM, 60);
        WalkupResult second = service.accept(wean, "Bo", TEN_AM, 60);

        assertEquals("booked", first.disposition());
        assertEquals("waitlisted", second.disposition());
        assertTrue(first.requestId().startsWith("wr-"), first.requestId());
        assertTrue(second.requestId().startsWith("wr-"), second.requestId());
    }

    @Test
    void roomsListsTheCatalog() {
        List<String> ids = service.rooms().stream().map(Room::id).toList();

        assertEquals(6, ids.size());
        assertTrue(ids.contains("WEH-5202"), ids.toString());
        assertTrue(ids.contains("POS-146"), ids.toString());
    }

    @Test
    void unknownRoomIsNotInTheCatalog() {
        assertTrue(service.findRoom("WEH-9999").isEmpty());
    }
}
