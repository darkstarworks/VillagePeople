plugins {
    id("net.neoforged.moddev")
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
val neoForgeVersion: String = property("deps.neoforge").toString()
val neoForgeRange: String = property("deps.neoforge_range").toString()
val mcRangeNeoForge: String = property("deps.mc_range_neoforge").toString()

group = modGroup
version = "$modVersion+$mcVersion-neoforge"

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
    maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
}

dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}

neoForge {
    version = neoForgeVersion

    addModdingDependenciesTo(sourceSets.test.get())

    runs {
        create("client") {
            client()
            gameDirectory.set(rootProject.file("run/neoforge-$mcVersion"))
        }
    }

    mods {
        create(modId) {
            sourceSet(sourceSets.main.get())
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
    val hasRenderState = stonecutter.eval(mcVersion, ">=1.21.11")
    val neoforgeIconKey = if (stonecutter.eval(mcVersion, ">=26.4")) "iconFile" else "logoFile"
    val clientMixins = if (hasRenderState) {
        "\"LivingEntityRenderStateMixin\", \"LivingEntityRendererMixin\", \"ClientPacketListenerMixin\""
    } else {
        "\"LivingEntityRendererMixin\", \"ClientPacketListenerMixin\""
    }
    val props = mapOf(
        "mod_id" to modId,
        "mod_name" to modName,
        "mod_version" to modVersion,
        "mod_author" to modAuthor,
        "mod_description" to modDescription,
        "mod_license" to modLicense,
        "java_version" to javaVersion.toString(),
        "neoforge_version" to neoForgeVersion,
        "neoforge_range" to neoForgeRange,
        "mc_range_neoforge" to mcRangeNeoForge,
        "neoforge_icon_key" to neoforgeIconKey,
        "client_mixins" to clientMixins
    )
    inputs.properties(props)

    exclude("fabric.mod.json")

    filesMatching(listOf("META-INF/neoforge.mods.toml", "villagepeople.mixins.json")) {
        expand(props)
    }
}

tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE-CODE"))
    from(rootProject.file("LICENSE-ASSETS"))
}
