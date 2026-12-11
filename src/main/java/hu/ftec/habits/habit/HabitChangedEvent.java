package hu.ftec.habits.habit;

import java.time.Instant;
import java.util.UUID;

/**
 * Egy szokás létrejött, módosult, archiválódott vagy visszaállt (architecture.md 7.3).
 * <p>
 * A fogadó (a {@code stats} modul) ebből tudja, hogy a szokás számolt sorozata érvénytelenné vált.
 * Szándékosan csak ID-kat tartalmaz: a fogadó a {@link HabitApi}-tól kéri le az aktuális állapotot.
 *
 * @param eventId    az esemény egyedi azonosítója (az idempotens feldolgozáshoz)
 * @param occurredAt a változás időpontja
 */
public record HabitChangedEvent(
        UUID eventId,
        UUID userId,
        UUID habitId,
        ChangeType changeType,
        Instant occurredAt
) {

    /** A változás fajtája. */
    public enum ChangeType {
        CREATED,
        UPDATED,
        ARCHIVED,
        RESTORED
    }
}
