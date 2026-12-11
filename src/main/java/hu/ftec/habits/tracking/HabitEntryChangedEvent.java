package hu.ftec.habits.tracking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Egy teljesítés létrejött, módosult, törlődött vagy visszaállt (architecture.md 7.3).
 * <p>
 * A fogadó (a {@code stats} modul) ebből tudja, mely napok számolt adatai váltak érvénytelenné. Hogy a szokás
 * teljesült-e, azt a tracking nem tudja (a céltípustól függ), ezért az esemény csak a tényt és a napokat viszi.
 *
 * @param eventId      az esemény egyedi azonosítója (az idempotens feldolgozáshoz)
 * @param date         a bejegyzés (új) napja
 * @param previousDate a bejegyzés módosítás előtti napja; ha a dátum nem változott (és {@code CREATED},
 *                     {@code DELETED}, {@code RESTORED} esetén mindig), egyenlő a {@code date}-tel.
 *                     Így soha nem {@code null}, és a fogadó mindkét napot újraszámolhatja.
 * @param occurredAt   a változás időpontja
 */
public record HabitEntryChangedEvent(
        UUID eventId,
        UUID userId,
        UUID habitId,
        UUID entryId,
        LocalDate date,
        LocalDate previousDate,
        ChangeType changeType,
        Instant occurredAt
) {

    /**
     * @return {@code true}, ha a módosítás a bejegyzést másik napra tette át
     */
    public boolean dateChanged() {
        return !date.equals(previousDate);
    }

    /** A változás fajtája. */
    public enum ChangeType {
        CREATED,
        UPDATED,
        DELETED,
        RESTORED
    }
}
