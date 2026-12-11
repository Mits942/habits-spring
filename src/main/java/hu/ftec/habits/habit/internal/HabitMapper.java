package hu.ftec.habits.habit.internal;

import hu.ftec.habits.habit.HabitDto;

/**
 * Entitás → DTO átalakítás. A modulhatáron csak a {@link HabitDto} megy át, az entitás soha.
 */
final class HabitMapper {

    private HabitMapper() {
    }

    static HabitDto toDto(Habit habit) {
        return new HabitDto(
                habit.getId(),
                habit.getUserId(),
                habit.getName(),
                habit.getDescription(),
                habit.getIcon(),
                habit.getColor(),
                habit.getGoalType(),
                habit.getUnit(),
                habit.getTargetValue(),
                habit.getFrequency(),
                habit.getTargetPerPeriod(),
                habit.getDaysOfWeek(),
                habit.getStartDate(),
                habit.getEndDate(),
                habit.isActive(),
                habit.getCreatedAt(),
                habit.getUpdatedAt());
    }
}
