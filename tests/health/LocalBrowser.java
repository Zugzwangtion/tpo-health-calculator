package health;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class LocalBrowser {
    private LocalBrowser() {}

    static Map<String, String> observe(HttpServer server, Path directory, String actions) throws Exception {
        CompletableFuture<String> observation = new CompletableFuture<>();
        String script;
        try (var resource = LocalBrowser.class.getResourceAsStream("/lab3/browser.js")) {
            if (resource == null) {
                throw new IOException("Не найден test-resources/lab3/browser.js.");
            }
            script = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
        server.createContext("/__lab3/page", exchange -> send(exchange, "text/html", """
                <!doctype html>
                <meta charset="utf-8">
                <iframe title="Калькулятор" style="border: 0; width: 100%; height: 95vh"></iframe>
                <script defer src="/__lab3/script"></script>
                """));
        server.createContext("/__lab3/script", exchange ->
                send(exchange, "text/javascript", script + "\nrun(async () => {\n" + actions + "\n});"));
        server.createContext("/__lab3/observation", exchange -> receive(exchange, observation));
        server.start();

        Path log = directory.resolve("chrome.log");
        Process chrome = new ProcessBuilder(browserCommand(directory, server.getAddress().getPort()))
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        try {
            CompletableFuture.anyOf(observation, chrome.onExit()).get(25, TimeUnit.SECONDS);
            if (!observation.isDone()) {
                throw new AssertionError("Chrome завершился до получения результата.\n" + Files.readString(log));
            }
            Map<String, String> result = parseObservation(observation.join());
            if (result.containsKey("scenarioError")) {
                throw new AssertionError(result.get("scenarioError"));
            }
            return result;
        } catch (TimeoutException error) {
            throw new AssertionError("Истекло ожидание действий в браузере.\n" + Files.readString(log), error);
        } finally {
            stopBrowser(chrome);
        }
    }

    private static List<String> browserCommand(Path directory, int port) {
        List<String> command = new ArrayList<>();
        command.add(chromeBinary());
        if (!Boolean.getBoolean("showBrowser")) {
            command.add("--headless=new");
        }
        command.addAll(List.of("--disable-background-networking", "--disable-component-update",
                "--no-first-run", "--no-default-browser-check", "--window-size=1440,1100",
                "--user-data-dir=" + directory.resolve("profile"),
                "http://127.0.0.1:" + port + "/__lab3/page"));
        return command;
    }

    private static String chromeBinary() {
        String configured = System.getProperty("chrome.binary");
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        for (String location : List.of("ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA")) {
            String directory = System.getenv(location);
            if (directory != null) {
                Path binary = Path.of(directory, "Google", "Chrome", "Application", "chrome.exe");
                if (Files.isRegularFile(binary)) {
                    return binary.toString();
                }
            }
        }
        throw new IllegalStateException("Установите Chrome или укажите путь через -Dchrome.binary.");
    }

    private static void send(HttpExchange exchange, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        try (exchange) {
            exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    private static void receive(HttpExchange exchange, CompletableFuture<String> observation) throws IOException {
        try (exchange) {
            if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(204, -1);
            observation.complete(body);
        }
    }

    private static Map<String, String> parseObservation(String body) {
        Map<String, String> values = new HashMap<>();
        for (String parameter : body.split("&")) {
            String[] parts = parameter.split("=", 2);
            values.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                    URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
        }
        return values;
    }

    private static void stopBrowser(Process chrome) throws Exception {
        List<ProcessHandle> children = chrome.descendants().toList();
        chrome.destroyForcibly();
        children.forEach(ProcessHandle::destroyForcibly);
        List<CompletableFuture<ProcessHandle>> exits = new ArrayList<>();
        exits.add(chrome.toHandle().onExit());
        children.forEach(child -> exits.add(child.onExit()));
        CompletableFuture.allOf(exits.toArray(CompletableFuture<?>[]::new)).get(10, TimeUnit.SECONDS);
    }
}
