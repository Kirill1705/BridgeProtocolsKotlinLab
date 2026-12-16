plugins {
    kotlin("plugin.spring") version "2.4.20" apply false
    kotlin("plugin.jpa") version "2.4.20" apply false
    kotlin("plugin.allopen") version "2.4.20" apply false
    kotlin("kapt") version "2.4.20" apply false
    id("org.jlleitschuh.gradle.ktlint") version "14.0.1"
    id("com.google.protobuf") version "0.9.6" apply false
    id("org.springframework.boot") version "4.0.8" apply false
    kotlin("jvm") version "2.5.0"
}

allprojects {
    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
}

allprojects {
    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set("1.8.0")
        filter {
            exclude {
                it.file.toPath().startsWith(
                    layout.buildDirectory
                        .get()
                        .asFile
                        .toPath(),
                )
            }
        }
    }
}
dependencies {
    testImplementation(kotlin("test"))
}
kotlin {
    jvmToolchain(8)
}
