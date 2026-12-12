package healthbdd.steps;

import health.TestServer;
import io.cucumber.java.*;
import io.cucumber.java.en.*;
import org.junit.jupiter.api.Assertions;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.*;
import java.time.Duration;
import java.util.*;

public class HealthCalculatorSteps {
    private WebDriver driver;
    private WebDriverWait wait;
    private static TestServer server;
    private static String baseUrl;

    @BeforeAll
    public static void startServer() throws java.io.IOException {
        baseUrl = System.getProperty("baseUrl", System.getenv("BASE_URL"));
        if (baseUrl == null || baseUrl.isBlank()) {
            server = new TestServer();
            baseUrl = server.url();
        }
    }

    @AfterAll
    public static void stopServer() {
        if (server != null) {
            server.close();
            server = null;
        }
    }

    @Before
    public void start() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless=new","--no-sandbox","--disable-dev-shm-usage","--window-size=1440,1100");
        if (Boolean.parseBoolean(System.getProperty("showBrowser","false"))) options = new ChromeOptions();
        options.addArguments("--no-sandbox","--disable-dev-shm-usage","--window-size=1440,1100");
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(20));
        driver.get(baseUrl);
        ((JavascriptExecutor)driver).executeScript("localStorage.clear(); sessionStorage.clear();");
        driver.navigate().refresh();
        wait.until(d -> d.findElement(By.id("calculator")).isDisplayed());
    }
    @After public void stop(){ if(driver!=null) driver.quit(); }

    private WebElement el(String id){ return driver.findElement(By.id(id)); }
    private void set(String id,String value){
        WebElement e=el(id); e.clear(); e.sendKeys(value);
    }
    private void clickRadio(String name,String value){
        driver.findElement(By.cssSelector("input[name='"+name+"'][value='"+value+"']")).click();
    }
    private String value(String id){ return el(id).getAttribute("value"); }
    private String text(String id){ return el(id).getText().trim(); }
    private void submit(){ el("submit").click(); }
    private void resultVisible() {
        wait.until(d ->el("results").isDisplayed() || el("error").isDisplayed());

        if (el("error").isDisplayed()) {Assertions.fail("Калькулятор вернул ошибку: " + text("error"));
        }
    }
    private void errorVisible(){ wait.until(d -> el("error").isDisplayed()); }
    private String normalized(String s){ return s.replace('\u00a0',' ').replace(',','.').trim(); }

    @Given("открыта чистая сессия калькулятора")
    public void cleanSession(){ Assertions.assertTrue(el("calculator").isDisplayed()); }
    @Given("открыта вкладка {string}")
    public void openTab(String tab){ clickRadio("mode", tab.equals("ИМТ")?"bmi":"navy"); }
    @When("пользователь выбирает вкладку {string}")
    public void chooseTab(String tab){ clickRadio("mode", tab.equals("ИМТ")?"bmi":"navy"); }
    @Then("видны ползунки роста и возраста")
    public void slidersVisible(){
        Assertions.assertTrue(el("visuals").isDisplayed());
        Assertions.assertTrue(el("height-range").isDisplayed()); Assertions.assertTrue(el("age-range").isDisplayed());
    }
    @Then("вместо ползунков видны схемы замеров")
    public void guidesVisible(){
        Assertions.assertTrue(el("navy-guide").isDisplayed());
        Assertions.assertFalse(el("visuals").isDisplayed());
    }
    @Given("выбрана мужская формула US Navy и установлены дюймы")
    public void maleNavyImperial(){ clickRadio("mode","navy"); clickRadio("sex","male"); clickRadio("units","imperial"); }
    @When("пользователь вводит рост {string}, живот {string}, шею {string} и рассчитывает")
    public void enterNavyImperial(String h,String w,String n){
        set("height",h); set("navy-waist",w); set("neck",n); submit();
    }
    @Then("процент жира равен {string}")
    public void bodyFatEquals(String expected){ resultVisible(); Assertions.assertEquals(expected, text("body-fat-percent")); }
    @Given("выбрана женская формула US Navy с ростом {string}, талией {string} и шеей {string}")
    public void femaleNavyPartial(String h,String w,String n){
        clickRadio("mode","navy"); clickRadio("sex","female"); set("height",h); set("navy-waist",w); set("neck",n);
    }
    @When("пользователь отправляет форму без бёдер")
    public void submitWithoutHips(){ submit(); errorVisible(); }
    @Then("приложение просит заполнить все обхваты")
    public void asksAllCircumferences(){ Assertions.assertTrue(text("error").contains("обхваты")); }
    @When("пользователь вводит бёдра {string} и повторяет расчёт")
    public void enterHipsAndRetry(String hips){ set("hips",hips); submit(); }
    @Given("для ИМТ введены мужчина, возраст {string}, рост {string}, вес {string}, небольшая активность")
    public void bmiBase(String age,String height,String weight){
        clickRadio("mode","bmi"); clickRadio("sex","male"); set("age",age); set("height",height); set("weight",weight);
        new Select(el("activity")).selectByValue("light");
    }
    @When("пользователь добавляет талию {string} и рассчитывает")
    public void addWaist(String waist){ set("waist",waist); submit(); }
    @Then("ИМТ на экране равен {string}")
    public void bmiEquals(String expected){ resultVisible(); Assertions.assertEquals(expected,text("bmi")); }
    @Then("WHtR на экране равен {string}")
    public void whtrEquals(String expected){ Assertions.assertEquals(expected,text("waist-ratio")); }
    @Given("для US Navy введены пол {string}, рост {string}, живот или талия {string}, шея {string} и бёдра {string}")
    public void navyBase(String sex,String height,String waist,String neck,String hips){
        clickRadio("mode","navy"); clickRadio("sex",sex.equals("мужчина")?"male":"female");
        set("height",height); set("navy-waist",waist); set("neck",neck);
        if(!hips.equals("-")) set("hips",hips);
    }
    @When("пользователь рассчитывает")
    public void calculate(){ submit(); }
    @Given("открыта вкладка ИМТ с базовыми допустимыми данными")
    public void bmiValid(){ bmiBase("25","175","70"); }
    @When("пользователь устанавливает {string} равным {string}")
    public void setBmiField(String field,String val){
        Map<String,String> ids=Map.of("возраст","age","рост","height","вес","weight");
        set(ids.get(field),val);
    }
    @Then("расчёт выполнен успешно") public void successfulCalculation(){ resultVisible(); }@Then("появляется сообщение об ошибке")
    public void errorShown(){ errorVisible(); Assertions.assertFalse(text("error").isBlank()); }
    @When("пользователь очищает обязательное поле {string} и рассчитывает")
    public void clearRequiredFieldAndCalculate(String field) {
        String id = switch (field) {
            case "рост" -> "height";
            case "вес" -> "weight";
            case "возраст" -> "age";
            default -> throw new IllegalArgumentException("Неизвестное поле: " + field);
        };

        // Очищаем поле с клавиатуры, чтобы страница увидела изменение.
        el(id).sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        submit();
    }
    @When("пользователь вводит в поле {string} значение {string} и рассчитывает")
    public void invalidCircumference(String field,String val){
        Map<String,String> ids=Map.of("живот","navy-waist","шея","neck","талия","navy-waist","бёдра","hips","рост","height");
        set(ids.get(field),val); submit();
    }
    @When("пользователь вводит в поле US Navy {string} значение {string} и рассчитывает")
    public void invalidNavyField(String field,String val){ invalidCircumference(field,val); }
    @Then("сообщение содержит текст {string}")
    public void errorContains(String expected){ errorVisible(); Assertions.assertTrue(text("error").toLowerCase().contains(expected.toLowerCase()),text("error")); }
    @When("пользователь переключает единицы на дюймы и фунты")
    public void switchImperial(){ clickRadio("units","imperial"); }
    @Then("рост отображается как {string}, а вес как {string}")
    public void imperialValues(String h,String w){ Assertions.assertEquals(h,value("height")); Assertions.assertEquals(w,value("weight")); }
    @When("пользователь возвращает сантиметры и килограммы")
    public void switchMetric(){ clickRadio("units","metric"); }
    @Then("восстанавливаются рост {string} и вес {string}")
    public void metricValues(String h,String w){ Assertions.assertEquals(h,value("height")); Assertions.assertEquals(w,value("weight")); }
    @When("пользователь выбирает пол {string}") public void chooseSex(String sex){ clickRadio("sex",sex.equals("женщина")?"female":"male"); } @Then("результаты расчёта не отображаются")
    public void noResults(){ Assertions.assertFalse(el("results").isDisplayed()); }
    @Then("поле {string} скрыто")
    public void fieldHidden(String id){ Assertions.assertFalse(el(id).isDisplayed()); }
    @Then("поле {string} отображается")
    public void fieldShown(String id){ Assertions.assertTrue(el(id).isDisplayed()); }
}
