package edu.cmu.cs214.walkup.platform;

import edu.cmu.cs214.walkup.domain.Booking;
import edu.cmu.cs214.walkup.domain.Room;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlatformClientTest {

    private static final Booking BOOKING = new Booking(
            "b1", "wr-abc12345", new Room("WEH-5202", "Wean 5202", 40), "Ana", 600, 660);

    @Test
    void clientIsInertWithoutConfiguration() {
        PlatformClient client = new PlatformClient(null);

        assertFalse(client.enabled());
        client.queue(BOOKING);
        assertTrue(client.pending().isEmpty());
    }

    @Test
    void blankConfigurationCountsAsNone() {
        assertFalse(new PlatformClient("   ").enabled());
    }

    @Test
    void configuredClientHoldsBookingsForTheNextSync() {
        PlatformClient client = new PlatformClient("test-value");

        assertTrue(client.enabled());
        client.queue(BOOKING);
        assertEquals(1, client.pending().size());
        assertEquals("b1", client.pending().get(0).id());
    }
}
