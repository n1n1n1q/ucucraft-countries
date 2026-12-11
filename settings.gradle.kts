plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "countries"

if (file("../ucucraft-titles").isDirectory) includeBuild("../ucucraft-titles")
