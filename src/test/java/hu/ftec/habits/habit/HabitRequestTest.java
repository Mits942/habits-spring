package hu.ftec.habits.habit;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A {@link HabitRequest} Bean Validation szabályai, Spring context nélkül.
 */
class HabitRequestTest {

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
    void validYesNoDailyHabitHasNoViolations() {
        assertThat(invalidFields(request(GoalType.IGEN_NEM, null, null, Frequency.NAPI, null, null))).isEmpty();
    }

    @Test
    void validQuantitativeWeeklyHabitHasNoViolations() {
        var request = request(GoalType.MINIMUM, "perc", new BigDecimal("30"), Frequency.HETI_N, 3, null);

        assertThat(invalidFields(request)).isEmpty();
    }

    @Test
    void blankNameIsInvalid() {
        var request = new HabitRequest("  ", null, null, null, GoalType.IGEN_NEM, null, null, Frequency.NAPI,
                null, null, null);

        assertThat(invalidFields(request)).containsExactly("name");
    }

    @Test
    void tooLongNameIsInvalid() {
        var request = new HabitRequest("x".repeat(101), null, null, null, GoalType.IGEN_NEM, null, null,
                Frequency.NAPI, null, null, null);

        assertThat(invalidFields(request)).containsExactly("name");
    }

    @Test
    void missingGoalTypeAndFrequencyAreInvalid() {
        var request = new HabitRequest("Futás", null, null, null, null, null, null, null, null, null, null);

        assertThat(invalidFields(request)).containsExactlyInAnyOrder("goalType", "frequency");
    }

    @Test
    void colorMustBeHexCode() {
        var request = new HabitRequest("Futás", null, null, "zöld", GoalType.IGEN_NEM, null, null, Frequency.NAPI,
                null, null, null);

        assertThat(invalidFields(request)).containsExactly("color");
    }

    @Test
    void quantitativeHabitRequiresUnit() {
        var request = request(GoalType.MAXIMUM, " ", new BigDecimal("2"), Frequency.NAPI, null, null);

        assertThat(invalidFields(request)).containsExactly("unitValid");
    }

    @Test
    void quantitativeHabitRequiresTargetValue() {
        var request = request(GoalType.MINIMUM, "km", null, Frequency.NAPI, null, null);

        assertThat(invalidFields(request)).containsExactly("targetValueValid");
    }

    @Test
    void negativeTargetValueIsInvalid() {
        var request = request(GoalType.MINIMUM, "km", new BigDecimal("-1"), Frequency.NAPI, null, null);

        assertThat(invalidFields(request)).containsExactly("targetValue");
    }

    @Test
    void yesNoHabitDoesNotRequireUnitOrTargetValue() {
        assertThat(invalidFields(request(GoalType.IGEN_NEM, null, null, Frequency.NAPI, null, null))).isEmpty();
    }

    @Test
    void weeklyHabitRequiresTargetPerPeriod() {
        var request = request(GoalType.IGEN_NEM, null, null, Frequency.HETI_N, null, null);

        assertThat(invalidFields(request)).containsExactly("targetPerPeriodValid");
    }

    @Test
    void targetPerPeriodMustBeBetweenOneAndSeven() {
        assertThat(invalidFields(request(GoalType.IGEN_NEM, null, null, Frequency.HETI_N, 0, null)))
                .containsExactly("targetPerPeriod");
        assertThat(invalidFields(request(GoalType.IGEN_NEM, null, null, Frequency.HETI_N, 8, null)))
                .containsExactly("targetPerPeriod");
    }

    @Test
    void specificDaysHabitRequiresAtLeastOneDay() {
        var request = request(GoalType.IGEN_NEM, null, null, Frequency.ADOTT_NAPOKON, null, Set.of());

        assertThat(invalidFields(request)).containsExactly("daysOfWeekValid");
    }

    @Test
    void specificDaysHabitWithDaysIsValid() {
        var request = request(GoalType.IGEN_NEM, null, null, Frequency.ADOTT_NAPOKON, null,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));

        assertThat(invalidFields(request)).isEmpty();
    }

    @Test
    void emptyOptionalFieldsAreValidAndBecomeNull() {
        var request = new HabitRequest("Futás", "", " ", "", GoalType.IGEN_NEM, "", null, Frequency.NAPI, null,
                null, null);

        assertThat(invalidFields(request)).isEmpty();
        assertThat(request.description()).isNull();
        assertThat(request.icon()).isNull();
        assertThat(request.color()).isNull();
        assertThat(request.unit()).isNull();
    }

    @Test
    void missingDaysOfWeekBecomesEmptySet() {
        var request = request(GoalType.IGEN_NEM, null, null, Frequency.NAPI, null, null);

        assertThat(request.daysOfWeek()).isNotNull().isEmpty();
    }

    private static HabitRequest request(GoalType goalType, String unit, BigDecimal targetValue, Frequency frequency,
            Integer targetPerPeriod, Set<DayOfWeek> daysOfWeek) {
        return new HabitRequest("Futás", null, null, null, goalType, unit, targetValue, frequency, targetPerPeriod,
                daysOfWeek, null);
    }

    private static Set<String> invalidFields(HabitRequest request) {
        Set<ConstraintViolation<HabitRequest>> violations = validator.validate(request);
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }
}
