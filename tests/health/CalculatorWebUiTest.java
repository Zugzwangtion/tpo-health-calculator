package health;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalculatorWebUiTest {
    @Mock
    private Calculator calculator;

    @TempDir
    Path browserDirectory;

    private HttpServer server;

    @BeforeEach
    void startFixture() throws IOException {
        server = Server.create(new InetSocketAddress("127.0.0.1", 0), calculator);
    }

    @AfterEach
    void stopFixture() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void showsBmiControlsAndConnectsSlidersWithFields() throws Exception {
        Map<String, String> observed = run("""
                const controls = ['mode-bmi', 'mode-navy', 'units-metric', 'units-imperial',
                  'sex-male', 'sex-female', 'height-input', 'weight-input', 'age-input', 'waist-input',
                  'activity-select', 'height-slider', 'age-slider', 'calculate-button', 'clear-saved-button'];
                const formReady = controls.every(qa => visible(qa) && enabled(qa))
                  && element('mode-bmi-radio').checked && visible('result-placeholder')
                  && !visible('calculation-results');
                input('height-slider', '250');
                input('age-slider', '100');
                const heightFromSlider = value('height-input');
                const ageFromSlider = value('age-input');
                input('height-input', '182');
                input('age-input', '62');
                click('sex-female');
                return { formReady, heightFromSlider, ageFromSlider,
                  heightSlider: value('height-slider'), ageSlider: value('age-slider'),
                  heightLabel: text('height-output'), ageLabel: text('age-output'),
                  heightFigure: element('height-figure-use').getAttribute('href'),
                  ageFigure: element('age-figure-use').getAttribute('href') };
                """);

        assertEquals(Map.of("formReady", "true", "heightFromSlider", "250", "ageFromSlider", "100",
                "heightSlider", "182", "ageSlider", "62", "heightLabel", "182 см", "ageLabel", "62 года",
                "heightFigure", "#woman", "ageFigure", "#elder-woman"), observed);
        verifyNoInteractions(calculator);
    }

    @Test
    void calculatesBmiAndRendersMockedResults() throws Exception {
        when(calculator.calculate("female", 34, 168.0, 61.5, "high"))
                .thenReturn(new Calculator.Result(23.456, "Нормальная масса тела", 1348.7, 2345, 1471.4));

        Map<String, String> observed = run("""
                click('sex-female');
                input('age-input', '34');
                input('height-input', '168');
                input('weight-input', '61.5');
                input('activity-select', 'high');
                await submit();
                return { ...errorState(), bmi: text('bmi-result'), category: text('bmi-category'),
                  activityHint: text('activity-hint'), resting: text('resting-calories-result'),
                  harris: text('harris-benedict-result'), difference: text('bmr-difference-result'),
                  daily: text('daily-calories-result'), fastLoss: text('fast-loss-result'),
                  loss: text('weight-loss-result'), gain: text('weight-gain-result'),
                  waist: visible('waist-result-line') };
                """);

        assertEquals("", observed.get("error"));
        assertEquals("true", observed.get("result"));
        assertEquals("false", observed.get("placeholder"));
        assertEquals("true", observed.get("ready"));
        assertEquals("23,46", observed.get("bmi"));
        assertEquals("Нормальная масса тела", observed.get("category"));
        assertEquals("Интенсивные тренировки 5–6 раз в неделю или тяжёлая физическая работа.",
                observed.get("activityHint"));
        assertEquals("1 349", observed.get("resting"));
        assertEquals("1 471", observed.get("harris"));
        assertEquals("123", observed.get("difference"));
        assertEquals("2 345", observed.get("daily"));
        assertEquals("1 745", observed.get("fastLoss"));
        assertEquals("2 045", observed.get("loss"));
        assertEquals("2 645", observed.get("gain"));
        assertEquals("false", observed.get("waist"));
        verify(calculator, times(1)).calculate("female", 34, 168.0, 61.5, "high");
        verify(calculator).bodyFatPercent("female", 168.0, null, null, null);
        verifyNoMoreInteractions(calculator);
    }

    @Test
    void rendersWaistRatioAndLowCalorieNotice() throws Exception {
        when(calculator.calculate("male", 25, 175.0, 70.0, "low"))
                .thenReturn(new Calculator.Result(24.1, "Нормальная масса тела", 1300, 1450, 1400));
        when(calculator.waistToHeightRatio(87.5, 175.0)).thenReturn(0.536);

        Map<String, String> observed = run("""
                input('waist-input', '87,5');
                await submit();
                return { result: visible('calculation-results'), waistVisible: visible('waist-result-line'),
                  ratio: text('waist-ratio-result'), fastLoss: text('fast-loss-result'),
                  loss: text('weight-loss-result'), note: visible('calorie-goals-note') };
                """);

        assertEquals(Map.of("result", "true", "waistVisible", "true", "ratio", "0,54",
                "fastLoss", "—", "loss", "—", "note", "true"), observed);
        verify(calculator).calculate("male", 25, 175.0, 70.0, "low");
        verify(calculator).waistToHeightRatio(87.5, 175.0);
        verify(calculator).bodyFatPercent("male", 175.0, null, null, null);
        verifyNoMoreInteractions(calculator);
    }

    @Test
    void displaysWaistErrorWithoutShowingPartialBmiResult() throws Exception {
        when(calculator.calculate("male", 25, 175.0, 70.0, "low"))
                .thenReturn(new Calculator.Result(24.1, "Нормальная масса тела", 1300, 1450, 1400));
        String message = "Обхват талии должен быть больше 0 см.";
        when(calculator.waistToHeightRatio(0.0, 175.0)).thenThrow(new IllegalArgumentException(message));

        assertError(message, submitWith("waist-input", "0"));
        verify(calculator).calculate("male", 25, 175.0, 70.0, "low");
        verify(calculator).waistToHeightRatio(0.0, 175.0);
        verifyNoMoreInteractions(calculator);
    }

    @ParameterizedTest(name = "Пустое поле {0}")
    @ValueSource(strings = {"height-input", "weight-input", "age-input"})
    void rejectsEmptyRequiredFieldsBeforeCalculation(String field) throws Exception {
        assertError("Заполните все поля.", submitWith(field, ""));
        verifyNoInteractions(calculator);
    }

    @Test
    void rejectsFractionalAgeBeforeCalculation() throws Exception {
        assertError("Возраст: целое число от 18 до 100 лет.", submitWith("age-input", "25.5"));
        verifyNoInteractions(calculator);
    }

    @Test
    void handlesTextRejectedByNativeNumberField() throws Exception {
        Map<String, String> observed = run("""
                input('height-input', 'abc');
                await submit();
                return { ...errorState(), height: value('height-input') };
                """);

        assertError("Заполните все поля.", observed);
        assertEquals("", observed.get("height"));
        verifyNoInteractions(calculator);
    }

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource({
            "height-input, -1, 25, -1, 70, Рост: от 100 до 250 см.",
            "height-input, 0, 25, 0, 70, Рост: от 100 до 250 см.",
            "height-input, 251, 25, 251, 70, Рост: от 100 до 250 см.",
            "weight-input, -1, 25, 175, -1, Вес: от 30 до 300 кг.",
            "weight-input, 0, 25, 175, 0, Вес: от 30 до 300 кг.",
            "age-input, 17, 17, 175, 70, Возраст: целое число от 18 до 100 лет.",
            "age-input, 101, 101, 175, 70, Возраст: целое число от 18 до 100 лет."
    })
    void displaysOutOfRangeErrors(String field, String input, int age, double height, double weight,
                                   String message) throws Exception {
        when(calculator.calculate("male", age, height, weight, "low"))
                .thenThrow(new IllegalArgumentException(message));

        assertError(message, submitWith(field, input));
        verify(calculator).calculate("male", age, height, weight, "low");
        verifyNoMoreInteractions(calculator);
    }

    @Test
    void recoversFromCalculatorErrorAndUpdatesResultOnRepeatedSubmission() throws Exception {
        when(calculator.calculate("male", 25, 175.0, 70.0, "low"))
                .thenThrow(new IllegalArgumentException("Проверьте параметры расчёта."));
        when(calculator.calculate("male", 25, 175.0, 71.0, "low"))
                .thenReturn(new Calculator.Result(23.15, "Нормальная масса тела", 1400, 2000, 1500));
        when(calculator.calculate("male", 25, 175.0, 72.0, "low"))
                .thenReturn(new Calculator.Result(23.57, "Нормальная масса тела", 1500, 2100, 1600));

        Map<String, String> observed = run("""
                await submit();
                const failure = errorState();
                const weightAfterError = value('weight-input');
                input('weight-input', '71');
                const errorCleared = !visible('validation-error');
                await submit();
                const firstBmi = visible('bmi-result') ? text('bmi-result') : '';
                input('weight-input', '72');
                const oldResultHidden = !visible('calculation-results') && visible('result-placeholder');
                await submit();
                return { ...failure, weightAfterError, errorCleared, firstBmi, oldResultHidden,
                  newBmi: visible('bmi-result') ? text('bmi-result') : '',
                  newDaily: text('daily-calories-result'), errorAfterRetry: visible('validation-error') };
                """);

        assertError("Проверьте параметры расчёта.", observed);
        assertEquals("70", observed.get("weightAfterError"));
        assertEquals("true", observed.get("errorCleared"));
        assertEquals("23,15", observed.get("firstBmi"));
        assertEquals("true", observed.get("oldResultHidden"));
        assertEquals("23,57", observed.get("newBmi"));
        assertEquals("2 100", observed.get("newDaily"));
        assertEquals("false", observed.get("errorAfterRetry"));
        verify(calculator).calculate("male", 25, 175.0, 70.0, "low");
        verify(calculator).calculate("male", 25, 175.0, 71.0, "low");
        verify(calculator).calculate("male", 25, 175.0, 72.0, "low");
        verify(calculator, times(2)).bodyFatPercent("male", 175.0, null, null, null);
        verifyNoMoreInteractions(calculator);
    }

    @Test
    void calculatesMaleNavyWithMeasurementsConvertedFromInches() throws Exception {
        when(calculator.bodyFatPercent("male", 175.26, 88.9, 38.1, null)).thenReturn(19.876);

        Map<String, String> observed = run("""
                click('mode-navy');
                const navyControls = visible('navy-guide') && !visible('height-slider')
                  && !visible('hips-input') && text('navy-waist-label') === 'Живот';
                click('units-imperial');
                input('height-input', '69');
                input('navy-waist-input', '35');
                input('neck-input', '15');
                await submit();
                return { navyControls, heightUnit: text('height-unit'),
                  fat: visible('body-fat-result') ? text('body-fat-result') : '',
                  bmi: visible('bmi-result') };
                """);

        assertEquals(Map.of("navyControls", "true", "heightUnit", "дюйм.", "fat", "19,88 %", "bmi", "false"),
                observed);
        verify(calculator, times(1)).bodyFatPercent("male", 175.26, 88.9, 38.1, null);
        verify(calculator, never()).calculate(anyString(), anyInt(), anyDouble(), anyDouble(), anyString());
        verifyNoMoreInteractions(calculator);
    }

    @Test
    void requestsFemaleNavyHipMeasurementAndRecoversAfterItIsEntered() throws Exception {
        when(calculator.bodyFatPercent("female", 165.0, 75.0, 32.0, null)).thenReturn(null);
        when(calculator.bodyFatPercent("female", 165.0, 75.0, 32.0, 100.0)).thenReturn(28.125);

        Map<String, String> observed = run("""
                click('mode-navy');
                click('sex-female');
                const femaleControls = visible('hips-input') && visible('hips-guide')
                  && text('navy-waist-label') === 'Талия';
                input('height-input', '165');
                input('navy-waist-input', '75');
                input('neck-input', '32');
                await submit();
                const failure = errorState();
                input('hips-input', '100');
                await submit();
                const fat = visible('body-fat-result') ? text('body-fat-result') : '';
                const errorAfterRetry = visible('validation-error');
                click('mode-bmi');
                const bmiControls = visible('height-slider') && !visible('navy-guide')
                  && !visible('calculation-results');
                return { ...failure, femaleControls, fat, errorAfterRetry, bmiControls };
                """);

        assertError("Заполните все обхваты для US Navy.", observed);
        assertEquals("true", observed.get("femaleControls"));
        assertEquals("28,13 %", observed.get("fat"));
        assertEquals("false", observed.get("errorAfterRetry"));
        assertEquals("true", observed.get("bmiControls"));
        verify(calculator).bodyFatPercent("female", 165.0, 75.0, 32.0, null);
        verify(calculator).bodyFatPercent("female", 165.0, 75.0, 32.0, 100.0);
        verifyNoMoreInteractions(calculator);
    }

    @ParameterizedTest(name = "Текст в поле {0}")
    @CsvSource({"navy-waist-input, Талия US Navy: введите число.", "neck-input, Шея: введите число."})
    void rejectsTextInNavyMeasurementsBeforeCalculation(String field, String message) throws Exception {
        Map<String, String> observed = run("""
                click('mode-navy');
                input('navy-waist-input', '90');
                input('neck-input', '38');
                input('%s', 'abc');
                await submit();
                return errorState();
                """.formatted(field));

        assertError(message, observed);
        verifyNoInteractions(calculator);
    }

    @ParameterizedTest(name = "US Navy: живот {0}, шея {1}")
    @CsvSource({
            "0, 38, Талия US Navy: обхват должен быть больше 0 см.",
            "90, -1, Шея: обхват должен быть больше 0 см.",
            "35, 38, Обхват талии US Navy должен быть больше обхвата шеи.",
            "500, 1, Для этих замеров формула US Navy даёт результат вне диапазона от 0 до 100 %. Проверьте замеры."
    })
    void displaysNavyErrorsReportedByCalculator(double waist, double neck, String message) throws Exception {
        when(calculator.bodyFatPercent("male", 175.0, waist, neck, null))
                .thenThrow(new IllegalArgumentException(message));

        Map<String, String> observed = run("""
                click('mode-navy');
                input('navy-waist-input', '%s');
                input('neck-input', '%s');
                await submit();
                return errorState();
                """.formatted(waist, neck));

        assertError(message, observed);
        verify(calculator).bodyFatPercent("male", 175.0, waist, neck, null);
        verifyNoMoreInteractions(calculator);
    }

    @Test
    void restoresSavedInputsAndClearsThemWhenRequested() throws Exception {
        Map<String, String> observed = run("""
                input('height-input', '177.25');
                input('weight-input', '71.3');
                click('units-imperial');
                await openPage();
                const imperialSaved = element('units-imperial-radio').checked;
                const imperialHeight = value('height-input');
                const imperialWeight = value('weight-input');
                click('units-metric');
                const metricHeight = value('height-input');
                const metricWeight = value('weight-input');
                click('clear-saved-button');
                const notice = text('storage-status');
                const resetHeight = value('height-input');
                const resetWeight = value('weight-input');
                await openPage();
                const defaultsSaved = element('units-metric-radio').checked
                  && value('height-input') === '175' && value('weight-input') === '70';
                return { imperialSaved, imperialHeight, imperialWeight, metricHeight, metricWeight,
                  notice, resetHeight, resetWeight, defaultsSaved };
                """);

        assertEquals(Map.of("imperialSaved", "true", "imperialHeight", "70", "imperialWeight", "157",
                "metricHeight", "177.25", "metricWeight", "71.3", "notice", "Сохранённые данные удалены.",
                "resetHeight", "175", "resetWeight", "70", "defaultsSaved", "true"), observed);
        verifyNoInteractions(calculator);
    }

    @Test
    void opensCalculationExplanationsForBothModes() throws Exception {
        Map<String, String> observed = run("""
                click('page-html-body-main-details-summary');
                const bmiOpen = element('page-html-body-main-details').open;
                const formulas = visible('waist-formula') && visible('harris-benedict-formula');
                click('mode-navy');
                click('navy-formula-toggle');
                return { bmiOpen, formulas, navyOpen: element('navy-formula-details').open };
                """);

        assertEquals(Map.of("bmiOpen", "true", "formulas", "true", "navyOpen", "true"), observed);
        verifyNoInteractions(calculator);
    }

    private Map<String, String> run(String actions) throws Exception {
        return LocalBrowser.observe(server, browserDirectory, actions);
    }

    private Map<String, String> submitWith(String field, String input) throws Exception {
        return run("""
                input('%s', '%s');
                await submit();
                return errorState();
                """.formatted(field, input));
    }

    private static void assertError(String message, Map<String, String> observed) {
        assertEquals(message, observed.get("error"));
        assertEquals("false", observed.get("result"));
        assertEquals("true", observed.get("placeholder"));
        assertEquals("true", observed.get("ready"));
    }
}
