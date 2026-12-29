plugins {
    id("net.fabricmc.fabric-loom")
    java
}

val modId: String = property("mod.id").toString()
val modName: String = property("mod.name").toString()
val modVersion: String = property("mod.version").toString()
val modGroup: String = property("mod.group").toString()
val modAuthor: String = property("mod.author").toString()
val modDescription: String = property("mod.description").toString()
val modLicense: String = property("mod.license").toString()

val mcVersion: String = stonecutter.current.version
val javaVersion: Int = property("deps.java").toString().toInt()
val fabricLoaderVersion: String = property("deps.fabric_loader").toString()
val fabricApiVersion: String = property("deps.fabric_api").toString()
val mcRangeFabric: String = property("deps.mc_range_fabric").toString()

group = modGroup
version = "$modVersion+$mcVersion-fabric"

base {
    archivesName.set(modId)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(javaVersion))
    }
    withSourcesJar()
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/") { name = "Fabric" }
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    implementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}

// Stand in for Mod Menu while building; never ends up in the jar.
val modmenuStub = sourceSets.create("modmenuStub") {
    compileClasspath += configurations.getByName("runtimeClasspath")
}
dependencies {
    compileOnly(modmenuStub.output)
}

loom {
    runs {
        named("client") {
            runDirectory.set(rootProject.file("run/fabric-$mcVersion"))
        }
    }
}

if (mcVersion == "26.4.1" && rootProject.file("src/inspect").isDirectory) {
    val inspectSourceSet = sourceSets.create("inspect") {
        java.srcDir(rootProject.file("src/inspect/java"))
        resources.srcDir(rootProject.file("src/inspect/resources"))
        compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
        runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output
    }

    loom {
        mods {
            register(modId) {
                sourceSet(sourceSets.main.get())
            }
            register("$modId-inspect") {
                sourceSet(inspectSourceSet)
            }
        }
        runs {
            register("clientInspect") {
                client()
                displayName.set("Client Visual Inspection")
                sourceSet.set(inspectSourceSet.name)
                runDirectory.set(rootProject.file("run/fabric-$mcVersion-inspect"))
                systemProperties.put("fabric.client.gametest", "true")
                systemProperties.put("fabric.client.gametest.modid", "$modId-inspect")
                val outDir = System.getProperty("villagepeople.inspect.output")
                    ?: rootProject.file("run/fabric-$mcVersion-inspect/screenshots").absolutePath
                systemProperties.put("villagepeople.inspect.output", outDir)
                generateRunConfig.set(false)
            }
        }
    }
}

if (javaVersion > 21) {
    configurations.configureEach {
        if (isCanBeResolved) {
            attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, javaVersion)
        }
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    if (javaVersion > 21) {
        // Build for Java 21, so the jar also loads on Minecraft 1.21.
        sourceCompatibility = "21"
        targetCompatibility = "21"
        options.compilerArgs.add("-Xlint:-options")
    } else {
        options.release.set(javaVersion)
    }
}

tasks.named<ProcessResources>("processResources") {
    val clientMixins = "\"LivingEntityRenderStateMixin\", \"LivingEntityRendererMixin\", \"ClientPacketListenerMixin\""
    val props = mapOf(
        "mod_id" to modId,
        "mod_name" to modName,
        "mod_version" to modVersion,
        "mod_author" to modAuthor,
        "mod_description" to modDescription,
        "mod_license" to modLicense,
        "java_version" to javaVersion.toString(),
        "fabric_loader_version" to fabricLoaderVersion,
        "mc_range_fabric" to mcRangeFabric,
        "client_mixins" to clientMixins
    )
    inputs.properties(props)

    exclude("META-INF/neoforge.mods.toml")

    filesMatching(listOf("fabric.mod.json", "villagepeople.mixins.json")) {
        expand(props)
    }
}

tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE-CODE"))
    from(rootProject.file("LICENSE-ASSETS"))
}
