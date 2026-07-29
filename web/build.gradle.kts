plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    kotlin("plugin.serialization")
    id("org.springframework.boot")
    id("io.spring.dependency-management")
}

val fastutilVersion: String by project
val jctoolsVersion: String by project
val bcryptVersion: String by project
val jjwtVersion: String by project
val coroutinesVersion: String by project
val serializationVersion: String by project
val chzzk4jVersion: String by project

extra["kotlinx-serialization.version"] = serializationVersion

configurations.all {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlinx" && requested.name.startsWith("kotlinx-serialization")) {
            useVersion(serializationVersion)
        }
    }
}

dependencies {
    implementation(project(":core"))

    // ── High Performance Utilities ────────────────────────────────
    implementation("it.unimi.dsi:fastutil:$fastutilVersion")
    implementation("org.jctools:jctools-core:$jctoolsVersion")

    // ── Spring Boot ───────────────────────────────────────────────
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("org.springframework.boot:spring-boot-starter-websocket")
    implementation("org.springframework.boot:spring-boot-starter-security")

    // ── Kotlin Spring Support ─────────────────────────────────────
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // ── Coroutines ────────────────────────────────────────────────
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutinesVersion")

    // ── Serialization (JsonPrimitive/JsonNull for IPC param building) ─
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$serializationVersion")

    // ── Validation ────────────────────────────────────────────────
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // ── Mail ──────────────────────────────────────────────────────
    implementation("org.springframework.boot:spring-boot-starter-mail")

    // ── JWT ───────────────────────────────────────────────────────
    implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")

    // ── Password Hashing ──────────────────────────────────────────
    implementation("at.favre.lib:bcrypt:$bcryptVersion")

    // ── Chzzk Chat Integration ────────────────────────────────────
    // JitPack build may need a moment after release. If unresolved:
    //   1. Visit https://jitpack.io/#R2turnTrue/chzzk4j to trigger a build
    //   2. Or download the JAR from GitHub Releases and use: implementation(files("libs/chzzk4j.jar"))
    // implementation("com.github.R2turnTrue:chzzk4j:$chzzk4jVersion")

    // ── Testing ───────────────────────────────────────────────────
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}
