plugins {
    id("com.android.application") version "8.13.2"
    kotlin("android") version "2.4.0"
}

android {
    namespace = "de.volkrcraft.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.volkrcraft.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Netty ships a META-INF index and per-jar licence files; several jars means
    // duplicates that the APK merger refuses.
    packaging {
        resources {
            excludes += setOf(
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/DEPENDENCIES",
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(project(":input"))
    implementation(project(":net"))
    implementation(project(":render"))
}
