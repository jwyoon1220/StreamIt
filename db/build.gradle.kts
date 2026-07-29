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

tasks.register<Jar>("fatJar") {
    group = "build"
    description = "Assembles a self-contained executable JAR for the db module."
    archiveClassifier.set("all")
    manifest {
        attributes["Main-Class"] = application.mainClass.get()
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    // Strip signature files from signed dependency JARs to prevent SecurityException at startup
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/*.EC")
    from(sourceSets.main.get().output)
    from({
        configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) }
    })
}
