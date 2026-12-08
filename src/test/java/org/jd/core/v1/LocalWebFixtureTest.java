package org.jd.core.v1;

import org.apache.commons.io.build.AbstractOrigin.URIOrigin;
import org.apache.commons.text.lookup.StringLookupFactory;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.channels.ReadableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LocalWebFixtureTest {
    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void servesHttpAndTrustedHttpsInSeparateJvm() throws Exception {
        try (LocalWebFixture fixture = new LocalWebFixture(temporary.getRoot().toPath())) {
            List<String> command = new ArrayList<>();
            command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
            command.addAll(fixture.mavenArguments());
            command.addAll(List.of("-cp", System.getProperty("java.class.path"), Client.class.getName(),
                    fixture.ipUrl(), fixture.httpUrl(), fixture.httpsUrl()));
            Process client = new ProcessBuilder(command).inheritIO().start();
            try {
                assertTrue(client.waitFor(30, TimeUnit.SECONDS));
                assertEquals(0, client.exitValue());
            } finally {
                client.destroyForcibly();
            }
        }
    }

    public static class Client {
        public static void main(String[] args) throws Exception {
            for (String url : args) {
                URIOrigin origin = new URIOrigin(URI.create(url));
                try (var stream = origin.getInputStream()) {
                    String body = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                    assertEquals("jd-core HTTP fixture", body);
                }
                try (var channel = origin.getChannel(ReadableByteChannel.class)) {
                    assertTrue(channel.read(ByteBuffer.allocate(1)) > 0);
                }
                assertEquals("jd-core HTTP fixture", StringLookupFactory.INSTANCE.urlStringLookup().lookup("UTF-8:" + url));
            }
        }
    }
}
