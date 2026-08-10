rootProject.name = "Soundvibe"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        // Only for the JAudiotagger Android fork, which is not published to Maven Central.
        // Narrowed to that one group so a JitPack outage or a typo'd coordinate cannot start
        // resolving anything else in the build from an unreviewed source.
        maven("https://jitpack.io") {
            content { includeGroup("com.github.Adonai") }
        }
    }
}

include(":androidApp")
include(":shared")