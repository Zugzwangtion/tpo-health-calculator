import health.Calculator;

/** Небольшая проверка основы проекта. Полный набор тестов для ТПО добавим отдельно. */
public class CalculatorTest {
    private static int passed;

    public static void main(String[] args) {
        Calculator calculator = new Calculator();
        var male = calculator.calculate("male", 25, 175, 70, "low");
        near(70 / (1.75 * 1.75), male.bmi());
        near(1673.75, male.restingCalories());
        near(2009, male.dailyCalories());
        var female = calculator.calculate("female", 25, 175, 70, "low");
        near(1507.75, female.restingCalories());
        near(1724.052, male.harrisBenedictCalories());
        near(1528.783, female.harrisBenedictCalories());
        near(0.5, calculator.waistToHeightRatio(87.5, 175));
        rejects(() -> calculator.waistToHeightRatio(0, 175));
        rejects(() -> calculator.waistToHeightRatio(-80, 175));
        rejects(() -> calculator.waistToHeightRatio(Double.POSITIVE_INFINITY, 175));
        String[] activity = {"low", "light", "moderate", "high"};
        long[] calories = {2009, 2301, 2594, 2887};
        for (int i = 0; i < activity.length; i++) {
            near(calories[i], calculator.calculate("male", 25, 175, 70, activity[i]).dailyCalories());
        }
        double[] boundaries = {18.4999, 18.5, 24.9999, 25, 29.9999, 30};
        String[] categories = {"Недостаточная масса тела", "Нормальная масса тела", "Нормальная масса тела",
                "Избыточная масса тела", "Избыточная масса тела", "Ожирение"};
        for (int i = 0; i < boundaries.length; i++) {
            if (!calculator.category(boundaries[i]).equals(categories[i])) throw new AssertionError("BMI boundary " + boundaries[i]);
            passed++;
        }
        rejects(() -> calculator.calculate("male", 17, 175, 70, "low"));
        rejects(() -> calculator.calculate("male", 101, 175, 70, "low"));
        rejects(() -> calculator.calculate("male", 25, Double.NaN, 70, "low"));
        rejects(() -> calculator.calculate("male", 25, 175, Double.POSITIVE_INFINITY, "low"));
        rejects(() -> calculator.calculate("male", 25, 99.9, 70, "low"));
        rejects(() -> calculator.calculate("male", 25, 250.1, 70, "low"));
        rejects(() -> calculator.calculate("male", 25, 175, 29.9, "low"));
        rejects(() -> calculator.calculate("male", 25, 175, 300.1, "low"));
        rejects(() -> calculator.calculate(null, 25, 175, 70, "low"));
        rejects(() -> calculator.calculate("male", 25, 175, 70, null));
        calculator.calculate("female", 18, 100, 30, "low"); passed++;
        calculator.calculate("male", 100, 250, 300, "high"); passed++;
        System.out.println("Passed: " + passed);
    }

    private static void near(double expected, double actual) {
        if (Math.abs(expected - actual) > 0.000001) throw new AssertionError(expected + " != " + actual);
        passed++;
    }

    private static void rejects(Runnable action) {
        try { action.run(); }
        catch (IllegalArgumentException expected) { passed++; return; }
        throw new AssertionError("Expected validation error");
    }
}
