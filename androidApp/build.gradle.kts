import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.googleServices)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.core)
    implementation(libs.koin.android)
    // Runs the RiveInitializer declared in the manifest, so Rive's native runtime is linked
    // before any composable can reach for it. See AndroidManifest.xml.
    implementation(libs.androidx.startup.runtime)

    // PlaybackService hosts the MediaSession the system draws its media controls from; it
    // attaches to the ExoPlayer that lives in :shared.
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.exoplayer)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
    // The BOM has to be on the app too, even though the messaging code lives in :shared:
    // the google-services plugin runs here, and this is where google-services.json is read.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
}

android {
    namespace = "com.hamgar.soundvibe"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.hamgar.soundvibe"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            // Signed with the debug key so the minified build can be installed and actually
            // tested — an unsigned APK is one Android refuses outright, which meant the only
            // installable build was the one R8 never touched.
            //
            // **For local testing only.** Play will not accept a debug-signed upload, and the
            // debug keystore is shared by every Android install on the machine, so it proves
            // nothing about who built this. Replace with a real keystore before shipping
            // anywhere — at which point this line is the one to delete.
            signingConfig = signingConfigs.getByName("debug")
            // R8: strips unreachable code and renames what is left. The debug build is
            // untouched, so this only affects what ships — and what shipped before was every
            // dependency whole, across 22 dex files.
            isMinifyEnabled = true
            // Only meaningful with minification on: it uses R8's reachability answers to drop
            // unreferenced drawables and strings as well.
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}