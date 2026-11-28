import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.4.21"
    id("org.jetbrains.intellij.platform") version "2.20.1"
    id("pl.allegro.tech.build.axion-release") version "1.21.5"
}

group = providers.gradleProperty("pluginGroup").get()
// The version comes from the last tag vX.Y.Z: X.Y.Z on the tag itself, the next patch with -SNAPSHOT anywhere else
scmVersion {
    // a build from a tagged commit with uncommitted changes is not that release
    ignoreUncommittedChanges.set(false)
}
version = scmVersion.version

// IntelliJ 2026.3 runs on JBR 25, and the platform plugin compiles Kotlin for it
java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

repositories {
    mavenCentral()
    // a cfg-psi published with `sbt publishM2` before it is released
    mavenLocal()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    // the Scala library comes along and is bundled: a plugin's class loader sees no other plugin's
    implementation("io.h8:cfg-psi_2.13:${providers.gradleProperty("cfgVersion").get()}")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.opentest4j:opentest4j:1.3.0")

    intellijPlatform {
        intellijIdea(providers.gradleProperty("platformVersion"))
        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
    pluginConfiguration {
        version = provider { project.version.toString() }
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }
}
