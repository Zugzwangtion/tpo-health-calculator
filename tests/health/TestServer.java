package health;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;

public final class TestServer implements AutoCloseable {
    private final HttpServer server;

    public TestServer() throws IOException {
        server = Server.create(new InetSocketAddress("127.0.0.1", 0), new Calculator());
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
