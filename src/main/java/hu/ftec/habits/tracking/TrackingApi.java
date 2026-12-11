package hu.ftec.habits.tracking;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * A tracking modul publikus API-ja. Más modulok (a {@code stats}) és a controllerek csak ezen keresztül érik el
 * a teljesítéseket.
 * <p>
 * Az ID-val dolgozó metódusok csak a bejelentkezett felhasználó saját bejegyzéseit látják; idegen vagy nem
 * létező ID esetén {@link hu.ftec.habits.shared.NotFoundException}-t dobnak. Minden változás után
 * {@link HabitEntryChangedEvent} megy ki. Üzleti szabály sérülésekor
 * {@link hu.ftec.habits.shared.BusinessRuleException} jön, a hibás mező nevével.
 */
public interface TrackingApi {

    /**
     * A felhasználó teljesítései a megadott szokásokra és időszakra, a törölt sorok nélkül (a {@code stats}
     * modulnak). Nem a bejelentkezett felhasználóra szűr, hanem a megadottra, mert ütemezett számításból is hívják.
     *
     * @param habitIds a szokások; üres gyűjtemény esetén üres a lista
     * @param from     az időszak első napja (benne van)
     * @param to       az időszak utolsó napja (benne van)
     * @return dátum, azon belül létrehozás szerint növekvő sorrendben, soha nem {@code null}
     */
    List<HabitEntryDto> findEntries(UUID userId, Collection<UUID> habitIds, LocalDate from, LocalDate to);

    /**
     * A bejelentkezett felhasználó teljesítései a szűrő szerint (Ma / Napló képernyő).
     *
     * @return dátum szerint csökkenő (legfelül a legutóbbi nap), azon belül létrehozás szerint növekvő sorrendben
     */
    List<HabitEntryDto> findOwnEntries(HabitEntryFilter filter);

    /**
     * A Ma / Napló képernyő adatai a bejelentkezett felhasználónak: a bejegyzések a szokások adataival, a ma
     * esedékes, még üres szokások és a szűrőhöz kellő szokáslista.
     *
     * @throws IllegalArgumentException ha az egyedi időszak hibás (lásd {@link JournalQuery})
     */
    JournalDto getJournal(JournalQuery query);

    /**
     * @return a bejelentkezett felhasználó bejegyzése (a törölt is)
     * @throws hu.ftec.habits.shared.NotFoundException ha nem létezik, vagy nem a felhasználóé
     */
    HabitEntryDto getEntry(UUID entryId);

    /**
     * Új teljesítés a bejelentkezett felhasználó szokásához. {@link HabitEntryChangedEvent} ({@code CREATED})
     * megy ki.
     *
     * @throws hu.ftec.habits.shared.NotFoundException      ha a szokás nem létezik, vagy nem a felhasználóé
     * @throws hu.ftec.habits.shared.BusinessRuleException ha a szokás archivált, a dátum jövőbeli vagy a szokás
     *                                                      kezdete előtti, vagy az érték nem illik a céltípushoz
     */
    HabitEntryDto createEntry(HabitEntryRequest request);

    /**
     * Teljesítés módosítása. {@link HabitEntryChangedEvent} ({@code UPDATED}) megy ki, a korábbi dátummal.
     * Törölt bejegyzés nem módosítható, előbb vissza kell állítani.
     */
    HabitEntryDto updateEntry(UUID entryId, HabitEntryUpdateRequest request);

    /**
     * Soft delete. {@link HabitEntryChangedEvent} ({@code DELETED}) megy ki. Már törölt bejegyzésnél nem változik
     * semmi, és esemény sem megy ki.
     */
    HabitEntryDto deleteEntry(UUID entryId);

    /**
     * Törölt bejegyzés visszaállítása. {@link HabitEntryChangedEvent} ({@code RESTORED}) megy ki. Nem törölt
     * bejegyzésnél nem változik semmi, és esemény sem megy ki.
     */
    HabitEntryDto restoreEntry(UUID entryId);
}
