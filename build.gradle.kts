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
    }
}
