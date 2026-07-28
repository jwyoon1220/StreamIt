plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
}

val fastutilVersion: String by project
val jctoolsVersion: String by project
val bcryptVersion: String by project
val jjwtVersion: String by project
val coroutinesVersion: String by project
val serializationVersion: String by project

dependencies {
    // High Performance Utilities & Lock-free Data Structures
    implementation("it.unimi.dsi:fastutil:$fastutilVersion")
    implementation("org.jctools:jctools-core:$jctoolsVersion")

    // JWT
    implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")

    // Password Hashing
    implementation("at.favre.lib:bcrypt:$bcryptVersion")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutinesVersion")

    // IPC protocol serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$serializationVersion")
}

kotlin {
    jvmToolchain(21)
}
