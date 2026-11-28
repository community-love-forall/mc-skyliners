package dev.skyliners.lint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class RepoFiles {
    private static final Set<String> UNTRACKED = Set.of(".git", ".gradle", ".idea", ".kotlin", "build", "run",
        "node_modules", "worktrees");

    private RepoFiles() {
    }

    public static List<Path> all() throws IOException, InterruptedException {
        Path root = Path.of("");
        if (!Files.exists(root.resolve(".git"))) {
            return walked(root);
        }
        Process git = new ProcessBuilder("git", "ls-files", "-z", "--cached", "--others", "--exclude-standard")
            .redirectErrorStream(true).start();
        String listed = new String(git.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (git.waitFor() != 0) {
            throw new IOException("git ls-files failed: " + listed);
        }
        return Stream.of(listed.split("\0")).filter(name -> !name.isEmpty()).map(Path::of)
            .filter(Files::isRegularFile).sorted().toList();
    }

    static List<Path> walked(Path root) throws IOException {
        Path base = root.toAbsolutePath();
        try (Stream<Path> files = Files.walk(base)) {
            return files.filter(Files::isRegularFile)
                .map(base::relativize)
                .filter(file -> Stream.iterate(file, part -> part != null, Path::getParent)
                    .noneMatch(part -> UNTRACKED.contains(String.valueOf(part.getFileName()))))
                .sorted().toList();
        }
    }
}
