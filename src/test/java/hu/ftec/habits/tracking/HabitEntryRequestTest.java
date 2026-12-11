package hu.ftec.habits.tracking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A {@link HabitEntryRequest}, a {@link HabitEntryUpdateRequest} és a {@link HabitEntryFilter} szabályai,
 * Spring context nélkül.
 */
class HabitEntryRequestTest {

    private static final UUID HABIT_ID = UUID.randomUUID();
    private static final LocalDate DATE = LocalDate.of(2026, 12, 10);

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void validRequestHasNoViolations() {
        var request = new HabitEntryRequest(HABIT_ID, DATE, new BigDecimal("8000"), "séta");

        assertThat(invalidFields(request)).isEmpty();
    }

    @Test
    void dateIsOptional() {
        var request = new HabitEntryRequest(HABIT_ID, null, BigDecimal.ONE, null);

        assertThat(invalidFields(request)).isEmpty();
    }

    @Test
    void missingHabitAndValueAreInvalid() {
        var request = new HabitEntryRequest(null, DATE, null, null);

        assertThat(invalidFields(request)).containsExactlyInAnyOrder("habitId", "value");
    }

    @Test
    void negativeValueIsInvalid() {
        var request = new HabitEntryRequest(HABIT_ID, DATE, new BigDecimal("-1"), null);

        assertThat(invalidFields(request)).containsExactly("value");
    }

    @Test
    void zeroValueIsValid() {
        var request = new HabitEntryRequest(HABIT_ID, DATE, BigDecimal.ZERO, null);

        assertThat(invalidFields(request)).isEmpty();
    }

    @Test
    void valueWithTooManyDigitsIsInvalid() {
        assertThat(invalidFields(new HabitEntryRequest(HABIT_ID, DATE, new BigDecimal("1.234"), null)))
                .containsExactly("value");
        assertThat(invalidFields(new HabitEntryRequest(HABIT_ID, DATE, new BigDecimal("123456789"), null)))
                .containsExactly("value");
    }

    @Test
    void tooLongNoteIsInvalid() {
        var request = new HabitEntryRequest(HABIT_ID, DATE, BigDecimal.ONE, "x".repeat(501));

        assertThat(invalidFields(request)).containsExactly("note");
    }

    @Test
    void blankNoteBecomesNullAndNoteIsStripped() {
        assertThat(new HabitEntryRequest(HABIT_ID, DATE, BigDecimal.ONE, "  ").note()).isNull();
        assertThat(new HabitEntryRequest(HABIT_ID, DATE, BigDecimal.ONE, " séta ").note()).isEqualTo("séta");
        assertThat(new HabitEntryUpdateRequest(DATE, BigDecimal.ONE, "").note()).isNull();
    }

    @Test
    void updateRequestRequiresNonNegativeValue() {
        assertThat(invalidFields(new HabitEntryUpdateRequest(null, null, null))).containsExactly("value");
        assertThat(invalidFields(new HabitEntryUpdateRequest(DATE, new BigDecimal("-0.5"), null)))
                .containsExactly("value");
        assertThat(invalidFields(new HabitEntryUpdateRequest(null, BigDecimal.TEN, null))).isEmpty();
    }

    @Test
    void filterRejectsReversedPeriod() {
        assertThatThrownBy(() -> HabitEntryFilter.between(DATE, DATE.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void filterAcceptsSingleDay() {
        HabitEntryFilter filter = HabitEntryFilter.between(DATE, DATE);

        assertThat(filter.habitId()).isNull();
        assertThat(filter.includeDeleted()).isFalse();
    }

    private static Set<String> invalidFields(Object request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }
}
