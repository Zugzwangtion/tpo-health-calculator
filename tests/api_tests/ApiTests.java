package api_tests;

import health.TestServer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.json.Json;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ApiTests {

    //адрес
    private static TestServer server;
    private static URI calculateUrl;

    @BeforeAll
    static void startServer() throws java.io.IOException {
        server = new TestServer();
        calculateUrl = URI.create(server.url() + "/api/calculate");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) server.close();
    }

    //базовый запрос
    private static final String BASE_FORM =
            "sex=male&age=25&height=175&weight=70&activity=low";

    //объект клиента для отправки сообщений
    private final HttpClient client = HttpClient.newHttpClient();

    //метод для пост запросов
    private HttpResponse<String> postCalculate(String body) throws Exception {
        var request = HttpRequest.newBuilder(calculateUrl)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        return client.send(request, HttpResponse.BodyHandlers.ofString()); //отправляет сформированный запрос
        //а ретерн возвращает ответ сервера в виде строки
    }
    //создаается кортеж из тела ответа с помощью мап вида (ключ: значение)
    private Map<?, ?> parseJson(HttpResponse<String> response) {
        return new Json().toType(response.body(), Map.class);
    }

    private double number(Map<?, ?> result, String field) {
        return assertInstanceOf(Number.class, result.get(field), field).doubleValue();
        //гет достает значение по ключу (второй аргумент - то что проверяется)
        //нумбер класс - то какой тип ожидаем, а третее поле - то что показываем при падении теста
    }


    // Проверяем ответ API на обычный расчёт ИМТ без обхватов.
    @Test
    void API_01() throws Exception {
        var response = postCalculate(BASE_FORM);
        assertEquals(200, response.statusCode(), response.body());

        var result = parseJson(response);
        assertEquals(22.85714286, number(result, "bmi"), 0.00000001);
        assertEquals("Нормальная масса тела", result.get("category"));
        assertEquals(1673.75, number(result, "restingCalories"), 0.0001);
        assertEquals(1724.052, number(result, "harrisBenedictCalories"), 0.0001);
        assertEquals(2009.0, number(result, "dailyCalories"));

        //Проверяем, что сервер сделал с необязательными обхватами
        assertTrue(result.containsKey("waistToHeightRatio"));
        assertNull(result.get("waistToHeightRatio"));
        assertTrue(result.containsKey("bodyFatPercent"));
        assertNull(result.get("bodyFatPercent"));
    }

    // Проверяем талию с точкой, запятой, пробелами и пустым значением.
    @Test
    void API_02() throws Exception {
        for (String waist : new String[]{"87.5", "87,5", " 87,5 ", ""}) {
            String body = BASE_FORM + "&waist="
                    + URLEncoder.encode(waist, StandardCharsets.UTF_8);

            var response = postCalculate(body);
            assertEquals(200, response.statusCode(), "waist=[" + waist + "]: " + response.body());

            var result = parseJson(response);
            assertTrue(result.containsKey("waistToHeightRatio"));

            if (waist.isEmpty()) {
                assertNull(result.get("waistToHeightRatio"));
            } else {
                assertEquals(0.5, number(result, "waistToHeightRatio"), 0.000001);
            }
        }
    }

    // Проверяем границу обхвата талии: положительное значение, ноль и минус.
    @Test
    void API_03() throws Exception {
        for (String waist : new String[]{"0.1", "0", "-0.1"}) {
            var response = postCalculate(BASE_FORM + "&waist=" + waist);
            boolean positive = waist.equals("0.1");

            assertEquals(positive ? 200 : 400, response.statusCode(),
                    "waist=[" + waist + "]: " + response.body());

            var result = parseJson(response);

            if (positive) {
                assertEquals(0.1 / 175, number(result, "waistToHeightRatio"), 0.00000001);
            } else {
                assertEquals("Обхват талии должен быть больше 0 см.", result.get("error"));
            }
        }
    }

    // Проверяем расчёт процента жира по US Navy для мужчины.
    @Test
    void API_04() throws Exception {
        var response = postCalculate("mode=navy&sex=male&height=175&navyWaist=90&neck=38");
        assertEquals(200, response.statusCode(), response.body());

        var result = parseJson(response);
        assertEquals(1, result.size());
        assertEquals(20.784030, number(result, "bodyFatPercent"), 0.000001);
    }


    // Проверяем расчёт процента жира по US Navy для женщины.
    @Test
    void API_05() throws Exception {
        var response = postCalculate("mode=navy&sex=female&height=165&navyWaist=75&neck=32&hips=100");
        assertEquals(200, response.statusCode(), response.body());

        var result = parseJson(response);
        assertEquals(1, result.size());
        assertEquals(30.236806, number(result, "bodyFatPercent"), 0.000001);
    }

    // Проверяем ошибку US Navy, если не хватает обязательного замера.
    @Test
    void API_06() throws Exception {
        String[] forms = {
                "mode=navy&sex=female&height=165&navyWaist=75&neck=32",
                "mode=navy&sex=male&height=175&navyWaist=90",
                "mode=navy&sex=male&height=175&neck=38"
        };

        for (String form : forms) {
            var response = postCalculate(form);
            assertEquals(400, response.statusCode(), response.body());

            var result = parseJson(response);
            assertEquals("Заполните все обхваты для US Navy.", result.get("error"), form);
        }
    }

    // Проверяем процент жира в обычном ответе ИМТ без бёдер и с полным набором замеров.
    @Test
    void API_07() throws Exception {
        String form = "sex=female&age=25&height=165&weight=70&activity=low"
                + "&navyWaist=75&neck=32";

        var withoutHips = postCalculate(form);
        assertEquals(200, withoutHips.statusCode(), withoutHips.body());

        var partialResult = parseJson(withoutHips);
        assertTrue(partialResult.containsKey("bmi"));
        assertTrue(partialResult.containsKey("bodyFatPercent"));
        assertNull(partialResult.get("bodyFatPercent"));

        var withHips = postCalculate(form + "&hips=100");
        assertEquals(200, withHips.statusCode(), withHips.body());

        var fullResult = parseJson(withHips);
        assertTrue(fullResult.containsKey("bmi"));
        assertEquals(30.236806, number(fullResult, "bodyFatPercent"), 0.000001);
    }

    // Проверяем ошибки US Navy при нулевом обхвате шеи и равных обхватах.
    @Test
    void API_08() throws Exception {
        String base = "mode=navy&sex=male&height=175";

        var zeroNeck = postCalculate(base + "&navyWaist=90&neck=0");
        assertEquals(400, zeroNeck.statusCode(), zeroNeck.body());
        assertEquals("Шея: обхват должен быть больше 0 см.", parseJson(zeroNeck).get("error"));

        var equalMeasurements = postCalculate(base + "&navyWaist=38&neck=38");
        assertEquals(400, equalMeasurements.statusCode(), equalMeasurements.body());
        assertEquals("Обхват талии US Navy должен быть больше обхвата шеи.",
                parseJson(equalMeasurements).get("error"));
    }

    // Проверяем возраст на границах допустимого диапазона и рядом с ними.
    @Test
    void API_09() throws Exception {
        int[][] cases = {{17, 400}, {18, 200}, {19, 200}, {99, 200}, {100, 200}, {101, 400}};

        for (int[] testCase : cases) {
            int age = testCase[0];
            int expectedStatus = testCase[1];
            var response = postCalculate(BASE_FORM.replace("age=25", "age=" + age));

            assertEquals(expectedStatus, response.statusCode(), "Возраст " + age + ": " + response.body());

            if (expectedStatus == 400) {
                assertEquals("Возраст: целое число от 18 до 100 лет.",
                        parseJson(response).get("error"), "Возраст " + age);
            }
        }
    }

    // Проверяем рост на границах допустимого диапазона и рядом с ними.
    @Test
    void API_10() throws Exception {
        for (String height : new String[]{"99.9", "100", "100.1", "249.9", "250", "250.1"}) {
            int expectedStatus = height.equals("99.9") || height.equals("250.1") ? 400 : 200;
            var response = postCalculate(BASE_FORM.replace("height=175", "height=" + height));

            assertEquals(expectedStatus, response.statusCode(), "Рост " + height + ": " + response.body());

            if (expectedStatus == 400) {
                assertEquals("Рост: от 100 до 250 см.", parseJson(response).get("error"), "Рост " + height);
            }
        }
    }

    // Проверяем вес на границах допустимого диапазона и рядом с ними.
    @Test
    void API_11() throws Exception {
        for (String weight : new String[]{"29.9", "30", "30.1", "299.9", "300", "300.1"}) {
            int expectedStatus = weight.equals("29.9") || weight.equals("300.1") ? 400 : 200;
            var response = postCalculate(BASE_FORM.replace("weight=70", "weight=" + weight));

            assertEquals(expectedStatus, response.statusCode(), "Вес " + weight + ": " + response.body());

            if (expectedStatus == 400) {
                assertEquals("Вес: от 30 до 300 кг.", parseJson(response).get("error"), "Вес " + weight);
            }
        }
    }

    // Проверяем ошибку, когда обязательное поле пропущено или оставлено пустым.
    @Test
    void API_12() throws Exception {
        for (String field : BASE_FORM.split("&")) {
            String name = field.substring(0, field.indexOf('='));
            String withoutField = BASE_FORM.replace(field + "&", "").replace("&" + field, "");
            String emptyField = BASE_FORM.replace(field, name + "=");

            for (String form : new String[]{withoutField, emptyField}) {
                var response = postCalculate(form);

                assertEquals(400, response.statusCode(), form + ": " + response.body());
                assertEquals("Заполните все поля.", parseJson(response).get("error"), form);
            }
        }
    }

    // Проверяем, что API отклоняет возраст, рост и вес в неверном формате.
    @Test
    void API_13() throws Exception {
        String[][] cases = {
                {"age=25", "age=25.5", "Возраст: целое число от 18 до 100 лет."},
                {"height=175", "height=1e2", "Рост: введите число."},
                {"weight=70", "weight=NaN", "Вес: введите число."}
        };

        for (String[] testCase : cases) {
            var response = postCalculate(BASE_FORM.replace(testCase[0], testCase[1]));

            assertEquals(400, response.statusCode(), testCase[1] + ": " + response.body());
            assertEquals(testCase[2], parseJson(response).get("error"), testCase[1]);
        }
    }

    // Проверяем ошибки при неизвестном поле и уровне активности.
    @Test
    void API_14() throws Exception {
        var unknownSex = postCalculate(BASE_FORM.replace("sex=male", "sex=unknown"));
        assertEquals(400, unknownSex.statusCode(), unknownSex.body());
        assertEquals("Выберите пол.", parseJson(unknownSex).get("error"));

        var unknownActivity = postCalculate(BASE_FORM.replace("activity=low", "activity=unknown"));
        assertEquals(400, unknownActivity.statusCode(), unknownActivity.body());
        assertEquals("Выберите уровень активности.", parseJson(unknownActivity).get("error"));
    }

    // Проверяем ошибки при повторе поля и при отправке поля без знака «=».
    @Test
    void API_15() throws Exception {
        var duplicate = postCalculate(BASE_FORM + "&height=180");
        assertEquals(400, duplicate.statusCode(), duplicate.body());
        assertEquals("Поле передано несколько раз.", parseJson(duplicate).get("error"));

        var malformed = postCalculate(BASE_FORM + "&waist");
        assertEquals(400, malformed.statusCode(), malformed.body());
        assertEquals("Некорректный формат формы.", parseJson(malformed).get("error"));
    }

    // Проверяем ответ API на неверный HTTP-метод и неизвестный путь.
    @Test
    void API_16() throws Exception {
        var getRequest = HttpRequest.newBuilder(calculateUrl).GET().build();
        var getResponse = client.send(getRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(405, getResponse.statusCode(), getResponse.body());
        assertEquals("POST", getResponse.headers().firstValue("Allow").orElse(""));

        var wrongPathRequest = HttpRequest.newBuilder(calculateUrl.resolve("/api/calculate/other"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(BASE_FORM))
                .build();

        var wrongPathResponse = client.send(wrongPathRequest, HttpResponse.BodyHandlers.ofString());
        assertEquals(404, wrongPathResponse.statusCode(), wrongPathResponse.body());
    }

    // Проверяем, какие значения Content-Type принимает API расчёта.
    @Test
    void API_17() throws Exception {
        String[] contentTypes = {
                "application/json",
                null,
                "application/x-www-form-urlencoded; charset=UTF-8"
        };
        int[] expectedStatuses = {415, 415, 200};

        for (int i = 0; i < contentTypes.length; i++) {
            String contentType = contentTypes[i];
            var request = HttpRequest.newBuilder(calculateUrl)
                    .POST(HttpRequest.BodyPublishers.ofString(BASE_FORM));

            if (contentType != null) {
                request.header("Content-Type", contentType);
            }

            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(expectedStatuses[i], response.statusCode(),
                    "Content-Type: " + contentType + ". Ответ: " + response.body());

            if (expectedStatuses[i] == 415) {
                assertEquals("Ожидаются данные формы.", parseJson(response).get("error"));
            }
        }
    }

    // Проверяем размер тела запроса перед лимитом, на лимите и после него.
    @Test
    void API_18() throws Exception {
        String prefix = BASE_FORM + "&pad=";
        int prefixBytes = prefix.getBytes(StandardCharsets.UTF_8).length;

        for (int size : new int[]{4095, 4096, 4097}) {
            String body = prefix + "a".repeat(size - prefixBytes);
            assertEquals(size, body.getBytes(StandardCharsets.UTF_8).length);

            var response = postCalculate(body);
            assertEquals(size <= 4096 ? 200 : 413, response.statusCode(),
                    "Размер тела: " + size + " байт. Ответ: " + response.body());

            if (size == 4097) {
                assertEquals("Слишком большой запрос.", parseJson(response).get("error"));
            }
        }
    }

    // Проверяем выдачу страницы и файлов, неизвестный путь и запрет POST на главной.
    @Test
    void API_19() throws Exception {
        String[][] resources = {
                {"/", "text/html; charset=utf-8"},
                {"/style.css", "text/css; charset=utf-8"},
                {"/app.js", "text/javascript; charset=utf-8"},
                {"/body-fat-distribution.jpg", "image/jpeg"},
                {"/body-fat-men.jpg", "image/jpeg"},
                {"/body-fat-women.jpg", "image/jpeg"}
        };

        for (String[] resource : resources) {
            String path = resource[0];
            var request = HttpRequest.newBuilder(calculateUrl.resolve(path)).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.discarding());

            assertEquals(200, response.statusCode(), path);
            assertEquals(resource[1], response.headers().firstValue("Content-Type").orElse(""), path);
        }

        var unknownPath = HttpRequest.newBuilder(calculateUrl.resolve("/unknown-page"))
                .GET()
                .build();
        assertEquals(404, client.send(unknownPath, HttpResponse.BodyHandlers.discarding()).statusCode());

        var postToHome = HttpRequest.newBuilder(calculateUrl.resolve("/"))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        var response = client.send(postToHome, HttpResponse.BodyHandlers.discarding());

        assertEquals(405, response.statusCode());
        assertEquals("GET", response.headers().firstValue("Allow").orElse(""));
    }
}