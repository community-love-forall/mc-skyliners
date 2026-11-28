package dev.skyliners.lint;

import java.nio.file.Path;

public record Finding(String rule, Path file, int line) {
    @Override
    public String toString() {
        return file + ":" + line + ": " + rule;
    }
}
