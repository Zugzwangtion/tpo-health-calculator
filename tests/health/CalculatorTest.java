package health;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CalculatorTest {
    private static final double EPS = 1e-8;
    private final Calculator calculator = new Calculator();

    @ParameterizedTest
    @CsvSource({
        "male,   30, 180, 80, 24.6913580247, 1780,    1853.632",
        "female, 35, 165, 60, 22.0385674931, 1295.25, 1362.033"
    })
    void calculatesBmiAndBothCalorieEstimates(String sex, int age, double height, double weight,
                                              double bmi, double resting, double harris) {
        var result = calculator.calculate(sex, age, height, weight, "low");
        assertEquals(bmi, result.bmi(), EPS);
        assertEquals(resting, result.restingCalories(), EPS);
        assertEquals(harris, result.harrisBenedictCalories(), EPS);
    }

    @ParameterizedTest
    @CsvSource({"low,2136", "light,2448", "moderate,2759", "high,3071"})
    void roundsDailyCaloriesAfterApplyingActivity(String activity, long expected) {
        assertEquals(expected, calculator.calculate("male", 30, 180, 80, activity).dailyCalories());
    }

    @ParameterizedTest
    @CsvSource({
        "18.499, Недостаточная масса тела", "18.5, Нормальная масса тела",
        "24.999, Нормальная масса тела", "25, Избыточная масса тела",
        "29.999, Избыточная масса тела", "30, Ожирение"
    })
    void classifiesBeforeRounding(double bmi, String expected) {
        assertEquals(expected, calculator.category(bmi));
        assertEquals(expected, calculator.calculate("male", 30, 200, bmi * 4, "low").category());
    }

    @ParameterizedTest
    @CsvSource({"18,100,30,30", "100,250,300,48"})
    void acceptsInclusiveLimits(int age, double height, double weight, double bmi) {
        assertEquals(bmi, calculator.calculate("female", age, height, weight, "low").bmi(), EPS);
    }

    @ParameterizedTest
    @CsvSource({"17,180,80", "101,180,80", "30,180,29.99", "30,180,300.01",
                "30,180,NaN", "30,180,Infinity"})
    void rejectsInvalidAgeOrWeight(int age, double height, double weight) {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate("male", age, height, weight, "low"));
    }

    @ParameterizedTest
    @ValueSource(doubles = {99.99, 250.01, Double.NaN, Double.POSITIVE_INFINITY})
    void rejectsInvalidHeight(double height) {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate("male", 30, height, 80, "low"));
        assertThrows(IllegalArgumentException.class, () -> calculator.waistToHeightRatio(90, height));
        assertThrows(IllegalArgumentException.class, () -> calculator.bodyFatPercent("male", height, 90., 38., null));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "unknown")
    void rejectsInvalidSexOrActivity(String value) {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(value, 30, 180, 80, "low"));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate("male", 30, 180, 80, value));
        assertThrows(IllegalArgumentException.class, () -> calculator.bodyFatPercent(value, 180, 90., 38., 100.));
    }

    @Test
    void dividesWaistByHeight() {
        assertEquals(0.475, calculator.waistToHeightRatio(85.5, 180), EPS);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY})
    void rejectsNonPositiveOrNonFiniteValues(double value) {
        assertThrows(IllegalArgumentException.class, () -> calculator.category(value));
        assertThrows(IllegalArgumentException.class, () -> calculator.waistToHeightRatio(value, 180));
        assertThrows(IllegalArgumentException.class, () -> calculator.bodyFatPercent("male", 180, value, 38., null));
        assertThrows(IllegalArgumentException.class, () -> calculator.bodyFatPercent("male", 180, 90., value, null));
        assertThrows(IllegalArgumentException.class, () -> calculator.bodyFatPercent("female", 165, 70., 30., value));
    }

    @ParameterizedTest
    @CsvSource({"male,180,90,38,,19.9271164354", "female,165,70,30,95,26.1563111340"})
    void calculatesNavyPercentFromCentimeters(String sex, double height, Double waist, Double neck,
                                              Double hips, double expected) {
        assertEquals(expected, calculator.bodyFatPercent(sex, height, waist, neck, hips), EPS);
    }

    @ParameterizedTest
    @CsvSource({"male,,38,", "male,90,,", "female,70,30,"})
    void returnsNullForIncompleteMeasurements(String sex, Double waist, Double neck, Double hips) {
        assertNull(calculator.bodyFatPercent(sex, 180, waist, neck, hips));
    }

    @ParameterizedTest
    @CsvSource({"male,38,38,", "male,37,38,", "female,40,90,50", "female,40,91,50",
                "male,39,38,", "male,1000,38,"})
    void rejectsImpossibleNavyMeasurementsOrPercent(String sex, Double waist, Double neck, Double hips) {
        assertThrows(IllegalArgumentException.class, () -> calculator.bodyFatPercent(sex, 180, waist, neck, hips));
    }
}
