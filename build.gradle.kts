plugins {
    kotlin("jvm") version "2.3.21" apply false
    kotlin("plugin.spring") version "2.3.21" apply false
    kotlin("plugin.serialization") version "2.3.21" apply false
    id("org.springframework.boot") version "3.5.3" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
}

subprojects {
    group = "io.github.jwyoon1220"
    version = "1.0-SNAPSHOT"

    repositories {
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

tasks.register("buildJars") {
    group = "build"
    description = "Builds executable JARs for :web and :db and copies them to root build/libs/."
    dependsOn(":web:bootJar", ":db:fatJar")
    doLast {
        val outDir = rootProject.layout.buildDirectory.dir("libs").get().asFile
        outDir.mkdirs()
        val webJar = project(":web").tasks.getByName<AbstractArchiveTask>("bootJar").archiveFile.get().asFile
        val dbJar  = project(":db").tasks.getByName<AbstractArchiveTask>("fatJar").archiveFile.get().asFile
        webJar.copyTo(File(outDir, "streamit-web.jar"), overwrite = true)
        dbJar.copyTo(File(outDir, "streamit-db.jar"), overwrite = true)
        println("==========================================================")
        println(" JARs written to: ${outDir.absolutePath}")
        println("  streamit-web.jar  (${webJar.length() / 1048576} MB)")
        println("  streamit-db.jar   (${dbJar.length() / 1024} KB)")
        println("==========================================================")
    }
}

tasks.register("runAll") {
    group = "application"
    description = "Runs both the DB service and the Web application concurrently with real-time log streaming."

    doLast {
        val os = System.getProperty("os.name").lowercase()
        val isWindows = os.contains("win")
        val gradlew = if (isWindows) "gradlew.bat" else "./gradlew"

        println("========================================================================")
        println(" Starting DB server and Web application concurrently...")
        println(" Press Ctrl+C to terminate both processes.")
        println("========================================================================")

        val dbFile = java.io.File(rootDir, "db/streamit.db").absolutePath
        val socketFile = java.io.File(rootDir, "db/streamit.sock").absolutePath

        val dbProcessBuilder = ProcessBuilder()
            .command(if (isWindows) listOf("cmd.exe", "/c", gradlew, ":db:run") else listOf("/bin/sh", "-c", "$gradlew :db:run"))
            .directory(rootDir)
        
        dbProcessBuilder.environment()["SQLITE_DB_PATH"] = dbFile
        dbProcessBuilder.environment()["UDS_SOCKET_PATH"] = socketFile

        val dbProcess = dbProcessBuilder.start()

        // Stream DB output
        Thread {
            dbProcess.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { println("[DB] $it") }
            }
        }.start()
        Thread {
            dbProcess.errorStream.bufferedReader().useLines { lines ->
                lines.forEach { System.err.println("[DB-ERR] $it") }
            }
        }.start()

        // Wait a few seconds to let DB UDS server initialize and listen on socket
        Thread.sleep(3000)

        val webProcess = ProcessBuilder()
            .command(if (isWindows) {
                listOf("cmd.exe", "/c", gradlew, ":web:bootRun", "--args=--ipc.socket-path=$socketFile")
            } else {
                listOf("/bin/sh", "-c", "$gradlew :web:bootRun --args=--ipc.socket-path=$socketFile")
            })
            .directory(rootDir)
            .start()

        // Stream Web output
        Thread {
            webProcess.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { println("[WEB] $it") }
            }
        }.start()
        Thread {
            webProcess.errorStream.bufferedReader().useLines { lines ->
                lines.forEach { System.err.println("[WEB-ERR] $it") }
            }
        }.start()

        // Register shutdown hook to clean up child processes on Ctrl+C / Exit
        val shutdownHook = Thread {
            println("\n[runAll] Shutting down subprocesses...")
            dbProcess.destroyForcibly()
            webProcess.destroyForcibly()
            println("[runAll] Shutdown complete.")
        }
        Runtime.getRuntime().addShutdownHook(shutdownHook)

        // Block main thread until subprocesses exit
        dbProcess.waitFor()
        webProcess.waitFor()
    }
}
