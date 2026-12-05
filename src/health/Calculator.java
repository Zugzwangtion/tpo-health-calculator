package health;

public final class Calculator {
    public record Result(double bmi, String category, double restingCalories, long dailyCalories, double harrisBenedictCalories) {}

    public Result calculate(String sex, int age, double height, double weight, String activity) {
        if (!"male".equals(sex) && !"female".equals(sex)) {
            throw new IllegalArgumentException("Выберите пол.");
        }
        if (age < 18 || age > 100) throw new IllegalArgumentException("Возраст: целое число от 18 до 100 лет.");
        checkRange(height, 100, 250, "Рост: от 100 до 250 см.");
        checkRange(weight, 30, 300, "Вес: от 30 до 300 кг.");
        double factor = switch (activity == null ? "" : activity) {
            case "low" -> 1.2;
            case "light" -> 1.375;
            case "moderate" -> 1.55;
            case "high" -> 1.725;
            default -> throw new IllegalArgumentException("Выберите уровень активности.");
        };
        double meters = height / 100;
        double bmi = weight / (meters * meters);
        double resting = 10 * weight + 6.25 * height - 5 * age + (sex.equals("male") ? 5 : -161);
        double harrisBenedict = sex.equals("male")
                ? 88.362 + 13.397 * weight + 4.799 * height - 5.677 * age
                : 447.593 + 9.247 * weight + 3.098 * height - 4.330 * age;
        // Категорию определяем до округления, иначе значение у границы попадёт не в ту группу.
        return new Result(bmi, category(bmi), resting, Math.round(resting * factor), harrisBenedict);
    }

    public double waistToHeightRatio(double waist, double height) {
        checkRange(height, 100, 250, "Рост: от 100 до 250 см.");
        if (!Double.isFinite(waist) || waist <= 0) {
            throw new IllegalArgumentException("Обхват талии должен быть больше 0 см.");
        }
        return waist / height;
    }

    public String category(double bmi) {
        if (!Double.isFinite(bmi) || bmi <= 0) throw new IllegalArgumentException("Некорректный ИМТ.");
        if (bmi < 18.5) return "Недостаточная масса тела";
        if (bmi < 25) return "Нормальная масса тела";
        if (bmi < 30) return "Избыточная масса тела";
        return "Ожирение";
    }

    private void checkRange(double value, double min, double max, String message) {
        if (!Double.isFinite(value) || value < min || value > max) throw new IllegalArgumentException(message);
    }
}
