pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

rootProject.name = "volkrcraft"

include(":core")
include(":input")
include(":net")

// The Android module needs an SDK to configure. Keep it out of the build on
// machines (and CI jobs) that only validate the JVM core.
if (System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null) {
    include(":app")
    include(":render")
}
