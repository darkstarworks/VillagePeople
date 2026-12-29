import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import java.io.ByteArrayOutputStream
import java.net.URLClassLoader
import java.util.TreeMap
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("org.ow2.asm:asm:9.9.1")
        classpath("org.ow2.asm:asm-commons:9.9.1")
    }
}

plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.4.1-fabric" /* [SC] DO NOT EDIT */

stonecutter parameters {
    val loader = current.project.substringAfterLast('-')
    constants.match(loader, "fabric", "neoforge")
}

val universalTargets = listOf(
    "1.21.1-fabric",
    "1.21.11-fabric",
    "26.1-fabric",
    "26.4.1-fabric",
    "1.21.1-neoforge",
    "1.21.11-neoforge",
    "26.1-neoforge",
    "26.4.1-neoforge"
)

fun targetSlug(target: String): String = target.replace('.', '_').replace('-', '_')

fun jsonEscape(value: String): String = buildString(value.length) {
    for (ch in value) {
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(ch)
        }
    }
}

tasks.register("chiseledBuild") {
    group = "villagepeople"
    description = "Builds and tests all configured VillagePeople Stonecutter targets."
    dependsOn(subprojects.map { "${it.path}:build" })
}

tasks.register("chiseledTest") {
    group = "villagepeople"
    description = "Runs unit tests across all configured VillagePeople Stonecutter targets."
    dependsOn(subprojects.map { "${it.path}:test" })
}

tasks.register<Sync>("collectJars") {
    group = "villagepeople"
    description = "Builds all 8 Stonecutter targets and collects current-version release jars into build/libs/."
    dependsOn("chiseledBuild")
    val modId = project.property("mod.id").toString()
    val modVersion = project.property("mod.version").toString()
    into(layout.buildDirectory.dir("libs"))
    subprojects.forEach { sub ->
        from(sub.layout.buildDirectory.dir("libs")) {
            include("$modId-$modVersion+*.jar")
            exclude("*-sources.jar", "*-dev.jar")
        }
    }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/") { name = "Fabric" }
    maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
}

val universalCompileOnly = configurations.create("universalCompileOnly") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_API))
    }
}

dependencies {
    universalCompileOnly("org.slf4j:slf4j-api:2.0.17")
    universalCompileOnly("net.fabricmc:fabric-loader:0.20.1")
    universalCompileOnly("net.fabricmc:sponge-mixin:0.17.5+mixin.0.8.7")
    universalCompileOnly("org.ow2.asm:asm-tree:9.9.1")
    universalCompileOnly("net.neoforged.fancymodloader:loader:4.0.46")
    universalCompileOnly("net.neoforged:bus:8.0.5")
    universalCompileOnly("net.neoforged:mergetool:2.0.3:api@jar")
}

val universalStubClassesDir = layout.buildDirectory.dir("classes/universalStub")
val universalBootstrapClassesDir = layout.buildDirectory.dir("classes/universalBootstrap")

val compileUniversalStub = tasks.register<JavaCompile>("compileUniversalStub") {
    group = "villagepeople"
    description = "Compiles compile-only Mod Menu stubs for the universal bootstrap (never packaged)."
    source(fileTree("src/universalStub/java") { include("**/*.java") })
    destinationDirectory.set(universalStubClassesDir)
    sourceCompatibility = "21"
    targetCompatibility = "21"
    options.encoding = "UTF-8"
    options.release.set(21)
    classpath = files()
}

val compileUniversalBootstrap = tasks.register<JavaCompile>("compileUniversalBootstrap") {
    group = "villagepeople"
    description = "Compiles the Java 21 universal JAR bootstrap and Mixin router classes."
    dependsOn(compileUniversalStub)
    source(fileTree("src/universal/java") { include("**/*.java") })
    destinationDirectory.set(universalBootstrapClassesDir)
    sourceCompatibility = "21"
    targetCompatibility = "21"
    options.encoding = "UTF-8"
    options.release.set(21)
    classpath = universalCompileOnly + files(universalStubClassesDir)
}

