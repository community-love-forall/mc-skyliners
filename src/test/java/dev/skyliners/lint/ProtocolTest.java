package dev.skyliners.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ProtocolTest {
    private static final Path PLANTED = Path.of("src/test/resources/lint/protocol");
    private static final Pattern REGISTERED = Pattern.compile("\\.playTo(?:Server|Client)\\((\\w+)\\.TYPE");

    @Test
    void theProtocolVersionMatchesItsPayloads() throws IOException {
        String version = Protocol.version(Files.readString(Path.of("src/main/java/dev/skyliners/Skyliners.java")));
        String fingerprint = Protocol.fingerprint(JavaSources.parse(JavaSources.under(Path.of("src/main/java"))));
        assertEquals(Optional.empty(), Protocol.problem(version, fingerprint, Files.readString(Path.of("lint/protocol.lock"))));
    }

    @Test
    void everyRegisteredPayloadIsFingerprinted() throws IOException {
        Set<String> registered = new TreeSet<>();
        Matcher payload = REGISTERED.matcher(Files.readString(Path.of("src/main/java/dev/skyliners/Skyliners.java")));
        while (payload.find()) {
            registered.add(payload.group(1));
        }
        assertEquals(registered, Protocol.payloads(JavaSources.parse(JavaSources.under(Path.of("src/main/java")))));
    }

    @Test
    void aWireChangeNeedsABumpAndAHandlerChangeDoesNot() throws IOException {
        String before = fingerprintOf("before");
        String after = fingerprintOf("after");
        assertEquals(Optional.empty(), Protocol.problem("7", before, "7 " + before));
        assertEquals(Optional.empty(), Protocol.problem("7", fingerprintOf("handler"), "7 " + before));
        assertTrue(Protocol.problem("7", after, "7 " + before).orElseThrow().contains("bump event.registrar"));
        assertTrue(Protocol.problem("8", after, "7 " + before).orElseThrow().contains("Add the line \"8 " + after));
        assertEquals(Optional.empty(), Protocol.problem("8", after, "7 " + before + "\n8 " + after + "\n"));
        assertTrue(Protocol.problem("7", before, "7 " + before + "\n7 " + after).orElseThrow().contains("twice"));
    }

    @Test
    void anEnumConstantOnTheWireChangesTheFingerprint() throws IOException {
        assertNotEquals(fingerprintOf("enum-before"), fingerprintOf("enum-after"));
    }

    @Test
    void theVersionIsReadFromTheRegistrar() {
        assertEquals("44", Protocol.version("event.registrar(\"44\")\n    .playToServer(A.TYPE, A.STREAM_CODEC, A::handle)"));
    }

    private static String fingerprintOf(String variant) throws IOException {
        return Protocol.fingerprint(JavaSources.parse(JavaSources.under(PLANTED.resolve(variant))));
    }
}
