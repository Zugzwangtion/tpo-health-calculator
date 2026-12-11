package gui_tests;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.Keys;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.JavascriptExecutor;
import static org.junit.jupiter.api.Assertions.*;
import org.openqa.selenium.chromium.ChromiumDriver;
import java.util.Map;

class GuiTests {

    private BrowserDriver browser;
    private WebDriver driver;

    @BeforeEach
    void openSite() {
        browser = new BrowserDriver();
        driver = browser.getDriver();
        driver.get("https://tpo-health-calculator.onrender.com/");
    }

    @AfterEach
    void closeBrowser() {
        if (browser != null) {
            browser.quit();
        }
    }

    private WebElement element(String qa) {
        return driver.findElement(By.cssSelector("[data-qa='" + qa + "']"));
    }

    // Проверяем начальные значения формы ИМТ.
    @Test
    void GUI_01() {
        assertTrue(element("mode-bmi-radio").isSelected());
        assertTrue(element("units-metric-radio").isSelected());
        assertTrue(element("sex-male").isSelected());

        assertEquals("175", element("height-input").getDomProperty("value"));
        assertEquals("70", element("weight-input").getDomProperty("value"));
        assertEquals("25", element("age-input").getDomProperty("value"));
        assertEquals("low", element("activity-select").getDomProperty("value"));

        var calculate = element("calculate-button");
        assertTrue(calculate.isDisplayed() && calculate.isEnabled());
        assertFalse(element("calculation-results").isDisplayed());
    }

    // Проверяем переключение между вкладками «ИМТ» и «US Navy».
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
        element("weight-input").clear();
        element("weight-input").sendKeys("71.3");

        element("mode-navy").click();
        element("navy-waist-input").sendKeys("90");

        element("mode-bmi").click();
        assertEquals("71.3", element("weight-input").getDomProperty("value"));

