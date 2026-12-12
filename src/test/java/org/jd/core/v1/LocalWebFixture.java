package org.jd.core.v1;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Real HTTP and HTTPS endpoints for tests that would otherwise depend on public websites. */
final class LocalWebFixture implements AutoCloseable {
    private static final String PASSWORD = "changeit";
    private final HttpServer http;
    private final HttpsServer https;
    private final Path trustStore;

    LocalWebFixture(Path directory) throws Exception {
        Files.createDirectories(directory);
        Path keys = directory.resolve("server.p12");
        trustStore = directory.resolve("trust.p12");
        Path javaHome = Path.of(System.getProperty("java.home"));
        Process keytool = new ProcessBuilder(javaHome.resolve("bin/keytool").toString(),
                "-genkeypair", "-alias", "local-web-fixture", "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost,ip:127.0.0.1", "-validity", "2",
                "-storetype", "PKCS12", "-keystore", keys.toString(), "-storepass", PASSWORD,
                "-keypass", PASSWORD, "-noprompt").inheritIO().start();
        if (!keytool.waitFor(30, TimeUnit.SECONDS)) {
            keytool.destroyForcibly();
            throw new IOException("Timed out generating local HTTPS certificate");
        }
        if (keytool.exitValue() != 0) {
            throw new IOException("Cannot generate local HTTPS certificate");
        }
        KeyStore serverKeys = KeyStore.getInstance(keys.toFile(), PASSWORD.toCharArray());
        KeyStore defaultTrust = KeyStore.getInstance(javaHome.resolve("lib/security/cacerts").toFile(), PASSWORD.toCharArray());
        defaultTrust.setCertificateEntry("jd-core-local-web-fixture", serverKeys.getCertificate("local-web-fixture"));
        try (var output = Files.newOutputStream(trustStore)) {
            defaultTrust.store(output, PASSWORD.toCharArray());
        }
        KeyManagerFactory manager = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        manager.init(serverKeys, PASSWORD.toCharArray());
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(manager.getKeyManagers(), null, new SecureRandom());
        http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            https = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            http.stop(0);
            throw e;
        }
        https.setHttpsConfigurator(new HttpsConfigurator(context));
        for (HttpServer server : List.of(http, https)) {
            server.createContext("/", exchange -> {
                byte[] body = "jd-core HTTP fixture".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
                exchange.sendResponseHeaders(200, body.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(body);
                }
            });
            server.start();
        }
    }

    String httpUrl() { return "http://localhost:" + http.getAddress().getPort(); }
    String ipUrl() { return "http://127.0.0.1:" + http.getAddress().getPort(); }
    String httpsUrl() { return "https://localhost:" + https.getAddress().getPort(); }

    List<String> mavenArguments() {
        return List.of("-Djavax.net.ssl.trustStore=" + trustStore.toAbsolutePath(),
                "-Djavax.net.ssl.trustStorePassword=" + PASSWORD);
    }

    @Override
    public void close() {
        http.stop(0);
        https.stop(0);
    }
}
