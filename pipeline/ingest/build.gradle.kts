plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core:dataset"))

    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
}

application {
    mainClass = "io.github.jay9297.arbiter.pipeline.ingest.MainKt"
}

tasks.test {
    useJUnitPlatform()
}
