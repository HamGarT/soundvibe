import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.sqldelight)
}

sqldelight {
    databases {
        create("SoundvibeDatabase") {
            packageName.set("com.hamgar.soundvibe.data.local.database")
        }
    }
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    
    android {
       namespace = "com.hamgar.soundvibe.shared"
       compileSdk = libs.versions.android.compileSdk.get().toInt()
       minSdk = libs.versions.android.minSdk.get().toInt()
    
       compilerOptions {
           jvmTarget = JvmTarget.JVM_11
       }
       androidResources {
           enable = true
       }
       withHostTest {
           isIncludeAndroidResources = true
       }
       withDeviceTestBuilder {
           sourceSetTreeName = "test"
       }.configure {
           instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
       }
    }
    
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.koin.android)
            implementation(libs.androidx.media3.exoplayer)
            implementation(libs.androidx.media3.common)
            implementation(libs.sqldelight.driver.android)
            // Writes the tags MediaStore refuses to update — see MediaMetadataWriter.android.
            implementation(libs.jaudiotagger)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.newpipe.extractor)
            implementation(libs.livekit.android)
            // Renders the turntable deck on Android — the actual of TurntableDeck's expect.
            // iOS keeps drawing the deck by hand (see turntable.kt), so this dep is Android-only.
            implementation(libs.rive.android)
            // Hosts the encrypted session blob — see SessionStore.android. Android-only because
            // the Keystore that protects it is an Android mechanism.
            implementation(libs.androidx.datastore.preferences)
            // FCM lives here rather than in :androidApp because PushTokens.android is the
            // actual of a common expect — the Kotlin side of push is shared code, and only
            // the SDK underneath is Android's.
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.messaging)
        }
        iosMain.dependencies {
            implementation(libs.sqldelight.driver.native)
            implementation(libs.ktor.client.darwin)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            // The sheet actions draw on Material's own icons where the reference has one
            // (Like, Start radio, Add to a playlist) rather than hand-drawn strokes for those.
            implementation(libs.compose.materialIconsExtended)
            implementation(libs.compose.ui.backhandler)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.coil.compose)
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.androidx.media3.exoplayer)
            implementation(libs.androidx.media3.common)
            // The engine is supplied per platform; only the WebSocket client itself is here,
            // so BroadcastClient stays free of platform types.
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.serialization.kotlinxJson)
        }
        // Not `androidHostTest.dependencies` — the KMP Android plugin does not expose an
        // accessor for it, so the source set is looked up by name.
        getByName("androidHostTest").dependencies {
            // Verifies the Koin graph resolves — see DiGraphTest.
            implementation(libs.koin.test)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            // Lets BroadcastClient be built in tests without standing up a real engine.
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}