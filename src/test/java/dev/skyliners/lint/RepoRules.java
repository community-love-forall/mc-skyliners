package dev.skyliners.lint;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class RepoRules {
    public static final int MOST_GUIDE_WORDS = 550;
    private static final Pattern MOD_VERSION = Pattern.compile("\\d+\\.\\d+\\.\\d+(-(alpha|beta)\\.\\d+)?");
    private static final Pattern TRANSLATABLE =
        Pattern.compile("Component\\.translatable(?:WithFallback)?\\(\\s*\"([^\"]+)\"\\s*[,)]");
    private static final Pattern REGISTERED =
        Pattern.compile("\\b(BLOCKS|ITEMS|ENTITY_TYPES)\\.(register\\w*)\\(\\s*\"([a-z0-9_]+)\"");
    private static final Set<String> TOP_LEVEL = Set.of(".claude", ".githooks", ".github", ".gitattributes",
        ".gitignore", "LICENSE-APACHE", "LICENSE-MIT", "NOTICE", "README.md", "build.gradle.kts", "docs", "gradle",
        "gradle.properties", "gradlew", "gradlew.bat", "lint", "settings.gradle.kts", "src", "tools");
    private static final Set<String> SOURCE_SETS = Set.of("main", "test", "fixtures");

    private RepoRules() {
    }

    public static List<String> modelsOffTheirTextures(Path models) throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(models)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                JsonObject model = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                String name = models.relativize(file).toString().replace('\\', '/');
                elementsOf(model).forEach(element -> facesOffTexture(element.getAsJsonObject(), name, found));
            }
        }
        return found;
    }

    private static JsonArray elementsOf(JsonObject model) {
        return model.has("elements") ? model.getAsJsonArray("elements") : new JsonArray();
    }

    private static void facesOffTexture(JsonObject element, String name, List<String> found) {
        double[] from = numbers(element.getAsJsonArray("from"));
        double[] to = numbers(element.getAsJsonArray("to"));
        for (Map.Entry<String, JsonElement> face : element.getAsJsonObject("faces").entrySet()) {
            JsonObject faceObject = face.getValue().getAsJsonObject();
            double[] uv = faceObject.has("uv") ? numbers(faceObject.getAsJsonArray("uv")) : defaultUv(face.getKey(), from, to);
            boolean off = Arrays.stream(uv).anyMatch(value -> value < 0 || value > 16);
            if (off) {
                found.add(name + " " + face.getKey());
            }
        }
    }

    private static double[] defaultUv(String side, double[] from, double[] to) {
        return switch (side) {
            case "down" -> new double[]{from[0], 16 - to[2], to[0], 16 - from[2]};
            case "up" -> new double[]{from[0], from[2], to[0], to[2]};
            case "north" -> new double[]{16 - to[0], 16 - to[1], 16 - from[0], 16 - from[1]};
            case "south" -> new double[]{from[0], 16 - to[1], to[0], 16 - from[1]};
            case "west" -> new double[]{from[2], 16 - to[1], to[2], 16 - from[1]};
            default -> new double[]{16 - to[2], 16 - to[1], 16 - from[2], 16 - from[1]};
        };
    }

    private static double[] numbers(JsonArray array) {
        double[] values = new double[array.size()];
        for (int index = 0; index < values.length; index++) {
            values[index] = array.get(index).getAsDouble();
        }
        return values;
    }

    public static List<String> missingLangKeys(Path javaRoot, Path registry, Path lang) throws IOException {
        Set<String> keys = JsonParser.parseString(Files.readString(lang)).getAsJsonObject().keySet();
        List<String> found = new ArrayList<>();
        for (Path file : JavaSources.under(javaRoot)) {
            Matcher translatable = TRANSLATABLE.matcher(Files.readString(file));
            while (translatable.find()) {
                if (!keys.contains(translatable.group(1))) {
                    found.add(file.getFileName() + ": " + translatable.group(1));
                }
            }
        }
        Matcher registered = REGISTERED.matcher(Files.readString(registry));
        while (registered.find()) {
            String name = nameKeyOf(registered.group(1), registered.group(2), registered.group(3), keys);
            if (!keys.contains(name)) {
                found.add(name);
            }
        }
        return found;
    }

    private static String nameKeyOf(String register, String method, String id, Set<String> keys) {
        String block = "block.skyliners." + id;
        return switch (register) {
            case "BLOCKS" -> block;
            case "ENTITY_TYPES" -> "entity.skyliners." + id;
            default -> method.equals("registerSimpleBlockItem") || keys.contains(block) ? block : "item.skyliners." + id;
        };
    }

    public static List<String> mixinMismatches(Path mixinSources, Path config) throws IOException {
        JsonObject json = JsonParser.parseString(Files.readString(config)).getAsJsonObject();
        List<String> found = new ArrayList<>();
        if (!json.has("required") || json.get("required").getAsBoolean()) {
            found.add("required is not false");
        }
        Set<String> listed = new LinkedHashSet<>();
        for (String side : List.of("mixins", "client", "server")) {
            if (json.has(side)) {
                json.getAsJsonArray(side).forEach(name -> listed.add(name.getAsString()));
            }
        }
        Set<String> classes = new TreeSet<>();
        try (Stream<Path> files = Files.list(mixinSources)) {
            files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".java"))
                .forEach(name -> classes.add(name.substring(0, name.length() - ".java".length())));
        }
        classes.stream().filter(name -> !listed.contains(name)).forEach(name -> found.add(name + " is not listed"));
        listed.stream().filter(name -> !classes.contains(name)).forEach(name -> found.add(name + " is listed but has no class"));
        return found;
    }

    public static List<String> longGuidePages(List<Path> pages) throws IOException {
        List<String> found = new ArrayList<>();
        for (Path page : pages) {
            long words = Arrays.stream(Files.readString(page).split("\\s+")).filter(word -> !word.isEmpty()).count();
            if (words > MOST_GUIDE_WORDS) {
                found.add(page.getFileName() + ": " + words + " words");
            }
        }
        return found;
    }

    public static List<String> badModVersion(Path properties) throws IOException {
        return Files.readAllLines(properties).stream()
            .filter(line -> line.startsWith("mod_version="))
            .map(line -> line.substring("mod_version=".length()).strip())
            .filter(version -> !MOD_VERSION.matcher(version).matches())
            .toList();
    }

    public static List<String> strayEntries(List<Path> files) {
        Set<String> found = new TreeSet<>();
        for (Path file : files) {
            String first = file.getName(0).toString();
            boolean straySourceSet = first.equals("src") && file.getNameCount() > 2
                && !SOURCE_SETS.contains(file.getName(1).toString());
            if (!TOP_LEVEL.contains(first) || straySourceSet) {
                found.add(file.toString().replace('\\', '/'));
            }
        }
        return List.copyOf(found);
    }
}
