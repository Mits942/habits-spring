package hu.ftec.habits.tracking.internal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * Teljesítés (tábla: {@code habit_entry}). A felhasználóra és a szokásra csak ID-val hivatkozik, mert azok más
 * modulok adatai.
 * <p>
 * Egy szokáshoz egy napon több bejegyzés is lehet; a napi teljesítést a {@code stats} modul számolja ezek
 * összegéből. Törléskor a sor megmarad, csak a {@code deletedAt} töltődik ki (soft delete).
 * <p>
 * Az ID-t az alkalmazás generálja; a {@link Persistable} miatt a Spring Data a {@code save}-nél tudja, hogy új
 * entitásról van szó.
 */
@Entity
@Table(name = "habit_entry")
class HabitEntry implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "habit_id", nullable = false, updatable = false)
    private UUID habitId;

    /** Az oszlop neve {@code entry_date}, mert a {@code date} foglalt szó az SQL-ben. */
    @Column(name = "entry_date", nullable = false)
    private LocalDate date;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal value;

    @Column(length = 500)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Transient
    private boolean isNew;

    /** A JPA-nak kell. */
    protected HabitEntry() {
    }

    /**
     * Új, nem törölt bejegyzés. A szabályokat (dátum, érték) a hívó már ellenőrizte.
     *
     * @param now a létrehozás időpontja
     */
    HabitEntry(UUID userId, UUID habitId, LocalDate date, BigDecimal value, String note, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.habitId = habitId;
        this.date = date;
        this.value = value;
        this.note = note;
        this.createdAt = now;
        this.updatedAt = now;
        this.isNew = true;
    }

    /**
     * Érték, dátum és megjegyzés módosítása.
     *
     * @throws IllegalStateException ha a bejegyzés törölt
     */
    void update(LocalDate date, BigDecimal value, String note, Instant now) {
        if (isDeleted()) {
            throw new IllegalStateException("Deleted entry cannot be updated: " + id);
        }
        this.date = date;
        this.value = value;
        this.note = note;
        this.updatedAt = now;
    }

    /**
     * Soft delete.
     *
     * @return {@code true}, ha változott az állapot; {@code false}, ha már törölt volt
     */
    boolean delete(Instant now) {
        if (isDeleted()) {
            return false;
        }
        this.deletedAt = now;
        this.updatedAt = now;
        return true;
    }

    /**
     * Törölt bejegyzés visszaállítása.
     *
     * @return {@code true}, ha változott az állapot; {@code false}, ha nem volt törölt
     */
    boolean restore(Instant now) {
        if (!isDeleted()) {
            return false;
        }
        this.deletedAt = null;
        this.updatedAt = now;
        return true;
    }

    boolean isDeleted() {
        return deletedAt != null;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    UUID getUserId() {
        return userId;
    }

    UUID getHabitId() {
        return habitId;
    }

    LocalDate getDate() {
        return date;
    }

    BigDecimal getValue() {
        return value;
    }

    String getNote() {
        return note;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }

    Instant getDeletedAt() {
        return deletedAt;
    }
}
