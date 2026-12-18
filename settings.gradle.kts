plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "ucucraft-countries"

if (file("../ucucraft-titles").isDirectory) includeBuild("../ucucraft-titles")
