package dev.skyliners.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoRulesTest {
    private static final Path PLANTED = Path.of("src/test/resources/lint/repo");
    private static final Path ASSETS = Path.of("src/main/resources/assets/skyliners");

    @Test
    void modelFacesStayOnTheirTextures() throws IOException {
        assertEquals(List.of(), RepoRules.modelsOffTheirTextures(ASSETS.resolve("models")));
        assertEquals(List.of("block/planted.json north"), RepoRules.modelsOffTheirTextures(PLANTED.resolve("models")));
    }

    @Test
    void everyNameHasItsLangEntry() throws IOException {
        assertEquals(List.of(), RepoRules.missingLangKeys(Path.of("src/main/java"),
            Path.of("src/main/java/dev/skyliners/SkylinersRegistry.java"), ASSETS.resolve("lang/en_us.json")));
        assertEquals(List.of("Planted.java: planted.missing", "block.skyliners.missing_block",
                "item.skyliners.missing_item", "entity.skyliners.missing_entity"),
            RepoRules.missingLangKeys(PLANTED.resolve("lang/java"), PLANTED.resolve("lang/Registry.java"),
                PLANTED.resolve("lang/en_us.json")));
    }

    @Test
    void everyMixinIsListedAndNoneIsRequired() throws IOException {
        assertEquals(List.of(), RepoRules.mixinMismatches(Path.of("src/main/java/dev/skyliners/mixin"),
            Path.of("src/main/resources/skyliners.mixins.json")));
        assertEquals(List.of("required is not false", "UnlistedMixin is not listed", "GoneMixin is listed but has no class"),
            RepoRules.mixinMismatches(PLANTED.resolve("mixin/sources"), PLANTED.resolve("mixin/planted.mixins.json")));
    }

    @Test
    void guidePagesStayAboutAPage() throws IOException {
        List<Path> pages;
        try (Stream<Path> guide = Files.list(Path.of("docs/guide"))) {
            pages = Stream.concat(Stream.of(Path.of("docs/guide.md")), guide.sorted()).toList();
        }
        assertEquals(List.of(), RepoRules.longGuidePages(pages));
        assertEquals(List.of("long.md: 600 words"),
            RepoRules.longGuidePages(List.of(PLANTED.resolve("guide/long.md"), PLANTED.resolve("guide/short.md"))));
    }

    @Test
    void theModVersionIsSemantic() throws IOException {
        assertEquals(List.of(), RepoRules.badModVersion(Path.of("gradle.properties")));
        assertEquals(List.of("1.3.3-alpha1"), RepoRules.badModVersion(PLANTED.resolve("gradle.properties")));
    }

    @Test
    void aCopyWithoutGitIsWalkedLeavingBuildOutputOut(@TempDir Path copy) throws IOException {
        for (String file : List.of("README.md", "src/main/A.java", "build/out.txt", ".gradle/cache.bin")) {
            Files.createDirectories(copy.resolve(file).getParent());
            Files.writeString(copy.resolve(file), file);
        }
        assertEquals(List.of(Path.of("README.md"), Path.of("src/main/A.java")), RepoFiles.walked(copy));
    }

    @Test
    void nothingStraysIntoTheRepo() throws IOException, InterruptedException {
        assertEquals(List.of(), RepoRules.strayEntries(RepoFiles.all()));
        assertEquals(List.of("scratch.mjs", "src/scratch/Thing.java"), RepoRules.strayEntries(List.of(
            Path.of("scratch.mjs"), Path.of("src/scratch/Thing.java"), Path.of("docs/guide.md"),
            Path.of("src/main/java/A.java"))));
    }
}
