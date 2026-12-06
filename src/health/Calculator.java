package health;

public final class Calculator {
    public record Result(double bmi, String category, double restingCalories, long dailyCalories, double harrisBenedictCalories) {}

    public Result calculate(String sex, int age, double height, double weight, String activity) {
        checkSex(sex);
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

    public Double bodyFatPercent(String sex, double height, Double waist, Double neck, Double hips) {
        checkSex(sex);
        checkRange(height, 100, 250, "Рост: от 100 до 250 см.");
        boolean female = "female".equals(sex);
        if (waist != null) checkCircumference(waist, "Талия US Navy");
        if (neck != null) checkCircumference(neck, "Шея");
        if (female && hips != null) checkCircumference(hips, "Бёдра");
        if (waist == null || neck == null || (female && hips == null)) return null;

        // Коэффициенты US Navy рассчитаны для дюймов, а API принимает сантиметры.
        double difference = (waist - neck + (female ? hips : 0)) / 2.54;
        if (!(difference > 0) || !Double.isFinite(difference)) {
            throw new IllegalArgumentException(female
                    ? "Сумма обхватов талии и бёдер должна быть больше обхвата шеи."
                    : "Обхват талии US Navy должен быть больше обхвата шеи.");
        }
        double logHeight = Math.log10(height / 2.54);
        double percent = female
                ? 163.205 * Math.log10(difference) - 97.684 * logHeight - 78.387
                : 86.010 * Math.log10(difference) - 70.041 * logHeight + 36.76;
        if (!(percent > 0 && percent < 100)) {
            throw new IllegalArgumentException("Для этих замеров формула US Navy даёт результат вне диапазона от 0 до 100 %. Проверьте замеры.");
        }
        return percent;
    }

    private void checkCircumference(double value, String label) {
        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(label + ": обхват должен быть больше 0 см.");
        }
    }

    private void checkSex(String sex) {
        if (!"male".equals(sex) && !"female".equals(sex)) {
            throw new IllegalArgumentException("Выберите пол.");
        }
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
