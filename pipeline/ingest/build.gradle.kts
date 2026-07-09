plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core:dataset"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
}

application {
    mainClass = "io.github.jay9297.arbiter.pipeline.ingest.MainKt"
}

tasks.test {
    useJUnitPlatform()
    systemProperty("arbiter.fixtures.dir", rootDir.resolve("fixtures").absolutePath)
    inputs.dir(rootDir.resolve("fixtures"))
}
