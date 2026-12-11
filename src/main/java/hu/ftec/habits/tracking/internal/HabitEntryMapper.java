package hu.ftec.habits.tracking.internal;

import hu.ftec.habits.tracking.HabitEntryDto;

/**
 * Entitás → DTO átalakítás. A modulhatáron csak a {@link HabitEntryDto} megy át, az entitás soha.
 */
final class HabitEntryMapper {

    private HabitEntryMapper() {
    }

    static HabitEntryDto toDto(HabitEntry entry) {
        return new HabitEntryDto(
                entry.getId(),
                entry.getUserId(),
                entry.getHabitId(),
                entry.getDate(),
                entry.getValue(),
                entry.getNote(),
                entry.getCreatedAt(),
                entry.getUpdatedAt(),
                entry.getDeletedAt());
    }
}
