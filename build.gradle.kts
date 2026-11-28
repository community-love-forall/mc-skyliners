plugins {
    `java-library`
    checkstyle
    id("net.neoforged.moddev") version "2.0.148"
}

fun prop(name: String) = property(name).toString()

val modId = prop("mod_id")

version = "${prop("mod_version")}+${prop("minecraft_version")}-neoforge"
group = prop("mod_group_id")

base {
    archivesName = modId
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(prop("java_version").toInt())
}

repositories {
    mavenCentral()
    maven("https://maven.createmod.net")
    maven("https://maven.ithundxr.dev/snapshots")
    maven("https://maven.ryanhcode.dev/releases") {
        content { includeGroupByRegex("dev\\.ryanhcode.*") }
    }
    maven("https://maven.blamejared.com") {
        content {
            includeGroup("foundry.veil")
            includeGroup("gg.moonflower")
        }
    }
}

val mavenLocalRepository = System.getProperty("maven.repo.local") ?: "${System.getProperty("user.home")}/.m2/repository"
val blockpilotApi = file("$mavenLocalRepository/dev/blockpilot/blockpilot-api/2.0.0")
val withBlockpilot = blockpilotApi.isDirectory
if (withBlockpilot) {
    repositories {
        mavenLocal {
            content { includeGroup("dev.blockpilot") }
        }
    }
    dependencies {
        compileOnly("dev.blockpilot:blockpilot-api:2.0.0")
    }
} else {
    sourceSets.main {
        java.exclude("dev/skyliners/compat/blockpilot/**")
    }
}

dependencies {
    compileOnly("com.simibubi.create:create-1.21.1:6.0.10-281:slim") { isTransitive = false }
    compileOnly("net.createmod.ponder:ponder-neoforge:1.0.82+mc1.21.1")
    compileOnly("dev.engine-room.flywheel:flywheel-neoforge-api-1.21.1:1.0.6")
    compileOnly("com.tterrag.registrate:Registrate:MC1.21-1.3.0+67")
    compileOnly("dev.ryanhcode.sable:sable-neoforge-1.21.1:2.0.5") { isTransitive = false }
    compileOnly("dev.ryanhcode.sable-companion:sable-companion-common-1.21.1:1.6.0") { isTransitive = false }
    compileOnly("foundry.veil:veil-neoforge-1.21.1:4.3.2") { isTransitive = false }
    compileOnly("gg.moonflower:molang-compiler:3.1.1.19") { isTransitive = false }
}

neoForge {
    version = prop("neo_version")

    parchment {
        minecraftVersion = prop("parchment_minecraft_version")
        mappingsVersion = prop("parchment_mappings_version")
    }

    runs {
        register("client") {
            client()
            findProperty("quickPlayWorld")?.let { programArguments.addAll("--quickPlaySingleplayer", it.toString()) }
        }
        register("server") {
            server()
            programArgument("--nogui")
        }
    }

    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
}

val generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val properties = mapOf(
        "mod_id" to modId,
        "mod_name" to prop("mod_name"),
        "mod_version" to prop("mod_version"),
        "mod_license" to prop("mod_license"),
        "loader_version_range" to prop("loader_version_range"),
        "neo_version" to prop("neo_version"),
        "minecraft_version_range" to prop("minecraft_version_range"),
    )
    inputs.properties(properties)
    expand(properties)
    from("src/main/templates")
    into(layout.buildDirectory.dir("generated/sources/modMetadata"))
}

sourceSets.main {
    resources.srcDir(generateModMetadata)
}
neoForge.ideSyncTask(generateModMetadata)

if (file(".git").exists()) {
    providers.exec { commandLine("git", "config", "core.hooksPath", ".githooks") }.result.get()
}

val fixtures = sourceSets.create("fixtures")
neoForge.addModdingDependenciesTo(fixtures)
fixtures.compileClasspath += sourceSets.main.get().output

configurations.named(fixtures.compileOnlyConfigurationName) {
    extendsFrom(configurations.compileOnly.get())
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.14.1"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.4.1")
    testImplementation("com.puppycrawl.tools:checkstyle:10.26.1")
    testImplementation("com.google.code.gson:gson:2.11.0")
}

checkstyle {
    toolVersion = "10.26.1"
    configFile = file("lint/checkstyle.xml")
    maxWarnings = 0
}

tasks.test {
    useJUnitPlatform()
    testLogging.quiet {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStackTraces = false
        showCauses = false
    }
    dependsOn(tasks.compileJava, tasks.named(fixtures.classesTaskName))
    systemProperty("lint.mainClasses", sourceSets.main.get().output.classesDirs.asPath)
    systemProperty("lint.fixtureClasses", fixtures.output.classesDirs.asPath)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.jar {
    from(files("LICENSE-APACHE", "LICENSE-MIT", "NOTICE")) { rename { "${it}_$modId" } }
}
