package hu.ftec.habits.habit;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A habit modul publikus API-ja. Más modulok és a controllerek csak ezen keresztül érik el a szokásokat.
 * <p>
 * Az ID-val dolgozó metódusok csak a bejelentkezett felhasználó saját szokásait látják; idegen vagy
 * nem létező ID esetén {@link hu.ftec.habits.shared.NotFoundException}-t dobnak.
 */
public interface HabitApi {

    /**
     * @return a bejelentkezett felhasználó szokása
     * @throws hu.ftec.habits.shared.NotFoundException ha nem létezik, vagy nem a felhasználóé
     */
    HabitDto getHabit(UUID habitId);

    /**
     * @return a bejelentkezett felhasználó szokásai a szűrő szerint, név szerint rendezve
     */
    List<HabitDto> findHabits(HabitFilter filter);

    /**
     * A felhasználó adott napon esedékes aktív szokásai (a Ma oldalhoz és az értesítésekhez).
     *
     * @return név szerint rendezett lista, soha nem {@code null}
     */
    List<HabitDto> findDueHabits(UUID userId, LocalDate date);

    /**
     * Esedékes-e a szokás az adott napon. Archivált szokás nem esedékes.
     * <p>
     * {@code HETI_N} szokás a hét minden napján esedékes: azt, hogy a heti adag már teljesült-e,
     * a {@code stats} modul dönti el, mert ahhoz a bejegyzések is kellenek.
     */
    boolean isDue(HabitDto habit, LocalDate date);

    /**
     * Új szokás a bejelentkezett felhasználónak. {@link HabitChangedEvent} ({@code CREATED}) megy ki.
     */
    HabitDto createHabit(HabitRequest request);

    /**
     * Szokás módosítása. {@link HabitChangedEvent} ({@code UPDATED}) megy ki.
     */
    HabitDto updateHabit(UUID habitId, HabitRequest request);

    /**
     * Archiválás: {@code active = false}, {@code endDate} = ma. Már archivált szokásnál nem változik semmi.
     */
    HabitDto archiveHabit(UUID habitId);

    /**
     * Visszaállítás aktívvá, az {@code endDate} törlődik. Aktív szokásnál nem változik semmi.
     */
    HabitDto restoreHabit(UUID habitId);
}
