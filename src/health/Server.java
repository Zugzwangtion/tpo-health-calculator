package health;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class Server {
    public static void main(String[] args) throws IOException {
        // On a hosting platform PORT is supplied by the environment.
        String configuredPort = System.getenv().getOrDefault("PORT", "8080");
        int port = Integer.parseInt(args.length == 0 ? configuredPort : args[0]);
        String bindAddress = System.getenv().getOrDefault("BIND_ADDRESS", "127.0.0.1");
        HttpServer server = create(new InetSocketAddress(bindAddress, port), new Calculator());
        server.start();
        System.out.println("Откройте http://localhost:" + server.getAddress().getPort());
    }

    static HttpServer create(InetSocketAddress address, Calculator calculator) throws IOException {
        HttpServer server = HttpServer.create(address, 0);
        server.createContext("/api/calculate", exchange -> calculate(exchange, calculator));
        server.createContext("/", Server::staticFile);
        return server;
    }

    private static void calculate(HttpExchange exchange, Calculator calculator) throws IOException {
        if (!exchange.getRequestURI().getPath().equals("/api/calculate")) {
            send(exchange, 404, "application/json", "{\"error\":\"Страница не найдена.\"}");
            return;
        }
        if (!exchange.getRequestMethod().equals("POST")) {
            exchange.getResponseHeaders().set("Allow", "POST");
            send(exchange, 405, "application/json", "{\"error\":\"Используйте POST.\"}");
            return;
        }
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.split(";")[0].trim().equalsIgnoreCase("application/x-www-form-urlencoded")) {
            send(exchange, 415, "application/json", "{\"error\":\"Ожидаются данные формы.\"}");
            return;
        }
        // Ограничиваем размер до чтения всей формы в память.
        byte[] bytes = exchange.getRequestBody().readNBytes(4097);
        if (bytes.length > 4096) {
            send(exchange, 413, "application/json", "{\"error\":\"Слишком большой запрос.\"}");
            return;
        }
        try {
            Map<String, String> form = parseForm(new String(bytes, StandardCharsets.UTF_8));
            double height = number(form, "height", "Рост");
            String sex = required(form, "sex");
            if ("navy".equals(form.get("mode"))) {
                Double percent = bodyFat(form, sex, height, calculator);
                if (percent == null) throw new IllegalArgumentException("Заполните все обхваты для US Navy.");
                send(exchange, 200, "application/json", "{\"bodyFatPercent\":" + percent + "}");
                return;
            }
            int age;
            try { age = Integer.parseInt(required(form, "age")); }
            catch (NumberFormatException e) { throw new IllegalArgumentException("Возраст: целое число от 18 до 100 лет."); }
            Calculator.Result result = calculator.calculate(sex, age,
                    height, number(form, "weight", "Вес"), required(form, "activity"));
            String ratio = form.getOrDefault("waist", "").isBlank() ? "null"
                    : Double.toString(calculator.waistToHeightRatio(number(form, "waist", "Обхват талии"), height));
            Double bodyFat = bodyFat(form, sex, height, calculator);
            String json = String.format(Locale.ROOT,
                    "{\"bmi\":%.8f,\"category\":\"%s\",\"restingCalories\":%.4f,\"dailyCalories\":%d,"
                            + "\"harrisBenedictCalories\":%.4f,\"waistToHeightRatio\":%s,\"bodyFatPercent\":%s}",
                    result.bmi(), result.category(), result.restingCalories(), result.dailyCalories(),
                    result.harrisBenedictCalories(), ratio, bodyFat);
            send(exchange, 200, "application/json", json);
        } catch (IllegalArgumentException e) {
            String message = e.getMessage() == null ? "Некорректные данные." : e.getMessage();
            send(exchange, 400, "application/json", "{\"error\":\"" + escape(message) + "\"}");
        }
    }

    private static Double bodyFat(Map<String, String> form, String sex, double height, Calculator calculator) {
        return calculator.bodyFatPercent(sex, height,
                optionalNumber(form, "navyWaist", "Талия US Navy"),
                optionalNumber(form, "neck", "Шея"),
                "female".equals(sex) ? optionalNumber(form, "hips", "Бёдра") : null);
    }

    private static Map<String, String> parseForm(String body) {
        Map<String, String> form = new HashMap<>();
        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length != 2) throw new IllegalArgumentException("Некорректный формат формы.");
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String value = URLDecoder.decode(parts[1], StandardCharsets.UTF_8).trim();
            if (form.putIfAbsent(key, value) != null) throw new IllegalArgumentException("Поле передано несколько раз.");
        }
        return form;
    }

    private static String required(Map<String, String> form, String name) {
        String value = form.get(name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Заполните все поля.");
        return value;
    }

    private static Double optionalNumber(Map<String, String> form, String name, String label) {
        return form.getOrDefault(name, "").isBlank() ? null : number(form, name, label);
    }

    private static double number(Map<String, String> form, String name, String label) {
        String value = required(form, name).replace(',', '.');
        // Принимаем обычную десятичную запись, но не NaN, Infinity, hex или экспоненты.
        if (!value.matches("[+-]?[0-9]+(?:\\.[0-9]+)?")) throw new IllegalArgumentException(label + ": введите число.");
        return Double.parseDouble(value);
    }

    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') escaped.append('\\').append(c);
            else if (c < 32) escaped.append(String.format("\\u%04x", (int) c));
            else escaped.append(c);
        }
        return escaped.toString();
    }

    private static void staticFile(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String resource = switch (path) {
            case "/" -> "/web/index.html";
            case "/style.css" -> "/web/style.css";
            case "/app.js" -> "/web/app.js";
            case "/body-fat-distribution.jpg", "/body-fat-men.jpg", "/body-fat-women.jpg" -> "/web" + path;
            default -> null;
        };
        if (resource == null) { send(exchange, 404, "text/plain", "Страница не найдена."); return; }
        if (!exchange.getRequestMethod().equals("GET")) {
            exchange.getResponseHeaders().set("Allow", "GET");
            send(exchange, 405, "text/plain", "Используйте GET."); return;
        }
        try (var stream = Server.class.getResourceAsStream(resource)) {
            if (stream == null) { send(exchange, 500, "text/plain", "Не найдены файлы сайта."); return; }
            String type = switch (resource.substring(resource.lastIndexOf('.'))) {
                case ".css" -> "text/css; charset=utf-8";
                case ".js" -> "text/javascript; charset=utf-8";
                case ".jpg" -> "image/jpeg";
                default -> "text/html; charset=utf-8";
            };
            sendBytes(exchange, 200, type, stream.readAllBytes());
        }
    }

    private static void send(HttpExchange exchange, int status, String type, String body) throws IOException {
        sendBytes(exchange, status, type + "; charset=utf-8", body.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendBytes(HttpExchange exchange, int status, String type, byte[] data) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, data.length);
        try (var output = exchange.getResponseBody()) { output.write(data); }
        finally { exchange.close(); }
    }
}
