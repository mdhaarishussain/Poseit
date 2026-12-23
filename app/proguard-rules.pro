# ---------------------------------------------------------------- MediaPipe
# The native library calls back into these classes by name, and the protobuf runtime reads message fields by reflection.
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }

# MediaPipe logs through Flogger, which loads its platform class by name and finds out who called it by looking for its own
# classes on the stack. Renamed, merged or inlined it throws "no caller found on the stack for ...", so that no pose
# landmarker could be created in a minified build at all (1.2.0 and earlier). Keep every class and method as it is.
-keep class com.google.common.flogger.** { *; }

# Guava comes with MediaPipe; the immutable collections and futures it hands across its API are reached by name too.
-keep class com.google.common.collect.Immutable* { *; }
-keep class com.google.common.util.concurrent.** { *; }

# AutoValue options, generic signatures of listeners, and readable stack traces in bug reports.
-keepattributes Signature, Exceptions, InnerClasses, EnclosingMethod, *Annotation*, SourceFile, LineNumberTable
-keepclasseswithmembers,includedescriptorclasses class * {
    native <methods>;
}

-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**
-dontwarn com.google.common.**
-dontwarn com.google.auto.value.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn javax.lang.model.**
-dontwarn org.checkerframework.**
-dontwarn autovalue.shaded.**

# ---------------------------------------------------------------- kotlinx.serialization
-keepclassmembers class com.poseit.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.poseit.app.**$$serializer { *; }

# Settings and saved poses store enum constants by name.
-keepclassmembers enum com.poseit.app.** { *; }
