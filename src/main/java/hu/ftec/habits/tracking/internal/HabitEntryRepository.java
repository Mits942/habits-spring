package hu.ftec.habits.tracking.internal;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * A {@code habit_entry} tábla elérése. Minden lekérdezés a felhasználóra szűr, így idegen bejegyzés nem jöhet
 * vissza (és a {@code (user_id, ...)} indexek is használhatók).
 */
interface HabitEntryRepository extends JpaRepository<HabitEntry, UUID> {

    Optional<HabitEntry> findByIdAndUserId(UUID id, UUID userId);

    /**
     * A megadott szokások nem törölt bejegyzései az időszakban, dátum és létrehozás szerint növekvő sorrendben.
     */
    @Query("""
            select e from HabitEntry e
            where e.userId = :userId
              and e.habitId in :habitIds
              and e.date between :from and :to
              and e.deletedAt is null
            order by e.date, e.createdAt
            """)
    List<HabitEntry> findActiveEntries(@Param("userId") UUID userId, @Param("habitIds") Collection<UUID> habitIds,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * A felhasználó összes bejegyzése (a törölteké is) az időszakban, dátum szerint csökkenő, azon belül
     * létrehozás szerint növekvő sorrendben. A szokás és a törölt állapot szerinti szűrést a hívó végzi.
     */
    @Query("""
            select e from HabitEntry e
            where e.userId = :userId
              and e.date between :from and :to
            order by e.date desc, e.createdAt
            """)
    List<HabitEntry> findAllEntries(@Param("userId") UUID userId, @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
