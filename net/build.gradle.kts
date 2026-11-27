plugins {
    kotlin("jvm") version "2.4.0"
}

group = "de.volkrcraft"
version = "0.1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

val nettyVersion = "4.2.15.Final"

dependencies {
    api("io.netty:netty-buffer:$nettyVersion")
    api("io.netty:netty-codec:$nettyVersion")
    api("io.netty:netty-handler:$nettyVersion")
    api("io.netty:netty-transport:$nettyVersion")

    // SRV records: the Java client resolves _minecraft._tcp.<host> when no port is given.
    api("dnsjava:dnsjava:3.6.5")

    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.11.4")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
    }
}
