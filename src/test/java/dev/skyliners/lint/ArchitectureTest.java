package dev.skyliners.lint;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ArchitectureTest {
    private static final JavaClasses MAIN = imported("lint.mainClasses");
    private static final JavaClasses FIXTURES = imported("lint.fixtureClasses");

    static Stream<Arguments> rules() {
        return Stream.of(
            Arguments.of("client code stays client side", noClasses()
                .that().resideOutsideOfPackages("dev.skyliners.client..", "dev.skyliners.mixin..",
                    "dev.skyliners.compat.blockpilot..")
                .and(not(namedOrNestedIn("dev.skyliners.Skyliners", "dev.skyliners.SkylinersClient",
                    "dev.skyliners.SkylinersClientConfig")))
                .should().dependOnClassesThat()
                .resideInAnyPackage("net.minecraft.client..", "com.mojang.blaze3d..", "dev.skyliners.client.."),
                "dev.skyliners.fixtures.CommonReachesClient"),
            Arguments.of("Sable only through SableFlight, SableClient and its mixins", noClasses()
                .that(not(namedOrNestedIn("dev.skyliners.compat.SableFlight", "dev.skyliners.client.SableClient",
                    "dev.skyliners.mixin.SubLevelHeatMapManagerMixin",
                    "dev.skyliners.mixin.SubLevelEntityCollisionMixin")))
                .should().dependOnClassesThat().resideInAPackage("dev.ryanhcode.."),
                "dev.skyliners.fixtures.SableOutsideItsDoors"),
            Arguments.of("Veil only in the tail camera, the lights and its mixin", noClasses()
                .that(not(namedOrNestedIn("dev.skyliners.client.TailCameraFeed", "dev.skyliners.client.VeilLights",
                    "dev.skyliners.mixin.AdvancedFboImplMixin")))
                .should().dependOnClassesThat().resideInAPackage("foundry.veil.."),
                "dev.skyliners.fixtures.VeilOutsideItsClasses"),
            Arguments.of("Blockpilot only in its commands, reached by name", noClasses()
                .that().resideOutsideOfPackage("dev.skyliners.compat.blockpilot..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("dev.blockpilot..", "dev.skyliners.compat.blockpilot.."),
                "dev.skyliners.fixtures.BlockpilotOutsideItsCommands"),
            Arguments.of("the client reaches Sable through SableClient", noClasses()
                .that().resideInAPackage("dev.skyliners.client..")
                .should().dependOnClassesThat(namedOrNestedIn("dev.skyliners.compat.SableFlight")),
                "dev.skyliners.client.FixtureCallsSableFlight"),
            Arguments.of("mixins live in dev.skyliners.mixin", classes()
                .that().areAnnotatedWith("org.spongepowered.asm.mixin.Mixin")
                .should().resideInAPackage("dev.skyliners.mixin"),
                "dev.skyliners.fixtures.StrayMixin"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rules")
    void mainClassesKeepIt(String name, ArchRule rule, String planted) {
        rule.check(MAIN);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rules")
    void aPlantedClassBreaksIt(String name, ArchRule rule, String planted) {
        List<String> details = rule.evaluate(FIXTURES).getFailureReport().getDetails();
        assertFalse(details.isEmpty(), name);
        assertTrue(details.stream().allMatch(detail -> detail.contains(planted)), details::toString);
    }

    private static DescribedPredicate<JavaClass> namedOrNestedIn(String... names) {
        return DescribedPredicate.describe(String.join(" or ", names),
            javaClass -> Arrays.stream(names).anyMatch(name -> isOrNestsIn(javaClass, name)));
    }

    private static boolean isOrNestsIn(JavaClass javaClass, String name) {
        return javaClass.getName().equals(name) || javaClass.getName().startsWith(name + "$");
    }

    private static JavaClasses imported(String property) {
        List<Path> paths = Arrays.stream(System.getProperty(property).split(File.pathSeparator)).map(Path::of).toList();
        return new ClassFileImporter().importPaths(paths);
    }
}