tasks.register("packageUniversalJar") {
    group = "villagepeople"
    description = "Combines all 8 Fabric and NeoForge builds into 1 universal all-in-one JAR in build/release/."
    dependsOn("collectJars", compileUniversalBootstrap)

    val modId = project.property("mod.id").toString()
    val modName = project.property("mod.name").toString()
    val modVersion = project.property("mod.version").toString()
    val modAuthor = project.property("mod.author").toString()
    val modDescription = project.property("mod.description").toString()
    val modLicense = project.property("mod.license").toString()

    val libsDir = layout.buildDirectory.dir("libs")
    val outJar = layout.buildDirectory.file("release/$modId-$modVersion.jar")
    val licenseCode = file("LICENSE-CODE")
    val licenseAssets = file("LICENSE-ASSETS")

    inputs.dir(libsDir)
    inputs.dir(universalBootstrapClassesDir)
    inputs.file(licenseCode)
    inputs.file(licenseAssets)
    inputs.properties(
        mapOf(
            "modId" to modId,
            "modName" to modName,
            "modVersion" to modVersion,
            "modAuthor" to modAuthor,
            "modDescription" to modDescription,
            "modLicense" to modLicense
        )
    )
    outputs.file(outJar)

    doLast {
        // Check that each Minecraft version gets the right build.
        val bootDir = universalBootstrapClassesDir.get().asFile
        URLClassLoader(arrayOf(bootDir.toURI().toURL()), javaClass.classLoader).use { cl ->
            val runtimeCls = cl.loadClass("com.darkstarworks.villagepeople.boot.VillagePeopleRuntime")
            val resolveMethod = runtimeCls.getMethod("resolveTargetSlug", String::class.java, String::class.java)
            val mixinsMethod = runtimeCls.getMethod("mixinsForSlug", String::class.java)

            val expectedMatches = mapOf(
                ("fabric" to "1.21.1") to "1_21_1_fabric",
                ("fabric" to "1.21.11") to "1_21_11_fabric",
                ("fabric" to "26.1") to "26_1_fabric",
                ("fabric" to "26.1.2") to "26_1_fabric",
                ("fabric" to "26.4.1") to "26_4_1_fabric",
                ("fabric" to "26.4.2") to "26_4_1_fabric",
                ("neoforge" to "1.21.1") to "1_21_1_neoforge",
                ("neoforge" to "1.21.11") to "1_21_11_neoforge",
                ("neoforge" to "26.1") to "26_1_neoforge",
                ("neoforge" to "26.4.1") to "26_4_1_neoforge",
                ("fabric" to "1.21.2") to null,
                ("fabric" to "1.21.4") to null,
                ("fabric" to "26.2") to null,
                ("neoforge" to "1.20.1") to null,
                ("forge" to "1.21.1") to null
            )
            for ((input, expected) in expectedMatches) {
                val actual = resolveMethod.invoke(null, input.first, input.second)
                check(actual == expected) {
                    "VillagePeopleRuntime.resolveTargetSlug(${input.first}, ${input.second}) returned $actual, expected $expected"
                }
            }
            @Suppress("UNCHECKED_CAST")
            val legacyMixins = mixinsMethod.invoke(null, "1_21_1_fabric") as List<String>
            @Suppress("UNCHECKED_CAST")
            val modernMixins = mixinsMethod.invoke(null, "26_4_1_neoforge") as List<String>
            check(legacyMixins == listOf("LivingEntityRendererMixin", "ClientPacketListenerMixin")) {
                "Unexpected 1.21.1 mixins: $legacyMixins"
            }
            check(modernMixins == listOf("LivingEntityRenderStateMixin", "LivingEntityRendererMixin", "ClientPacketListenerMixin")) {
                "Unexpected modern mixins: $modernMixins"
            }
        }

        // Sort the files, so every build gives the same jar.
        val entries = TreeMap<String, ByteArray>()

        fun checkClassMajorVersion(name: String, bytes: ByteArray) {
            check(bytes.size >= 8) { "Truncated class file: $name" }
            val major = ((bytes[6].toInt() and 0xFF) shl 8) or (bytes[7].toInt() and 0xFF)
            check(major <= 65) {
                "Class $name has major version $major (> 65 / Java 21); NeoForge 1.21.1 ASM scanner would reject it."
            }
        }

        entries["META-INF/MANIFEST.MF"] = (
            "Manifest-Version: 1.0\r\n" +
                "Implementation-Title: $modName\r\n" +
                "Implementation-Version: $modVersion\r\n" +
                "Implementation-Vendor: $modAuthor\r\n" +
                "\r\n"
            ).toByteArray(Charsets.UTF_8)
        entries["LICENSE-CODE"] = licenseCode.readBytes()
        entries["LICENSE-ASSETS"] = licenseAssets.readBytes()

        var modAnnotatedCount = 0
        bootDir.walkTopDown().filter { it.isFile && it.extension == "class" }.forEach { clsFile ->
            val relPath = clsFile.relativeTo(bootDir).invariantSeparatorsPath
            val bytes = clsFile.readBytes()
            checkClassMajorVersion(relPath, bytes)
            ClassReader(bytes).accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? {
                        if (descriptor == "Lnet/neoforged/fml/common/Mod;") {
                            modAnnotatedCount++
                        }
                        return null
                    }
                },
                ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES
            )
            entries[relPath] = bytes
        }
        check(modAnnotatedCount == 1) {
            "Expected exactly 1 @Mod-annotated bootstrap class, found $modAnnotatedCount"
        }

        val fabricMixinConfigs = universalTargets
            .filter { it.endsWith("-fabric") }
            .joinToString(",\n") { "    \"$modId.${targetSlug(it)}.mixins.json\"" }
        entries["fabric.mod.json"] = buildString {
            appendLine("{")
            appendLine("  \"schemaVersion\": 1,")
            appendLine("  \"id\": \"${jsonEscape(modId)}\",")
            appendLine("  \"version\": \"${jsonEscape(modVersion)}\",")
            appendLine("  \"name\": \"${jsonEscape(modName)}\",")
            appendLine("  \"description\": \"${jsonEscape(modDescription)}\",")
            appendLine("  \"authors\": [")
            appendLine("    \"${jsonEscape(modAuthor)}\"")
            appendLine("  ],")
            appendLine("  \"license\": \"${jsonEscape(modLicense)}\",")
            appendLine("  \"icon\": \"assets/$modId/icon.png\",")
            appendLine("  \"environment\": \"client\",")
            appendLine("  \"entrypoints\": {")
            appendLine("    \"client\": [")
            appendLine("      \"com.darkstarworks.villagepeople.boot.FabricClientBootstrap\"")
            appendLine("    ],")
            appendLine("    \"modmenu\": [")
            appendLine("      \"com.darkstarworks.villagepeople.boot.FabricModMenuBootstrap\"")
            appendLine("    ]")
            appendLine("  },")
            appendLine("  \"mixins\": [")
            appendLine(fabricMixinConfigs)
            appendLine("  ],")
            appendLine("  \"depends\": {")
            appendLine("    \"fabricloader\": \">=0.20.1\",")
            appendLine("    \"minecraft\": [")
            appendLine("      \"1.21.1\",")
            appendLine("      \"~1.21.11\",")
            appendLine("      \"~26.1\",")
            appendLine("      \"~26.4\"")
            appendLine("    ],")
            appendLine("    \"java\": \">=21\",")
            appendLine("    \"fabric-api\": \"*\"")
            appendLine("  }")
            appendLine("}")
        }.toByteArray(Charsets.UTF_8)

        val neoforgeMixinBlocks = universalTargets
            .filter { it.endsWith("-neoforge") }
            .joinToString("\n\n") {
                "[[mixins]]\nconfig = \"$modId.${targetSlug(it)}.mixins.json\""
            }
        entries["META-INF/neoforge.mods.toml"] = buildString {
            appendLine("modLoader = \"javafml\"")
            appendLine("loaderVersion = \"[1,)\"")
            appendLine("license = \"$modLicense\"")
            appendLine()
            appendLine("[[mods]]")
            appendLine("modId = \"$modId\"")
            appendLine("version = \"$modVersion\"")
            appendLine("displayName = \"$modName\"")
            appendLine("logoFile = \"assets/$modId/icon.png\"")
            appendLine("iconFile = \"assets/$modId/icon.png\"")
            appendLine("authors = \"$modAuthor\"")
            appendLine("description = '''")
            appendLine(modDescription)
            appendLine("'''")
            appendLine()
            appendLine(neoforgeMixinBlocks)
            appendLine()
            appendLine("[[dependencies.$modId]]")
            appendLine("modId = \"neoforge\"")
            appendLine("type = \"required\"")
            appendLine("versionRange = \"[21.1,21.2),[21.11,21.12),[26.1.0,26.2),[26.4.1,26.5)\"")
            appendLine("ordering = \"NONE\"")
            appendLine("side = \"CLIENT\"")
            appendLine()
            appendLine("[[dependencies.$modId]]")
            appendLine("modId = \"minecraft\"")
            appendLine("type = \"required\"")
            appendLine("versionRange = \"[1.21.1,1.21.2),[1.21.11,1.21.12),[26.1,26.2),[26.4.1,26.5)\"")
            appendLine("ordering = \"NONE\"")
            appendLine("side = \"CLIENT\"")
        }.toByteArray(Charsets.UTF_8)

        // Add the code of each version in its own folder, and the shared models and textures once.
        val basePrefix = "com/darkstarworks/villagepeople/"
        val canonicalAssets = TreeMap<String, ByteArray>()
        var relocatedClassCount = 0

        for (target in universalTargets) {
            val slug = targetSlug(target)
            val jarFile = libsDir.get().file("$modId-$modVersion+$target.jar").asFile
            check(jarFile.isFile) { "Missing target jar for universal packaging: $jarFile" }

            entries["$modId.$slug.mixins.json"] = """
                {
                  "required": true,
                  "minVersion": "0.8",
                  "package": "com.darkstarworks.villagepeople.v_$slug.mixin",
                  "plugin": "com.darkstarworks.villagepeople.boot.VillagePeopleMixinPlugin",
                  "compatibilityLevel": "JAVA_21",
                  "injectors": {
                    "defaultRequire": 1
                  }
                }
            """.trimIndent().toByteArray(Charsets.UTF_8)

            val relocatedPrefix = "${basePrefix}v_$slug/"
            val remapper = object : Remapper(Opcodes.ASM9) {
                override fun map(internalName: String): String {
                    return if (internalName.startsWith(basePrefix)) {
                        relocatedPrefix + internalName.substring(basePrefix.length)
                    } else {
                        internalName
                    }
                }
            }

            JarFile(jarFile).use { jf ->
                val jarEntries = jf.entries()
                while (jarEntries.hasMoreElements()) {
                    val entry = jarEntries.nextElement()
                    if (entry.isDirectory) continue
                    val name = entry.name
                    val rawBytes = jf.getInputStream(entry).use { it.readBytes() }

                    when {
                        name.endsWith(".class") -> {
                            check(name.startsWith(basePrefix)) {
                                "Unexpected class outside $basePrefix in ${jarFile.name}: $name"
                            }
                            checkClassMajorVersion("${jarFile.name}!$name", rawBytes)

                            val reader = ClassReader(rawBytes)
                            val writer = ClassWriter(0)
                            val stripModVisitor = object : ClassVisitor(Opcodes.ASM9, writer) {
                                override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? {
                                    if (descriptor == "Lnet/neoforged/fml/common/Mod;") {
                                        return null
                                    }
                                    return super.visitAnnotation(descriptor, visible)
                                }
                            }
                            reader.accept(ClassRemapper(stripModVisitor, remapper), 0)
                            val relocatedBytes = writer.toByteArray()
                            checkClassMajorVersion("$relocatedPrefix${name.substring(basePrefix.length)}", relocatedBytes)

                            val destName = relocatedPrefix + name.substring(basePrefix.length)
                            val prev = entries.put(destName, relocatedBytes)
                            check(prev == null) { "Duplicate relocated class entry: $destName" }
                            relocatedClassCount++
                        }

                        name.startsWith("assets/$modId/") -> {
                            val existing = canonicalAssets[name]
                            if (existing == null) {
                                canonicalAssets[name] = rawBytes
                            } else {
                                check(existing.contentEquals(rawBytes)) {
                                    "Asset mismatch across targets for $name (diverged in ${jarFile.name})"
                                }
                            }
                        }

                        name == "fabric.mod.json" ||
                            name == "META-INF/neoforge.mods.toml" ||
                            name == "META-INF/MANIFEST.MF" ||
                            name == "$modId.mixins.json" ||
                            name == "LICENSE-CODE" ||
                            name == "LICENSE-ASSETS" -> {
                            // Skip these, as the combined jar has its own.
                        }

                        else -> {
                            throw IllegalStateException("Unexpected entry in ${jarFile.name}: $name")
                        }
                    }
                }
            }
        }

        entries.putAll(canonicalAssets)

        val outFile = outJar.get().asFile
        outFile.parentFile.mkdirs()
        JarOutputStream(outFile.outputStream().buffered()).use { jos ->
            for ((name, data) in entries) {
                val je = JarEntry(name)
                je.time = 0L
                jos.putNextEntry(je)
                jos.write(data)
                jos.closeEntry()
            }
        }

        logger.lifecycle(
            "Packaged universal JAR: {} ({} relocated classes across {} targets, {} shared assets, {} KB)",
            outFile.name,
            relocatedClassCount,
            universalTargets.size,
            canonicalAssets.size,
            (outFile.length() + 1023L) / 1024L
        )
    }
}

tasks.register<Zip>("packageReleaseZip") {
    group = "villagepeople"
    description = "Packages all 8 per-target JARs, the changelog and licenses into 1 release bundle ZIP in build/release/."
    dependsOn("collectJars")

    val modId = project.property("mod.id").toString()
    val modVersion = project.property("mod.version").toString()

    archiveFileName.set("$modId-$modVersion.zip")
    destinationDirectory.set(layout.buildDirectory.dir("release"))

    from(layout.buildDirectory.dir("libs")) {
        include("$modId-$modVersion+*.jar")
        into("targets")
    }
    from(rootProject.file("CHANGELOG.md"))
    from(rootProject.file("LICENSE-CODE"))
    from(rootProject.file("LICENSE-ASSETS"))
}

tasks.register("packageRelease") {
    group = "villagepeople"
    description = "Builds and tests all 8 targets, then outputs 1 universal JAR and 1 release bundle ZIP into build/release/."
    dependsOn("packageUniversalJar", "packageReleaseZip")
}
