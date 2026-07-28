plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    application
}

application {
    mainClass.set("io.github.jwyoon1220.streamit.db.MainKt")
}

val sqliteVersion: String by project
val coroutinesVersion: String by project
val serializationVersion: String by project

dependencies {
    implementation(project(":core"))

    // SQLite JDBC driver
    implementation("org.xerial:sqlite-jdbc:$sqliteVersion")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutinesVersion")

    // OpsConfig 파싱 및 RequestDispatcher의 JsonElement 변환에 직접 사용
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$serializationVersion")
}

kotlin {
    jvmToolchain(21)
}
