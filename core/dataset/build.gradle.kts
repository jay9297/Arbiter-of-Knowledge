plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)

    // Desktop (JVM) and web (wasm) from day one: a JVM-only dependency in
    // commonMain fails the wasmJs compilation of this PR, not the web epic.
    // No wasm test runtime yet (nodejs()/browser()) — the target exists to
    // gate compilation; wasm test execution arrives with the web epic.
    jvm()
    wasmJs()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
        jvmTest.dependencies {
            implementation(libs.kotest.runner.junit5)
            implementation(libs.kotest.assertions.core)
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // Hand-written artifact fixtures at the repo root; FixturesSpec keeps them decodable.
    systemProperty("arbiter.fixtures.dir", rootDir.resolve("fixtures").absolutePath)
    inputs.dir(rootDir.resolve("fixtures"))
}
