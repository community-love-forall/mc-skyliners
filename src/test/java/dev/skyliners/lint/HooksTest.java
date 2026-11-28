package dev.skyliners.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HooksTest {
    private static final Path COMMIT_MSG = Path.of(".githooks/commit-msg").toAbsolutePath();

    @TempDir
    Path repo;

    private record Outcome(int status, String said) {
    }

    @BeforeEach
    void startRepo() throws IOException, InterruptedException {
        run("git", "init", "-q");
        assertEquals(repo.toRealPath().toString(), run("git", "rev-parse", "--show-toplevel").said().strip());
        run("git", "config", "user.email", "hooks@example.com");
        run("git", "config", "user.name", "Hooks");
        run("git", "config", "core.hooksPath", "none");
        Files.writeString(repo.resolve("gradle.properties"), "mod_version=1.0.0\n");
        Files.writeString(repo.resolve("A.java"), "class A {\n}\n");
        run("git", "add", ".");
        run("git", "commit", "-q", "-m", "chore: start");
    }

    @Test
    void aConventionalSubjectPasses() throws IOException, InterruptedException {
        stage("A.java", "class A {\n    int b;\n}\n");
        assertEquals(0, commitMsg("fix(cabin): cabin stairs fill with water\n\nThe body.\n").status());
    }

    @Test
    void anUnconventionalSubjectFails() throws IOException, InterruptedException {
        stage("A.java", "class A {\n    int b;\n}\n");
        assertFails(commitMsg("Fixed the stairs\n"), "is not a Conventional Commits subject");
    }

    @Test
    void aVersionChangeGoesInACommitOfItsOwn() throws IOException, InterruptedException {
        stage("gradle.properties", "mod_version=1.0.1\n");
        stage("A.java", "class A {\n    int b;\n}\n");
        assertFails(commitMsg("fix: stairs\n"), "goes in a commit of its own");
        assertFails(commitMsg("chore(release): bump version to 1.0.1\n"), "commits gradle.properties alone");
    }

    @Test
    void aBumpNamesTheVersionItSets() throws IOException, InterruptedException {
        stage("gradle.properties", "mod_version=1.0.1\n");
        assertEquals(0, commitMsg("chore(release): bump version to 1.0.1\n").status());
        assertFails(commitMsg("chore(release): bump version to 1.0.2\n"), "sets 1.0.1");
    }

    @Test
    void theDiffBelowTheScissorsIsLeftAlone() throws IOException, InterruptedException {
        stage("A.java", "class A {\n    int b;\n}\n");
        String message = "fix: stairs\n# ------------------------ >8 ------------------------\nNot a subject\n";
        assertEquals(0, commitMsg(message).status());
    }

    @Test
    void aRevertAndAMergeMayCarryAVersionChange() throws IOException, InterruptedException {
        run("git", "switch", "-q", "-c", "release");
        stage("gradle.properties", "mod_version=1.0.1\n");
        run("git", "commit", "-q", "-m", "chore(release): bump version to 1.0.1");
        run("git", "switch", "-q", "-");
        stage("A.java", "class A {\n    int b;\n}\n");
        run("git", "commit", "-q", "-m", "fix: stairs");
        run("git", "merge", "-q", "--no-ff", "--no-commit", "release");
        assertEquals(0, commitMsg("Merge branch 'release'\n").status());
        run("git", "merge", "--abort");
        run("git", "revert", "--no-commit", "release");
        assertEquals(0, commitMsg("Revert \"chore(release): bump version to 1.0.1\"\n").status());
    }

    @Test
    void theProtocolLockOnlyGrows() throws IOException, InterruptedException {
        Files.createDirectories(repo.resolve("lint"));
        stage("lint/protocol.lock", "44 aaaa\n");
        run("git", "commit", "-q", "-m", "test: lock");
        stage("lint/protocol.lock", "44 aaaa\n45 bbbb\n");
        assertEquals(0, commitMsg("fix: payload\n").status());
        stage("lint/protocol.lock", "44 bbbb\n");
        assertFails(commitMsg("fix: payload\n"), "only grows");
    }

    private void assertFails(Outcome outcome, String reason) {
        assertEquals(1, outcome.status(), outcome.said());
        assertTrue(outcome.said().contains(reason), outcome.said());
    }

    private void stage(String file, String text) throws IOException, InterruptedException {
        Files.writeString(repo.resolve(file), text);
        run("git", "add", file);
    }

    private Outcome commitMsg(String message) throws IOException, InterruptedException {
        Path file = repo.resolve("COMMIT_EDITMSG");
        Files.writeString(file, message);
        return run("node", COMMIT_MSG.toString(), file.toString());
    }

    private Outcome run(String... command) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(repo.toFile()).redirectErrorStream(true);
        builder.environment().keySet().removeIf(name -> name.startsWith("GIT_"));
        Process process = builder.start();
        String said = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Outcome(process.waitFor(), said);
    }
}
