package health;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CalculatorTest {
    private static final double DELTA = 0.000001;
    private static final String AGE_ERROR = "Возраст: целое число от 18 до 100 лет.";
    private static final String HEIGHT_ERROR = "Рост: от 100 до 250 см.";
    private static final String WEIGHT_ERROR = "Вес: от 30 до 300 кг.";
    private final Calculator calculator = new Calculator();

    @DisplayName("JUnit-01 — ИМТ и основной обмен")
    @ParameterizedTest
    @CsvSource({"male, 1673.75, 1724.052, 2009", "female, 1507.75, 1528.783, 1809"})
    void JUnit_01(String sex, double mifflin, double harris, long daily) {
        var result = calculator.calculate(sex, 25, 175, 70, "low");
        assertEquals(22.857143, result.bmi(), DELTA);
        assertEquals("Нормальная масса тела", result.category());
        assertEquals(mifflin, result.restingCalories(), DELTA);
        assertEquals(harris, result.harrisBenedictCalories(), DELTA);
        assertEquals(daily, result.dailyCalories());
    }

    @DisplayName("JUnit-02 — Калории для разных уровней активности")
    @ParameterizedTest
    @CsvSource({"light, 2301", "moderate, 2594", "high, 2887"})
    void JUnit_02(String activity, long daily) {
        assertEquals(daily, calculator.calculate("male", 25, 175, 70, activity).dailyCalories());
    }

    @DisplayName("JUnit-03 — Пороги категорий ИМТ")
    @ParameterizedTest
    @CsvSource({
            "18.4999, Недостаточная масса тела",
            "18.5, Нормальная масса тела", "18.5001, Нормальная масса тела",
            "24.9999, Нормальная масса тела",
            "25, Избыточная масса тела", "25.0001, Избыточная масса тела",
            "29.9999, Избыточная масса тела",
            "30, Ожирение", "30.0001, Ожирение"
    })
    void JUnit_03(double bmi, String category) {
        assertEquals(category, calculator.category(bmi));
    }

    @DisplayName("JUnit-04 — Категория до округления ИМТ")
    @Test
    void JUnit_04() {
        var result = calculator.calculate("male", 25, 200, 99.99, "low");
        assertEquals(24.9975, result.bmi(), DELTA);
        assertEquals("Нормальная масса тела", result.category());
    }

    @DisplayName("JUnit-05 — Недопустимый ИМТ")
    @ParameterizedTest
    @ValueSource(doubles = {0, -1, Double.NaN, Double.POSITIVE_INFINITY})
    void JUnit_05(double bmi) {
        var error = assertThrows(IllegalArgumentException.class, () -> calculator.category(bmi));
        assertEquals("Некорректный ИМТ.", error.getMessage());
    }

    @DisplayName("JUnit-06 — Границы возраста, роста и веса")
    @ParameterizedTest
    @CsvSource({
            "17, 175, 70, возраст", "18, 175, 70,", "100, 175, 70,", "101, 175, 70, возраст",
            "25, 99.9, 70, рост", "25, 100, 70,", "25, 250, 70,", "25, 250.1, 70, рост",
            "25, 175, 29.9, вес", "25, 175, 30,", "25, 175, 300,", "25, 175, 300.1, вес"
    })
    void JUnit_06(int age, double height, double weight, String invalidField) {
        if (invalidField == null) {
            assertDoesNotThrow(() -> calculator.calculate("male", age, height, weight, "low"));
            return;
        }

        String expected = switch (invalidField) {
            case "возраст" -> AGE_ERROR;
            case "рост" -> HEIGHT_ERROR;
            case "вес" -> WEIGHT_ERROR;
            default -> throw new AssertionError(invalidField);
        };
        var error = assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate("male", age, height, weight, "low"));
        assertEquals(expected, error.getMessage());
    }

    @DisplayName("JUnit-07 — Недопустимые аргументы расчёта")
    @ParameterizedTest
    @CsvSource({
            "male, NaN, 70, low, Рост: от 100 до 250 см.",
            "male, Infinity, 70, low, Рост: от 100 до 250 см.",
            "male, 175, NaN, low, Вес: от 30 до 300 кг.",
            "male, 175, Infinity, low, Вес: от 30 до 300 кг.",
            ", 175, 70, low, Выберите пол.",
            "'', 175, 70, low, Выберите пол.",
            "unknown, 175, 70, low, Выберите пол.",
            "male, 175, 70, , Выберите уровень активности.",
            "male, 175, 70, '', Выберите уровень активности.",
            "male, 175, 70, unknown, Выберите уровень активности."
    })
    void JUnit_07(String sex, double height, double weight, String activity, String expected) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate(sex, 25, height, weight, activity));
        assertEquals(expected, error.getMessage());
    }

    @DisplayName("JUnit-08 — Отношение талии к росту")
    @Test
    void JUnit_08() {
        assertEquals(0.5, calculator.waistToHeightRatio(87.5, 175), DELTA);
        for (double waist : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            var error = assertThrows(IllegalArgumentException.class,
                    () -> calculator.waistToHeightRatio(waist, 175), "Талия " + waist);
            assertEquals("Обхват талии должен быть больше 0 см.", error.getMessage());
        }
        var error = assertThrows(IllegalArgumentException.class,
                () -> calculator.waistToHeightRatio(87.5, 99));
        assertEquals(HEIGHT_ERROR, error.getMessage());
    }

    @DisplayName("JUnit-09 — US Navy для мужчины")
    @Test
    void JUnit_09() {
        assertEquals(20.784030, calculator.bodyFatPercent("male", 175, 90.0, 38.0, null), DELTA);
        assertEquals(20.784030, calculator.bodyFatPercent("male", 175, 90.0, 38.0, 100.0), DELTA);
    }

    @DisplayName("JUnit-10 — US Navy для женщины")
    @Test
    void JUnit_10() {
        assertEquals(30.236806, calculator.bodyFatPercent("female", 165, 75.0, 32.0, 100.0), DELTA);
    }

    @DisplayName("JUnit-11 — Пропущенные и недопустимые обхваты")
    @Test
    void JUnit_11() {
        assertNull(calculator.bodyFatPercent("male", 175, null, 38.0, null));
        assertNull(calculator.bodyFatPercent("male", 175, 90.0, null, null));
        assertNull(calculator.bodyFatPercent("female", 165, null, 32.0, 100.0));
        assertNull(calculator.bodyFatPercent("female", 165, 75.0, null, 100.0));
        assertNull(calculator.bodyFatPercent("female", 165, 75.0, 32.0, null));

        for (double invalid : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertInvalidCircumference("Талия US Navy", "male", invalid, 38.0, null);
            assertInvalidCircumference("Шея", "male", 90.0, invalid, null);
            assertInvalidCircumference("Талия US Navy", "female", invalid, 32.0, 100.0);
            assertInvalidCircumference("Шея", "female", 75.0, invalid, 100.0);
            assertInvalidCircumference("Бёдра", "female", 75.0, 32.0, invalid);
        }
    }

    @DisplayName("JUnit-12 — Нулевая или отрицательная разность обхватов")
    @ParameterizedTest
    @CsvSource({
            "male, 38, 38, , Обхват талии US Navy должен быть больше обхвата шеи.",
            "male, 37, 38, , Обхват талии US Navy должен быть больше обхвата шеи.",
            "female, 10, 30, 20, Сумма обхватов талии и бёдер должна быть больше обхвата шеи.",
            "female, 10, 31, 20, Сумма обхватов талии и бёдер должна быть больше обхвата шеи."
    })
    void JUnit_12(String sex, Double waist, Double neck, Double hips, String expected) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> calculator.bodyFatPercent(sex, 175, waist, neck, hips));
        assertEquals(expected, error.getMessage());
    }

    @DisplayName("JUnit-13 — Процент жира вне диапазона")
    @ParameterizedTest
    @ValueSource(doubles = {39, 1000})
    void JUnit_13(double waist) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> calculator.bodyFatPercent("male", 175, waist, 38.0, null));
        assertEquals("Для этих замеров формула US Navy даёт результат вне диапазона от 0 до 100 %. Проверьте замеры.",
                error.getMessage());
    }

    @DisplayName("JUnit-14 — Недопустимые аргументы US Navy")
    @Test
    void JUnit_14() {
        var sexError = assertThrows(IllegalArgumentException.class,
                () -> calculator.bodyFatPercent("unknown", 175, 90.0, 38.0, null));
        assertEquals("Выберите пол.", sexError.getMessage());

        var heightError = assertThrows(IllegalArgumentException.class,
                () -> calculator.bodyFatPercent("male", 99, 90.0, 38.0, null));
        assertEquals(HEIGHT_ERROR, heightError.getMessage());

        var overflowError = assertThrows(IllegalArgumentException.class,
                () -> calculator.bodyFatPercent("female", 165, Double.MAX_VALUE, 32.0, Double.MAX_VALUE));
        assertEquals("Сумма обхватов талии и бёдер должна быть больше обхвата шеи.",
                overflowError.getMessage());
    }

    private void assertInvalidCircumference(String field, String sex, Double waist, Double neck, Double hips) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> calculator.bodyFatPercent(sex, 175, waist, neck, hips),
                () -> sex + ", талия " + waist + ", шея " + neck + ", бёдра " + hips);
        assertEquals(field + ": обхват должен быть больше 0 см.", error.getMessage());
    }
}
