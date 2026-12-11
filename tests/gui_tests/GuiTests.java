package gui_tests;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chromium.ChromiumDriver;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.interactions.WheelInput.ScrollOrigin;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GuiTests {

    private static final String SITE = "https://tpo-health-calculator.onrender.com/";

    private BrowserDriver browser;
    private WebDriver driver;

    @BeforeEach
    void openSite() {
        browser = new BrowserDriver();
        driver = browser.getDriver();
        driver.get(SITE);
    }

    @AfterEach
    void closeBrowser() {
        if (browser != null) {
            browser.quit();
        }
    }

    // Проверяем начальные значения формы ИМТ.
    @Test
    void GUI_01() {
        assertTrue(element("mode-bmi-radio").isSelected());
        assertTrue(element("units-metric-radio").isSelected());
        assertTrue(element("sex-male").isSelected());

        assertEquals("175", value("height-input"));
        assertEquals("70", value("weight-input"));
        assertEquals("25", value("age-input"));
        assertEquals("low", value("activity-select"));

        var calculate = element("calculate-button");
        assertTrue(calculate.isDisplayed() && calculate.isEnabled());
        assertFalse(element("calculation-results").isDisplayed());
    }

    // Проверяем переключение между ИМТ и US Navy.
    @Test
    void GUI_02() {
        var height = element("height-slider");
        var age = element("age-slider");
        var guide = element("navy-guide");

        assertTrue(height.isDisplayed());
        assertTrue(age.isDisplayed());
        assertFalse(guide.isDisplayed());

        element("mode-navy").click();
        assertFalse(height.isDisplayed());
        assertFalse(age.isDisplayed());
        assertTrue(guide.isDisplayed());

        element("mode-bmi").click();
        assertTrue(height.isDisplayed());
        assertTrue(age.isDisplayed());
        assertFalse(guide.isDisplayed());
    }

    // Проверяем, что введённые значения сохраняются при смене вкладки.
    @Test
    void GUI_03() {
        setValue("weight-input", "71.3");

        element("mode-navy").click();
        setValue("navy-waist-input", "90");

        element("mode-bmi").click();
        assertEquals("71.3", value("weight-input"));

        element("mode-navy").click();
        assertEquals("90", value("navy-waist-input"));
    }

    // Проверяем переключение с клавиатуры и обе вкладки при ширине 390 px.
    @Test
    void GUI_04() {
        ((ChromiumDriver) driver).executeCdpCommand("Emulation.setDeviceMetricsOverride",
                Map.of("width", 390, "height", 844, "deviceScaleFactor", 1, "mobile", false));

        var js = (JavascriptExecutor) driver;
        String fitsScreen = "return document.documentElement.scrollWidth <= window.innerWidth;";
        assertEquals(390L, js.executeScript("return window.innerWidth;"));

        assertTrue(element("height-input").isDisplayed());
        assertTrue(element("calculate-button").isDisplayed());
        assertEquals(true, js.executeScript(fitsScreen));

        element("mode-bmi-radio").sendKeys(Keys.ARROW_RIGHT);
        assertTrue(element("mode-navy-radio").isSelected());
        assertTrue(element("navy-guide").isDisplayed());
        assertTrue(element("neck-input").isDisplayed());
        assertTrue(element("calculate-button").isDisplayed());
        assertEquals(true, js.executeScript(fitsScreen));

        element("units-metric-radio").sendKeys(Keys.ARROW_RIGHT);
        assertTrue(element("units-imperial-radio").isSelected());
    }

    // Проверяем поля и схемы US Navy при смене пола.
    @Test
    void GUI_05() {
        element("mode-navy").click();

        assertTrue(element("neck-input").isDisplayed());
        assertTrue(element("neck-guide").isDisplayed());
        assertEquals("Живот", element("navy-waist-label").getText());
        assertTrue(element("abdomen-tape").isDisplayed());
        assertFalse(element("hips-input").isDisplayed());
        assertFalse(element("hips-guide").isDisplayed());
        setValue("navy-waist-input", "90");

        element("sex-female").click();

        assertEquals("Талия", element("navy-waist-label").getText());
        assertEquals("", value("navy-waist-input"));
        assertTrue(element("waist-tape").isDisplayed());
        assertFalse(element("abdomen-tape").isDisplayed());
        assertTrue(element("hips-input").isDisplayed());
        assertTrue(element("hips-guide").isDisplayed());
        setValue("navy-waist-input", "75");

        element("sex-male").click();

        assertEquals("Живот", element("navy-waist-label").getText());
        assertEquals("", value("navy-waist-input"));
        assertTrue(element("abdomen-tape").isDisplayed());
        assertFalse(element("waist-tape").isDisplayed());
        assertFalse(element("hips-input").isDisplayed());
        assertFalse(element("hips-guide").isDisplayed());
    }

    // Проверяем, что фигуры роста и возраста меняются при выборе пола.
    @Test
    void GUI_06() {
        var heightFigure = element("height-figure-use");
        var ageFigure = element("age-figure-use");

        assertEquals("#man", heightFigure.getDomAttribute("href"));
        assertEquals("#man", ageFigure.getDomAttribute("href"));

        element("sex-female").click();
        assertEquals("#woman", heightFigure.getDomAttribute("href"));
        assertEquals("#woman", ageFigure.getDomAttribute("href"));

        element("sex-male").click();
        assertEquals("#man", heightFigure.getDomAttribute("href"));
        assertEquals("#man", ageFigure.getDomAttribute("href"));
    }

    // Проверяем связь роста с ползунком и смену фигуры в 60 лет.
    @Test
    void GUI_07() {
        setValue("height-input", "180");
        assertEquals("180", value("height-slider"));

        element("height-slider").sendKeys(Keys.ARROW_UP);
        assertEquals("181", value("height-input"));

        setValue("age-input", "59");
        assertEquals("#man", element("age-figure-use").getDomAttribute("href"));

        element("age-slider").sendKeys(Keys.ARROW_RIGHT);
        assertEquals("60", value("age-input"));
        assertEquals("#elder-man", element("age-figure-use").getDomAttribute("href"));
    }

    // Проверяем подписи возраста, пустые поля и границы ползунков.
    @Test
    void GUI_08() {
        String[][] ages = {
                {"21", "21 год"}, {"22", "22 года"}, {"25", "25 лет"},
                {"31", "31 год"}, {"100", "100 лет"}
        };

        for (String[] age : ages) {
            setValue("age-input", age[0]);
            assertEquals(age[1], element("age-output").getText());
        }

        element("height-input").sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        element("age-input").sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        assertEquals("—", element("height-output").getText());
        assertEquals("—", element("age-output").getText());

        setValue("height-input", "99");
        setValue("age-input", "101");
        assertEquals("99", value("height-input"));
        assertEquals("101", value("age-input"));
        assertEquals("100", value("height-slider"));
        assertEquals("100", value("age-slider"));
    }

    // Проверяем изменение числа колесом мыши в активном поле.

    @Test
    void GUI_09() {
        for (String qa : new String[]{"height-input", "weight-input", "age-input"}) {
            var field = element(qa);
            field.click();

            double initial = Double.parseDouble(field.getDomProperty("value"));
            double step = Double.parseDouble(field.getDomAttribute("step"));
            var origin = ScrollOrigin.fromElement(field);

            new Actions(driver).scrollFromOrigin(origin, 0, -100).perform();
            assertEquals(initial + step, Double.parseDouble(field.getDomProperty("value")),
                    0.000001, qa + ": колесо вверх");

            new Actions(driver).scrollFromOrigin(origin, 0, 100).perform();
            assertEquals(initial, Double.parseDouble(field.getDomProperty("value")),
                    0.000001, qa + ": колесо вниз");
        }
    }

    // Перетаскиваем ползунки мышью и сверяем числа в полях.
    @Test
    void GUI_10() {
        // Ставим оба бегунка на середину шкалы, чтобы начать перетаскивание с центра.
        setValue("height-input", "175");
        setValue("age-input", "59");

        String initialHeight = value("height-slider");
        new Actions(driver).dragAndDropBy(element("height-slider"), 0, -25).perform();
        String newHeight = value("height-slider");
        assertNotEquals(initialHeight, newHeight, "Ползунок роста должен сдвинуться");
        assertEquals(newHeight, value("height-input"));

        String initialAge = value("age-slider");
        new Actions(driver).dragAndDropBy(element("age-slider"), 40, 0).perform();
        String newAge = value("age-slider");
        assertNotEquals(initialAge, newAge, "Ползунок возраста должен сдвинуться");
        assertEquals(newAge, value("age-input"));
    }

    // Проверяем, что при смене единиц исходные значения не теряются.
    @Test
    void GUI_11() {
        setValue("height-input", "177.25");
        setValue("weight-input", "71.3");

        for (int i = 0; i < 5; i++) {
            element("units-imperial").click();
            assertEquals("70", value("height-input"));
            assertEquals("157", value("weight-input"));

            element("units-metric").click();
            assertEquals("177.25", value("height-input"));
            assertEquals("71.3", value("weight-input"));
        }
    }

    // Проверяем смену единиц для обхватов в женском режиме US Navy.
    @Test
    void GUI_12() {
        element("mode-navy").click();
        element("sex-female").click();

        setValue("navy-waist-input", "76.2");
        setValue("neck-input", "38.1");
        setValue("hips-input", "101.6");

        element("units-imperial").click();
        assertEquals("30", value("navy-waist-input"));
        assertEquals("15", value("neck-input"));
        assertEquals("40", value("hips-input"));

        element("units-metric").click();
        assertEquals("76.2", value("navy-waist-input"));
        assertEquals("38.1", value("neck-input"));
        assertEquals("101.6", value("hips-input"));
    }

    // Проверяем пересчёт вручную введённых дюймов и фунтов.
    @Test
    void GUI_13() {
        element("units-imperial").click();
        setValue("height-input", "70");
        setValue("weight-input", "154");

        element("units-metric").click();
        assertEquals("177.8", value("height-input"));
        assertEquals("69.85322498", value("weight-input"));
    }

    // Проверяем восстановление полей, единиц и замеров после перезагрузки.
    @Test
    void GUI_14() {
        element("sex-female").click();
        setValue("height-input", "180");
        setValue("weight-input", "72.5");
        setValue("age-input", "30");
        element("activity-select").sendKeys(Keys.ARROW_DOWN);
        setValue("waist-input", "85");

        element("mode-navy").click();
        setValue("navy-waist-input", "76.2");
        setValue("neck-input", "38.1");
        setValue("hips-input", "101.6");
        element("units-imperial").click();

        driver.navigate().refresh();

        assertTrue(element("mode-bmi-radio").isSelected());
        assertTrue(element("sex-female").isSelected());
        assertTrue(element("units-imperial-radio").isSelected());
        assertEquals("71", value("height-input"));
        assertEquals("160", value("weight-input"));
        assertEquals("30", value("age-input"));
        assertEquals("light", value("activity-select"));
        assertEquals("33", value("waist-input"));

        element("mode-navy").click();
        assertEquals("30", value("navy-waist-input"));
        assertEquals("15", value("neck-input"));
        assertEquals("40", value("hips-input"));
    }

    // Проверяем, что очищенные данные не возвращаются после перезагрузки.
    @Test
    void GUI_15() {
        element("mode-navy").click();
        element("sex-female").click();
        setValue("navy-waist-input", "75");
        setValue("neck-input", "32");
        setValue("hips-input", "100");
        element("units-imperial").click();

        element("clear-saved-button").click();

        assertTrue(element("mode-navy-radio").isSelected());
        assertEquals("Сохранённые данные удалены.", element("storage-status").getText());
        assertEquals("", value("navy-waist-input"));

        driver.navigate().refresh();

        assertTrue(element("units-metric-radio").isSelected());
        assertTrue(element("sex-male").isSelected());

        element("mode-navy").click();
        assertEquals("", value("navy-waist-input"));
        assertEquals("", value("neck-input"));
        assertEquals("", value("hips-input"));
    }

    // Проверяем, что испорченная запись не мешает открыть форму.
    @Test
    void GUI_16() {
        ((JavascriptExecutor) driver).executeScript(
                "localStorage.setItem('health-calculator.inputs.v1', '{broken');");

        driver.navigate().refresh();

        assertTrue(element("mode-bmi-radio").isSelected());
        assertTrue(element("units-metric-radio").isSelected());
        assertTrue(element("sex-male").isSelected());
        assertEquals("175", value("height-input"));
        assertEquals("70", value("weight-input"));
        assertEquals("25", value("age-input"));

        element("mode-navy").click();
        assertTrue(element("navy-guide").isDisplayed());
    }

    // Проверяем подсказки активности и пояснения расчёта на обеих вкладках.
    @Test
    void GUI_17() {
        var activity = element("activity-select");
        String[][] levels = {
                {"low", "Сидячий образ жизни, мало движения и нет регулярных тренировок."},
                {"light", "Сидячая работа, прогулки и 1–2 лёгкие тренировки в неделю."},
                {"moderate", "Около 3 тренировок в неделю или активная работа с постоянным движением."},
                {"high", "Интенсивные тренировки 5–6 раз в неделю или тяжёлая физическая работа."}
        };

        for (int i = 0; i < levels.length; i++) {
            if (i > 0) {
                activity.sendKeys(Keys.ARROW_DOWN);
            }

            assertEquals(levels[i][0], value("activity-select"));
            assertEquals(levels[i][1], element("activity-hint").getText());
        }

        element("page-html-body-main-details-summary").click();
        assertTrue(element("waist-formula").isDisplayed());
        assertTrue(element("body-fat").isDisplayed());

        element("mode-navy").click();
        element("navy-formula-toggle").click();
        assertEquals("true", element("navy-formula-details").getDomProperty("open"));
        assertTrue(element("body-fat").isDisplayed());
    }

    // Нажимаем каждую ссылку в пояснении и проверяем адрес после перехода.
    @Test
    void GUI_18() {
        String[][] links = {
                {"Категории ИМТ", "https://www.nhlbi.nih.gov/calculate-your-bmi"},
                {"Формула Миффлина — Сан Жеора", "https://pubmed.ncbi.nlm.nih.gov/2305711/"},
                {"Формула Харриса — Бенедикта", "https://pubmed.ncbi.nlm.nih.gov/6741850/"},
                {"Измерение талии", "https://www.nhs.uk/health-assessment-tools/calculate-your-waist-to-height-ratio"},
                {"Снижение веса", "https://www.nhs.uk/better-health/lose-weight/calorie-counting/"},
                {"Набор веса", "https://www.nhs.uk/live-well/healthy-weight/managing-your-weight/healthy-ways-to-gain-weight/"}
        };

        for (String[] link : links) {
            driver.get(SITE);
            element("page-html-body-main-details-summary").click();

            element("page-html-body-main-details").findElement(By.linkText(link[0])).click();

            assertEquals(link[1], driver.getCurrentUrl(), "Переход по ссылке «" + link[0] + "»");
        }
    }

    private WebElement element(String qa) {
        return driver.findElement(By.cssSelector("[data-qa='" + qa + "']"));
    }

    private String value(String qa) {
        return element(qa).getDomProperty("value");
    }

    private void setValue(String qa, String text) {
        element(qa).sendKeys(Keys.chord(Keys.CONTROL, "a"), text);
    }
}