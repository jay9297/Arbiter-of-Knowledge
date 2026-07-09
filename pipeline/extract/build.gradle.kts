plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.jna)

    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
}

application {
    mainClass = "io.github.jay9297.arbiter.pipeline.extract.MainKt"
}

tasks.test {
    useJUnitPlatform()
    // Opt-in integration test against a real Oodle decompressor; see OozDecompressorSpec.
    environment("ARBITER_LIBOOZ", System.getenv("ARBITER_LIBOOZ") ?: "")
}
