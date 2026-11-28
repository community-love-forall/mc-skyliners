package dev.skyliners.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SourceRulesTest {
    private static final Path PLANTED = Path.of("src/test/resources/lint/source/Planted.java");

    @Test
    void sourcesKeepTheRules() throws IOException {
        List<Path> sources = new ArrayList<>();
        for (String root : List.of("src/main/java", "src/test/java")) {
            sources.addAll(JavaSources.under(Path.of(root)));
        }
        List<String> findings = JavaSources.parse(sources).stream()
            .flatMap(unit -> SourceRules.check(unit).stream())
            .map(Finding::toString)
            .toList();
        assertEquals(List.of(), findings);
    }

    @Test
    void plantedMistakesAreFound() throws IOException {
        List<String> lines = Files.readAllLines(PLANTED);
        List<String> found = SourceRules.check(JavaSources.parse(List.of(PLANTED)).getFirst()).stream()
            .map(finding -> finding.rule() + "@" + finding.line())
            .sorted()
            .toList();
        List<String> expected = Stream.of(
                "nesting@while (plantedNesting",
                "lambda-in-call@plantedLambda",
                "lambda-in-call@plantedConstructorLambda",
                "game-time-partial@plantedPartial",
                "float-time@plantedFloat",
                "float-time@plantedCast",
                "print@plantedPrint",
                "print@plantedTrace.printStackTrace",
                "enum-by-ordinal@plantedOrdinal",
                "enum-by-ordinal@plantedRead",
                "client-outside-lambda@plantedClient",
                "client-outside-lambda@plantedFullyNamed")
            .map(entry -> entry.substring(0, entry.indexOf('@') + 1) + lineOf(lines, entry.substring(entry.indexOf('@') + 1)))
            .sorted()
            .toList();
        assertEquals(expected, found);
    }

    private static int lineOf(List<String> lines, String marker) {
        List<Integer> hits = Stream.iterate(0, index -> index < lines.size(), index -> index + 1)
            .filter(index -> lines.get(index).contains(marker))
            .toList();
        assertEquals(1, hits.size(), marker);
        return hits.getFirst() + 1;
    }
}
