package edu.cmu.cs214.walkup.domain;

/**
 * A room the lobby can hand out. The {@code id} is the building-and-code label
 * printed on the door (for example {@code WEH-5202}); {@code name} is the
 * friendlier form shown to a person.
 */
public record Room(String id, String name, int capacity) {

    public Room {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Room id must not be blank");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Room capacity must be positive: " + capacity);
        }
    }
}
