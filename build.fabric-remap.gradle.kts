plugins {
    id("net.fabricmc.fabric-loom-remap")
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
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}

// Compile-only Mod Menu API stub (never packaged into jars; zero runtime dependency)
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

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(javaVersion)
}

tasks.named<ProcessResources>("processResources") {
    val hasRenderState = stonecutter.eval(mcVersion, ">=1.21.11")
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
