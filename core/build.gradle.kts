plugins {
    kotlin("jvm") version "2.4.0"
    java
}

group = "de.volkrcraft"
version = "0.1.0-SNAPSHOT"

val nettyVersion = "4.2.15.Final"
val jacksonVersion = "2.22.0"
val kutilVersion = "1.31"
val lwjglVersion = "3.4.1"
val javafxVersion = "19.0.2.1"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.slf4j:slf4j-api:2.0.18")
    implementation("dnsjava:dnsjava:3.6.5")
    implementation("org.l33tlabs.twl:pngdecoder:1.0")
    implementation("it.unimi.dsi:fastutil-core:8.5.18")
    implementation("org.xeustechnologies:jcl-core:2.8")
    implementation("com.github.oshi:oshi-core:7.2.1")
    implementation("com.github.luben:zstd-jni:1.5.7-10")
    implementation("org.kamranzafar:jtar:2.3")
    implementation("com.github.ajalt.clikt:clikt:5.1.0")
    implementation("org.jline:jline:4.1.3")

    implementation("com.fasterxml.jackson.core:jackson-core:$jacksonVersion")
    implementation("com.fasterxml.jackson.core:jackson-databind:$jacksonVersion")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:$jacksonVersion")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:$jacksonVersion")

    implementation("de.bixilon:kutil:$kutilVersion")
    implementation("de.bixilon:jiibles:1.2")
    implementation("de.bixilon:mbf-kotlin:1.0.3") {
        exclude(group = "com.github.luben", module = "zstd-jni")
    }

    implementation("io.netty:netty-buffer:$nettyVersion")
    implementation("io.netty:netty-handler:$nettyVersion")
    compileOnly("io.netty:netty-transport-native-epoll:$nettyVersion")

    // ---- desktop-only, carried while gui is still inside core (see docs/STATUS.md)
    implementation(platform("org.lwjgl:lwjgl-bom:$lwjglVersion"))
    for (module in listOf("lwjgl", "lwjgl-opengl", "lwjgl-glfw", "lwjgl-stb", "lwjgl-openal")) {
        compileOnly("org.lwjgl:$module:$lwjglVersion")
    }
    for (module in listOf("base", "graphics", "controls", "fxml")) {
        compileOnly("org.openjfx:javafx-$module:$javafxVersion:linux")
    }
    compileOnly("org.kordamp.ikonli:ikonli-javafx:12.4.0")
    implementation("de.bixilon.javafx:javafx-svg:0.3.1")
    compileOnly("org.kordamp.ikonli:ikonli-fontawesome5-pack:12.4.0")

    implementation(kotlin("reflect"))
    compileOnly("org.jspecify:jspecify:1.0.0")
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        freeCompilerArgs.addAll(
            "-Xskip-prerelease-check",
            "-Xallow-unstable-dependencies",
        )
    }
}

/**
 * The rule that makes the port possible: core must not know about Android,
 * JavaFX or LWJGL. Today that rule is broken by the files in
 * tools/boundary-allowlist.txt, which shrink as the renderer is peeled out.
 * A new violation fails the build, and an allowlisted file that becomes clean
 * also fails it, so the list cannot rot.
 */
val boundaryAllowlist = rootProject.file("tools/boundary-allowlist.txt")

val boundaryCheck = tasks.register("boundaryCheck") {
    group = "verification"
    description = "Fails on desktop-only imports in core that are not declared debt"

    val srcDir = layout.projectDirectory.dir("src/main/java").asFile
    val allowlistFile = boundaryAllowlist

    doLast {
        val forbidden = listOf("android.", "javafx.", "org.lwjgl.", "com.sun.javafx.")
        val allowed = if (allowlistFile.exists()) {
            allowlistFile.readLines().map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
        } else emptySet()

        val offenders = srcDir.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
            .map { file ->
                val bad = file.readLines()
                    .filter { line -> line.trimStart().startsWith("import ") && forbidden.any { line.contains(it) } }
                file.relativeTo(srcDir).invariantSeparatorsPath to bad
            }
            .filter { it.second.isNotEmpty() }
            .toList()

        val unexpected = offenders.filter { it.first !in allowed }
        val stale = allowed - offenders.map { it.first }.toSet()

        if (unexpected.isEmpty() && stale.isEmpty()) {
            println("boundaryCheck: clean, ${allowed.size} files of declared debt")
            return@doLast
        }

        throw GradleException(buildString {
            if (unexpected.isNotEmpty()) {
                appendLine("New desktop-only imports in core:")
                unexpected.forEach { (path, lines) ->
                    appendLine("  $path")
                    lines.forEach { appendLine("    $it") }
                }
            }
            if (stale.isNotEmpty()) {
                appendLine("Declared debt that is now clean, remove from tools/boundary-allowlist.txt:")
                stale.forEach { appendLine("  $it") }
            }
        })
    }
}

tasks.named("check") { dependsOn(boundaryCheck) }