        element("mode-navy").click();
        assertEquals("90", element("navy-waist-input").getDomProperty("value"));
    }

    // Проверяем поля и схемы US Navy при смене пола.
    @Test
    void GUI_04() {
        element("mode-navy").click();

        assertTrue(element("neck-input").isDisplayed());
        assertTrue(element("neck-guide").isDisplayed());
        assertEquals("Живот", element("navy-waist-label").getText());
        assertTrue(element("abdomen-tape").isDisplayed());
        assertFalse(element("hips-input").isDisplayed());
        assertFalse(element("hips-guide").isDisplayed());
        element("navy-waist-input").sendKeys("90");

        element("sex-female").click();

        assertEquals("Талия", element("navy-waist-label").getText());
        assertEquals("", element("navy-waist-input").getDomProperty("value"));
        assertTrue(element("waist-tape").isDisplayed());
        assertFalse(element("abdomen-tape").isDisplayed());
        assertTrue(element("hips-input").isDisplayed());
        assertTrue(element("hips-guide").isDisplayed());
        element("navy-waist-input").sendKeys("75");

        element("sex-male").click();

        assertEquals("Живот", element("navy-waist-label").getText());
        assertEquals("", element("navy-waist-input").getDomProperty("value"));
        assertTrue(element("abdomen-tape").isDisplayed());
        assertFalse(element("waist-tape").isDisplayed());
        assertFalse(element("hips-input").isDisplayed());
        assertFalse(element("hips-guide").isDisplayed());
    }

    // Проверяем связь роста с ползунком и смену фигуры в 60 лет.
    @Test
    void GUI_05() {
        var height = element("height-input");
        var heightSlider = element("height-slider");
        height.clear();
        height.sendKeys("180");
        assertEquals("180", heightSlider.getDomProperty("value"));

        heightSlider.sendKeys(Keys.ARROW_UP);
        assertEquals("181", height.getDomProperty("value"));

        var age = element("age-input");
        age.clear();
        age.sendKeys("59");
        assertEquals("#man", element("age-figure-use").getDomAttribute("href"));

        element("age-slider").sendKeys(Keys.ARROW_RIGHT);
        assertEquals("60", age.getDomProperty("value"));
        assertEquals("#elder-man", element("age-figure-use").getDomAttribute("href"));
    }

    // Проверяем подписи возраста, пустые поля и границы ползунков.
    @Test
    void GUI_06() {
        var age = element("age-input");
        var height = element("height-input");

        for (String[] example : new String[][]{
                {"21", "21 год"}, {"22", "22 года"}, {"25", "25 лет"},
                {"31", "31 год"}, {"100", "100 лет"}
        }) {
            age.sendKeys(Keys.chord(Keys.CONTROL, "a"), example[0]);
            assertEquals(example[1], element("age-output").getText());
        }

        height.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        age.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        assertEquals("—", element("height-output").getText());
        assertEquals("—", element("age-output").getText());

        height.sendKeys("99");
        age.sendKeys("101");
        assertEquals("99", height.getDomProperty("value"));
        assertEquals("101", age.getDomProperty("value"));
        assertEquals("100", element("height-slider").getDomProperty("value"));
        assertEquals("100", element("age-slider").getDomProperty("value"));
    }

    // Проверяем подсказки активности и пояснения расчёта на обеих вкладках.
    @Test
    void GUI_07() {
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

            assertEquals(levels[i][0], activity.getDomProperty("value"), "Уровень активности");
            assertEquals(levels[i][1], element("activity-hint").getText(), "Подсказка активности");
        }

        element("page-html-body-main-details-summary").click();
        assertTrue(element("waist-formula").isDisplayed());
        assertTrue(element("body-fat").isDisplayed());

        element("mode-navy").click();
        element("navy-formula-toggle").click();
        assertEquals("true", element("navy-formula-details").getDomProperty("open"));
        assertTrue(element("body-fat").isDisplayed());
    }
    // Проверяем, что при смене единиц исходные значения не теряются.
    @Test
    void GUI_08() {
        var height = element("height-input");
        var weight = element("weight-input");

        height.sendKeys(Keys.chord(Keys.CONTROL, "a"), "177.25");
        weight.sendKeys(Keys.chord(Keys.CONTROL, "a"), "71.3");

        for (int i = 0; i < 5; i++) {
            element("units-imperial").click();
            assertEquals("70", height.getDomProperty("value"));
            assertEquals("157", weight.getDomProperty("value"));

            element("units-metric").click();
            assertEquals("177.25", height.getDomProperty("value"));
            assertEquals("71.3", weight.getDomProperty("value"));
        }
    }

    // Проверяем пересчёт обхватов в дюймы и возврат исходных значений в сантиметрах.
    @Test
    void GUI_09() {
        element("mode-navy").click();
        element("sex-female").click();

        var waist = element("navy-waist-input");
        var neck = element("neck-input");
        var hips = element("hips-input");

        waist.sendKeys("76.2");
        neck.sendKeys("38.1");
        hips.sendKeys("101.6");

        element("units-imperial").click();
        assertEquals("30", waist.getDomProperty("value"));
        assertEquals("15", neck.getDomProperty("value"));
        assertEquals("40", hips.getDomProperty("value"));

        element("units-metric").click();
        assertEquals("76.2", waist.getDomProperty("value"));
        assertEquals("38.1", neck.getDomProperty("value"));
        assertEquals("101.6", hips.getDomProperty("value"));
    }

    // Проверяем пересчёт вручную введённых дюймов и фунтов в сантиметры и килограммы.
    @Test
    void GUI_10() {
        element("units-imperial").click();

        var height = element("height-input");
        var weight = element("weight-input");

        height.sendKeys(Keys.chord(Keys.CONTROL, "a"), "70");
        weight.sendKeys(Keys.chord(Keys.CONTROL, "a"), "154");

        element("units-metric").click();

        assertEquals("177.8", height.getDomProperty("value"));
        assertEquals("69.85322498", weight.getDomProperty("value"));
    }

    // Проверяем, что поля, единицы и замеры сохраняются после перезагрузки.
    @Test
    void GUI_11() {
        element("sex-female").click();
        element("height-input").sendKeys(Keys.chord(Keys.CONTROL, "a"), "180");
        element("weight-input").sendKeys(Keys.chord(Keys.CONTROL, "a"), "72.5");
        element("age-input").sendKeys(Keys.chord(Keys.CONTROL, "a"), "30");
        element("activity-select").sendKeys(Keys.ARROW_DOWN);
        element("waist-input").sendKeys("85");

        element("mode-navy").click();
        element("navy-waist-input").sendKeys("76.2");
        element("neck-input").sendKeys("38.1");
        element("hips-input").sendKeys("101.6");
        element("units-imperial").click();

        driver.navigate().refresh();

        assertTrue(element("mode-bmi-radio").isSelected());
        assertTrue(element("sex-female").isSelected());
        assertTrue(element("units-imperial-radio").isSelected());
        assertEquals("71", element("height-input").getDomProperty("value"));
        assertEquals("160", element("weight-input").getDomProperty("value"));
        assertEquals("30", element("age-input").getDomProperty("value"));
        assertEquals("light", element("activity-select").getDomProperty("value"));
        assertEquals("33", element("waist-input").getDomProperty("value"));

        element("mode-navy").click();
        assertEquals("30", element("navy-waist-input").getDomProperty("value"));
        assertEquals("15", element("neck-input").getDomProperty("value"));
        assertEquals("40", element("hips-input").getDomProperty("value"));
    }

    // Проверяем, что очищенные данные US Navy не возвращаются после перезагрузки.
    @Test
    void GUI_12() {
        element("mode-navy").click();
        element("sex-female").click();
        element("navy-waist-input").sendKeys("75");
        element("neck-input").sendKeys("32");
        element("hips-input").sendKeys("100");
        element("units-imperial").click();

        element("clear-saved-button").click();

        assertTrue(element("mode-navy-radio").isSelected());
        assertEquals("Сохранённые данные удалены.", element("storage-status").getText());
        assertEquals("", element("navy-waist-input").getDomProperty("value"));

        driver.navigate().refresh();

        assertTrue(element("units-metric-radio").isSelected());
        assertTrue(element("sex-male").isSelected());

        element("mode-navy").click();
        assertEquals("", element("navy-waist-input").getDomProperty("value"));
        assertEquals("", element("neck-input").getDomProperty("value"));
        assertEquals("", element("hips-input").getDomProperty("value"));
    }

    // Проверяем, что повреждённая запись не мешает открыть форму.
    @Test
    void GUI_13() {
        ((JavascriptExecutor) driver).executeScript(
                "localStorage.setItem('health-calculator.inputs.v1', '{broken');");

        driver.navigate().refresh();

        assertTrue(element("mode-bmi-radio").isSelected());
        assertTrue(element("units-metric-radio").isSelected());
        assertTrue(element("sex-male").isSelected());
        assertEquals("175", element("height-input").getDomProperty("value"));
        assertEquals("70", element("weight-input").getDomProperty("value"));
        assertEquals("25", element("age-input").getDomProperty("value"));

        element("mode-navy").click();
        assertTrue(element("navy-guide").isDisplayed());
    }

    // Проверяем переключатели с клавиатуры и обе вкладки при ширине 390 px.
    @Test
    void GUI_14() {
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
}