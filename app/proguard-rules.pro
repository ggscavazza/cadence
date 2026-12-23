# R8 keep rules for Cadence.
#
# The app parses two JSON files it ships as assets, library.json and protocols.json, and it
# does that through kotlinx.serialization. The generated serializers are referenced from the
# @Serializable classes rather than looked up by name, so R8 already keeps the pairs it can
# see; what it cannot see is the serializer field a companion object holds for a class that is
# only reached through the generic Json decode path. Keeping the serializers explicitly is
# cheap and removes the class of failure where the app builds, shrinks, and then throws
# SerializationException on first launch because a $serializer was renamed or removed.
-keepclassmembers class **$$serializer {
    *** descriptor;
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}

# The rest service is started by name from the manifest and by the notification action, so its
# name has to survive even though no Kotlin code references it directly.
-keep class dev.cadence.app.RestService { *; }

# Compose keeps what it needs through its own consumer rules. This one line is here because the
# tooling preview classes are referenced only from the annotation processor's output.
-dontwarn androidx.compose.ui.tooling.**

# Keep the line numbers so a crash in a shrunk build still produces a readable stack trace,
# and hide the original source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
