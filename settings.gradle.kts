pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
        maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        id("dev.kikugie.stonecutter") version "0.10.1"
        id("net.fabricmc.fabric-loom") version "1.19.7"
        id("net.fabricmc.fabric-loom-remap") version "1.19.7"
        id("net.neoforged.moddev") version "2.0.151"
    }
}

plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter {
    create(rootProject) {
        fun target(mcVersion: String, loader: String, buildScript: String) {
            version("$mcVersion-$loader", mcVersion).buildscript = buildScript
        }

        // Minecraft 26.x, on Java 25.
        target("26.4.1", "fabric", "build.fabric.gradle.kts")
        target("26.4.1", "neoforge", "build.neoforge.gradle.kts")
        target("26.1", "fabric", "build.fabric.gradle.kts")
        target("26.1", "neoforge", "build.neoforge.gradle.kts")

        // Minecraft 1.21.x, on Java 21.
        target("1.21.11", "fabric", "build.fabric-remap.gradle.kts")
        target("1.21.11", "neoforge", "build.neoforge.gradle.kts")
        target("1.21.1", "fabric", "build.fabric-remap.gradle.kts")
        target("1.21.1", "neoforge", "build.neoforge.gradle.kts")

        vcsVersion = "26.4.1-fabric"
    }
}

rootProject.name = "VillagePeople"
