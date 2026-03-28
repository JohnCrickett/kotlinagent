plugins {
    kotlin("jvm") version "2.1.10"
    kotlin("plugin.serialization") version "2.1.10"
    id("org.jlleitschuh.gradle.ktlint") version "12.1.2"
    application
}

group = "dev.kotlinagent"
version = "0.1.0"

repositories {
    mavenCentral()
}

dependencies {
    // Kotlin coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.1")

    // Kotlin serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")

    // Ktor client (for HTTP / Gemini API)
    implementation("io.ktor:ktor-client-core:3.1.1")
    implementation("io.ktor:ktor-client-cio:3.1.1")
    implementation("io.ktor:ktor-client-content-negotiation:3.1.1")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.1.1")

    // SLF4J no-op logger (silences Ktor/JLine warnings)
    implementation("org.slf4j:slf4j-nop:2.0.16")

    // JLine (terminal input)
    implementation("org.jline:jline:3.28.0")

    // Clikt (CLI argument parsing)
    implementation("com.github.ajalt.clikt:clikt:5.0.3")

    // Testing
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.1")
    testImplementation("io.ktor:ktor-client-mock:3.1.1")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

kotlin {
    jvmToolchain(21)
}

tasks.test {
    useJUnitPlatform()
}

application {
    mainClass.set("dev.kotlinagent.MainKt")
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
    // Pass the user's actual working directory so tools resolve paths correctly
    systemProperty("user.working.dir", System.getProperty("user.dir"))
}
