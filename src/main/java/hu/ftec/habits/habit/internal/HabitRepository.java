package hu.ftec.habits.habit.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * A {@code habit} tábla elérése. Minden lekérdezés a felhasználóra szűr, így idegen szokás nem jöhet vissza.
 */
interface HabitRepository extends JpaRepository<Habit, UUID> {

    Optional<Habit> findByIdAndUserId(UUID id, UUID userId);

    List<Habit> findByUserIdOrderByNameAsc(UUID userId);

    List<Habit> findByUserIdAndActiveOrderByNameAsc(UUID userId, boolean active);
}
