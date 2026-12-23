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
        // For the few dependencies that are not published to Maven Central: the JAudiotagger
        // Android fork, audioswitch (LiveKit audio routing), and NewPipeExtractor for YT streams.
        // Narrowed to those groups so a JitPack outage or a typo'd coordinate cannot start
        // resolving anything else in the build from an unreviewed source.
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.Adonai")
                includeGroup("com.github.davidliu")
                includeGroup("com.github.TeamNewPipe")
            }
        }
    }
}

include(":androidApp")
include(":shared")