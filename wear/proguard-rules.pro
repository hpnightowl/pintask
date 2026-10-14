# Wear OS ProGuard rules

# @Serializable models are constructed reflectively by kotlinx.serialization.
-keep class com.hpnightowl.pintask.wear.data.** { *; }

# WatchListenerService is declared in the manifest, so AGP's generated rules already keep it;
# nothing else in the wear module is referenced by name.

-dontwarn kotlinx.serialization.**
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
