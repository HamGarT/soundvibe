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

# ── JAudiotagger ────────────────────────────────────────────────────────────
#
# An ID3v2 frame body is never instantiated by a call R8 can see. The frame id read from the
# file — TIT2, TPE1, TALB — is pasted onto a package name and looked up with Class.forName
# (AbstractID3v2Frame), so to R8 the whole framebody package is unreachable code. Shrunk away,
# the lookup throws, JAudiotagger quietly substitutes FrameBodyUnsupported, and the write
# fails with "Field with key of:TIT2:does not accept cannot parse data:" — a message that
# blames the text the user typed for what is really a missing class.
#
# The constructors matter as much as the classes: the no-arg one builds a new frame, the
# (ByteBuffer, int) one parses an existing one, and both are called reflectively.
-keep class org.jaudiotagger.tag.id3.framebody.** { *; }

# Los nombres de JAudiotagger, completos, con su paquete.
#
# No es cosmetico: OpusFileReader tiene en su inicializador estatico
#
#     Logger.getLogger(OpusFileReader.class.getPackage().getName())
#
# y R8 lo movia al paquete raiz. Una clase sin paquete no tiene objeto Package,
# asi que getPackage() devuelve null y el <clinit> revienta con NPE. El
# constructor de AudioFileIO instancia *todos* los lectores, ese incluido, asi
# que se caia con ExceptionInInitializerError y despues ART dejaba la clase
# marcada como fallida para siempre ("Rejecting re-init on previously-failed
# class"). Resultado: editar tags no funcionaba en release para NINGUN formato,
# ni siquiera los que no tienen nada que ver con Opus.
#
# `-keepnames` conserva el nombre pero permite descartar lo que no se use, asi
# que esto no impide encoger. Ademas deja los stacks legibles, que en esta
# libreria vale doble: este fork no trae su archivo de mensajes y sus
# excepciones llegan con message null — el nombre de la clase es lo unico que
# queda para identificarlas.
-keepnames class org.jaudiotagger.**

# Los constructores de JAudiotagger y del jcodec que trae adentro.
#
# La libreria se compilo con el idioma viejo de `X.class` —el compilador lo
# convertia en Class.forName("nombre.completo")— y ademas construye objetos por
# reflexion en dos lugares que importan aca:
#
#   - ID3Tags.copyObject hace clazz.getConstructor(clazz) para llamar al
#     constructor de copia. Nadie lo llama de forma estatica, asi que R8 lo
#     borraba y guardar un tag terminaba en
#     "NoSuchMethodException: Error finding constructor to create copy:
#      org.jaudiotagger.tag.datatype.NumberHashMap".
#   - BoxFactory/Box de jcodec instancian las cajas MP4 por nombre, que es el
#     camino de los .m4a.
#
# Se guardan los constructores de todo el arbol en vez de ir clase por clase:
# la lista real la decide el archivo que el usuario abra, y descubrirla a base
# de fallos en produccion —uno por formato— ya se probo y sale caro.
-keepclassmembers class org.jaudiotagger.** { <init>(...); }
-keepnames class org.jcodec.**
-keepclassmembers class org.jcodec.** { <init>(...); }

# Los nombres de las excepciones, en toda la app.
#
# `-keepnames` conserva el nombre pero deja que R8 igual descarte la clase si no
# se usa, asi que no cuesta tamanio. Es barato y evita un fallo que ya paso: al
# guardar tags, un error de JAudiotagger llegaba a la pantalla como "uw3" — el
# nombre renombrado de la clase de la excepcion.
#
# Pasa porque este fork de JAudiotagger no trae su archivo de mensajes, asi que
# muchas de sus excepciones tienen message null y lo unico que queda para
# identificarlas es el nombre de la clase. Sin esto, un fallo en produccion es
# indistinguible de cualquier otro, tanto para el usuario como en el log.
-keepnames class * extends java.lang.Throwable

# La mitad de escritorio de JAudiotagger, que en Android no se ejecuta nunca.
#
# ArtworkFactory decide en tiempo de ejecucion entre StandardArtwork y AndroidArtwork segun
# TagOptionSingleton.isAndroid, que MediaMetadataWriter pone en true en su init. O sea que
# StandardArtwork es codigo muerto aqui — pero R8 no puede demostrarlo, porque la rama que lo
# nombra sigue ahi, y esa clase referencia java.awt.image.BufferedImage y javax.imageio, que
# no existen en el SDK de Android. R8 lo trata como error y aborta el build.
#
# `-dontwarn` es exactamente lo que corresponde: no son clases que falten por un error de
# configuracion, son clases que no deben existir en esta plataforma. Si alguna vez se llegara
# a StandardArtwork en un dispositivo, fallaria con NoClassDefFoundError en el acto, que es
# mucho mejor pista que un build roto — pero para llegar ahi habria que apagar el flag de
# arriba a proposito.
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn com.google.re2j.Matcher
-dontwarn com.google.re2j.Pattern
-dontwarn java.beans.BeanDescriptor
-dontwarn java.beans.BeanInfo
-dontwarn java.beans.IntrospectionException
-dontwarn java.beans.Introspector
-dontwarn java.beans.PropertyDescriptor
