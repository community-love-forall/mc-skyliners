package dev.skyliners.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CommentsTest {
    private static final List<String> GENERATED = List.of("gradlew", "gradlew.bat", "gradle/wrapper/",
        "gradle/gradle-daemon-jvm.properties", "src/test/resources/lint/");

    @Test
    void noFileOutsideJavaHasComments() throws IOException, InterruptedException {
        List<String> found = new ArrayList<>();
        for (Path file : RepoFiles.all()) {
            String path = file.toString().replace('\\', '/');
            Function<String, List<Integer>> scanner = scannerFor(file);
            if (scanner != null && GENERATED.stream().noneMatch(path::startsWith)) {
                scanner.apply(Files.readString(file)).forEach(line -> found.add(path + ":" + line));
            }
        }
        assertEquals(List.of(), found);
    }

    @ParameterizedTest
    @ValueSource(strings = {"planted.mjs", "planted.kts", "planted.yml", "planted.toml", "planted.properties"})
    void plantedCommentsAreFound(String name) throws IOException {
        Path planted = Path.of("src/test/resources/lint/comments", name);
        List<String> lines = Files.readAllLines(planted);
        List<Integer> expected = IntStream.range(0, lines.size())
            .filter(index -> lines.get(index).contains("planted"))
            .mapToObj(index -> index + 1)
            .toList();
        assertEquals(expected, scannerFor(planted).apply(Files.readString(planted)));
    }

    static Function<String, List<Integer>> scannerFor(Path file) {
        String name = file.getFileName().toString();
        String path = file.toString().replace('\\', '/');
        if (name.endsWith(".mjs") || name.endsWith(".js") || path.startsWith(".githooks/")) {
            return CommentScanner::javaScript;
        }
        if (name.endsWith(".kts")) {
            return CommentScanner::kotlin;
        }
        if (name.endsWith(".yml") || name.endsWith(".yaml")) {
            return CommentScanner::yaml;
        }
        if (name.endsWith(".toml")) {
            return CommentScanner::toml;
        }
        if (name.endsWith(".properties")) {
            return text -> CommentScanner.hashLines(text, "#!");
        }
        boolean hashCommented = name.endsWith(".cfg") || name.equals(".gitignore") || name.equals(".gitattributes");
        return hashCommented ? text -> CommentScanner.hashLines(text, "#") : null;
    }
}
