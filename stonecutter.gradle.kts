plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.4.1-fabric" /* [SC] DO NOT EDIT */

stonecutter parameters {
    val loader = current.project.substringAfterLast('-')
    constants.match(loader, "fabric", "neoforge")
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

tasks.register<Copy>("collectJars") {
    group = "villagepeople"
    description = "Builds all 8 Stonecutter targets and collects release jars into build/libs/."
    dependsOn("chiseledBuild")
    into(layout.buildDirectory.dir("libs"))
    subprojects.forEach { sub ->
        from(sub.layout.buildDirectory.dir("libs")) {
            include("*.jar")
            exclude("*-sources.jar", "*-dev.jar")
        }
    }
}
