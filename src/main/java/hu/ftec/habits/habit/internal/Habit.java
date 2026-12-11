package hu.ftec.habits.habit.internal;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import hu.ftec.habits.habit.Frequency;
import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitRequest;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

/**
 * Szokás (tábla: {@code habit}). A tulajdonosra csak ID-val hivatkozik ({@code userId}), mert a
 * felhasználó másik modulé.
 * <p>
 * Setterek helyett szándékos nevű módosító metódusai vannak ({@link #update}, {@link #archive},
 * {@link #restore}), amelyek a típusfüggő mezőket is rendbe teszik.
 * <p>
 * Az ID-t az alkalmazás generálja. A {@link Persistable} miatt a Spring Data a {@code save}-nél tudja, hogy
 * új entitásról van szó, és nem próbál előbb SELECT-tel {@code merge}-ölni.
 */
@Entity
@Table(name = "habit")
class Habit implements Persistable<UUID> {

    /** {@code IGEN_NEM} szokás célértéke: egy teljesítés. */
    static final BigDecimal YES_NO_TARGET_VALUE = BigDecimal.ONE;

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(length = 50)
    private String icon;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 7)
    private String color;

    @Enumerated(EnumType.STRING)
    @Column(name = "goal_type", nullable = false, length = 20)
    private GoalType goalType;

    @Column(length = 20)
    private String unit;

    @Column(name = "target_value", precision = 10, scale = 2)
    private BigDecimal targetValue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Frequency frequency;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "target_per_period")
    private Integer targetPerPeriod;

    /** Bitmaszk: hétfő = 1, kedd = 2, szerda = 4, ... vasárnap = 64. */
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "days_of_week")
    private Integer daysOfWeekMask;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Transient
    private boolean isNew;

    /** A JPA-nak kell. */
    protected Habit() {
    }

    /**
     * Új, aktív szokás.
     *
     * @param startDate a kezdő dátum (ha a kérésben nincs, a hívó a felhasználó szerinti „ma”-t adja)
     * @param now       a létrehozás időpontja
     */
    Habit(UUID userId, HabitRequest request, LocalDate startDate, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.active = true;
        this.createdAt = now;
        this.isNew = true;
        apply(request, startDate, now);
    }

    /**
     * A szokás adatainak módosítása. Archivált szokás is módosítható, az archivált állapot megmarad.
     */
    void update(HabitRequest request, LocalDate startDate, Instant now) {
        apply(request, startDate, now);
    }

    /**
     * Archiválás: a szokás inaktív lesz, az {@code endDate} a mai nap, de nem lehet korábbi a kezdő dátumnál.
     *
     * @return {@code true}, ha változott az állapot; {@code false}, ha már archivált volt
     */
    boolean archive(LocalDate today, Instant now) {
        if (!active) {
            return false;
        }
        this.active = false;
        this.endDate = today.isBefore(startDate) ? startDate : today;
        this.updatedAt = now;
        return true;
    }

    /**
     * Visszaállítás aktívvá, az {@code endDate} törlődik.
     *
     * @return {@code true}, ha változott az állapot; {@code false}, ha már aktív volt
     */
    boolean restore(Instant now) {
        if (active) {
            return false;
        }
        this.active = true;
        this.endDate = null;
        this.updatedAt = now;
        return true;
    }

    /**
     * Átveszi a kérés adatait, és csak a goalType-hoz és a gyakorisághoz illő mezőket tartja meg.
     */
    private void apply(HabitRequest request, LocalDate startDate, Instant now) {
        this.name = request.name().strip();
        this.description = blankToNull(request.description());
        this.icon = blankToNull(request.icon());
        this.color = blankToNull(request.color());
        this.goalType = request.goalType();
        if (goalType.isQuantitative()) {
            this.unit = request.unit().strip();
            this.targetValue = request.targetValue();
        } else {
            this.unit = null;
            this.targetValue = YES_NO_TARGET_VALUE;
        }
        this.frequency = request.frequency();
        this.targetPerPeriod = frequency == Frequency.HETI_N ? request.targetPerPeriod() : null;
        this.daysOfWeekMask = frequency == Frequency.ADOTT_NAPOKON ? toMask(request.daysOfWeek()) : null;
        this.startDate = startDate;
        // Archivált szokásnál a kezdő dátum nem kerülhet a záró dátum után (DB check: end_date >= start_date).
        if (endDate != null && endDate.isBefore(startDate)) {
            this.endDate = startDate;
        }
        this.updatedAt = now;
    }

    static int toMask(Set<DayOfWeek> days) {
        int mask = 0;
        for (DayOfWeek day : days) {
            mask |= 1 << (day.getValue() - 1);
        }
        return mask;
    }

    static Set<DayOfWeek> fromMask(Integer mask) {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        if (mask != null) {
            for (DayOfWeek day : DayOfWeek.values()) {
                if ((mask & (1 << (day.getValue() - 1))) != 0) {
                    days.add(day);
                }
            }
        }
        return days;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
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

    String getName() {
        return name;
    }

    String getDescription() {
        return description;
    }

    String getIcon() {
        return icon;
    }

    String getColor() {
        return color;
    }

    GoalType getGoalType() {
        return goalType;
    }

    String getUnit() {
        return unit;
    }

    BigDecimal getTargetValue() {
        return targetValue;
    }

    Frequency getFrequency() {
        return frequency;
    }

    Integer getTargetPerPeriod() {
        return targetPerPeriod;
    }

    Set<DayOfWeek> getDaysOfWeek() {
        return fromMask(daysOfWeekMask);
    }

    LocalDate getStartDate() {
        return startDate;
    }

    LocalDate getEndDate() {
        return endDate;
    }

    boolean isActive() {
        return active;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
