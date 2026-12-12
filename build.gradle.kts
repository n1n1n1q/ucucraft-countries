plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = project.property("group") as String
version = project.property("version") as String

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/releases/")
    maven("https://repo.mikeprimm.com/")
    maven("https://jitpack.io") {
        content { includeGroup("com.github.resourcepack-ai") }
    }
}

val withTitles = file("../ucucraft-titles").isDirectory
if (!withTitles) {
    sourceSets.main {
        java.exclude("**/title/CountryAreaProvider.java", "**/title/TitlesHook.java")
        resources.exclude("META-INF/services/com.ucucraft.countries.title.TitleIntegration")
    }
}

val titlesPlugin: Configuration by configurations.creating

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.build.61-alpha")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("us.dynmap:dynmap-api:3.4-beta-3@jar")
    compileOnly("com.github.resourcepack-ai:mcgui:v0.9.1") { isTransitive = false }
    if (withTitles) {
        compileOnly("com.ucucraft:ucucraft-titles:1.0.0")
        titlesPlugin("com.ucucraft:ucucraft-titles:1.0.0")
    }
}

tasks {
    processResources {
        val props = mapOf("version" to version)
        inputs.properties(props)
        filesMatching("plugin.yml") {
            expand(props)
        }
    }

    runServer {
        minecraftVersion("26.4")
        // The test server shares the machine with the game client: a fixed heap keeps it from taking memory the client needs.
        jvmArgs("-Xms1G", "-Xmx2G")
        pluginJars.from(titlesPlugin)
        // MC GUI draws the menus as pages; -PnoMcgui leaves it out to test the dialogs. A local build
        // (../mcgui, patched for 26.4 clients) wins over the 0.9.1 release, which 26.4 clients cannot load.
        val localMcgui = file("../mcgui/build/libs/MCGUI-0.9.1.jar")
        if (!project.hasProperty("noMcgui")) {
            if (localMcgui.isFile) {
                pluginJars.from(localMcgui)
            } else {
                downloadPlugins {
                    url("https://github.com/resourcepack-ai/mcgui/releases/download/v0.9.1/MCGUI-0.9.1.jar")
                }
            }
        }
    }
}

val countriesDialogs by tasks.registering(Zip::class) {
    from("datapack")
    archiveFileName.set("countries-dialogs.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}
tasks.assemble { dependsOn(countriesDialogs) }
