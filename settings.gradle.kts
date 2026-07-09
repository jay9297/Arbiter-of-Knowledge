pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "arbiter-of-knowledge"

include(":core:dataset")
include(":pipeline:extract")
include(":pipeline:ingest")
include(":pipeline:registry")
