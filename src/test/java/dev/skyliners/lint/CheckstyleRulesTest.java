package dev.skyliners.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.puppycrawl.tools.checkstyle.Checker;
import com.puppycrawl.tools.checkstyle.ConfigurationLoader;
import com.puppycrawl.tools.checkstyle.PropertiesExpander;
import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AuditListener;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class CheckstyleRulesTest {
    private static final Path PLANTED = Path.of("src/test/resources/lint/checkstyle");

    @Test
    void plantedMistakesAreFound() throws CheckstyleException, IOException {
        Path planted = PLANTED.resolve("Planted.java");
        List<String> lines = Files.readAllLines(planted);
        List<String> expected = List.of(
                "FileTabCharacter@" + lineOf(lines, "\treturn"),
                "NoComments@" + lineOf(lines, "plantedBlockComment"),
                "NoComments@" + lineOf(lines, "plantedJavadoc"),
                "NoComments@" + lineOf(lines, "plantedLineComment"),
                "NoComments@" + lineOf(lines, "        //"),
                "NoComments@" + lineOf(lines, "example.com"),
                "TrailingWhitespace@" + lineOf(lines, "plantedTrailing = 0"),
                "UnusedImports@" + lineOf(lines, "import java.util.Map;"))
            .stream().sorted().toList();
        assertEquals(expected, audit(planted));
    }

    @Test
    void aMissingFinalNewlineIsFound() throws CheckstyleException {
        assertEquals(List.of("NewlineAtEndOfFile@1"), audit(PLANTED.resolve("NoFinalNewline.java")));
    }

    private static int lineOf(List<String> lines, String marker) {
        return lines.indexOf(lines.stream().filter(line -> line.contains(marker)).findFirst().orElseThrow()) + 1;
    }

    private static List<String> audit(Path file) throws CheckstyleException {
        Checker checker = new Checker();
        checker.setModuleClassLoader(Checker.class.getClassLoader());
        checker.configure(ConfigurationLoader.loadConfiguration("lint/checkstyle.xml",
            new PropertiesExpander(new Properties())));
        List<String> found = new ArrayList<>();
        checker.addListener(new Collector(found));
        checker.process(List.of(file.toFile()));
        checker.destroy();
        return found.stream().sorted().toList();
    }

    private record Collector(List<String> found) implements AuditListener {
        @Override
        public void auditStarted(AuditEvent event) {
        }

        @Override
        public void auditFinished(AuditEvent event) {
        }

        @Override
        public void fileStarted(AuditEvent event) {
        }

        @Override
        public void fileFinished(AuditEvent event) {
        }

        @Override
        public void addError(AuditEvent event) {
            found.add(nameOf(event) + "@" + event.getLine());
        }

        @Override
        public void addException(AuditEvent event, Throwable throwable) {
            throw new IllegalStateException(throwable);
        }

        private static String nameOf(AuditEvent event) {
            if (event.getModuleId() != null) {
                return event.getModuleId();
            }
            String source = event.getSourceName();
            return source.substring(source.lastIndexOf('.') + 1).replaceFirst("Check$", "");
        }
    }
}
