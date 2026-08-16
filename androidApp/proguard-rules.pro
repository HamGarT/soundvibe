# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Line numbers survive minification, so a crash report from a release build still points at a
# line of source. Without this a stack trace is a list of one-letter class names and nothing
# else. The file *name* is renamed away, which is the pair these two rules are meant to be
# used as — the mapping in build/outputs/mapping/release/ turns it back into real names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ── kotlinx.serialization ───────────────────────────────────────────────────
#
# The one place R8 is genuinely dangerous for this app. Every request and response body
# between here and the server is a @Serializable class, and the serializer for one is found
# through a generated `Companion` / `$serializer` member rather than through a call R8 can
# see. Strip or rename those and the code still compiles, still installs, and then fails at
# runtime the first time somebody signs in — which is the worst shape a bug can have.
#
# The library ships rules of its own that cover the common cases; these are here because
# "covered in the common case" is not something to find out about in production.
#
# Scoped to the two packages that actually hold DTOs (see data/remote and data/streaming)
# rather than the whole app, so everything else still gets shrunk.
-keepattributes *Annotation*, InnerClasses

-keep,includedescriptorclasses class com.hamgar.soundvibe.data.remote.**$$serializer { *; }
-keepclassmembers class com.hamgar.soundvibe.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.hamgar.soundvibe.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.hamgar.soundvibe.data.streaming.**$$serializer { *; }
-keepclassmembers class com.hamgar.soundvibe.data.streaming.** {
    *** Companion;
}
-keepclasseswithmembers class com.hamgar.soundvibe.data.streaming.** {
    kotlinx.serialization.KSerializer serializer(...);
}