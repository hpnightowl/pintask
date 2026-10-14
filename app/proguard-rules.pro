# pintask ProGuard Rules

# ── Kotlin Serialization ──────────────────────────────────────────────────────
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# pintask's @Serializable types. Scoped to data.model, which is where the annotation lives,
# so data.backup — BackupCrypto, KeystoreCrypto, RecoveryKeyManager — still gets obfuscated.
-keep,includedescriptorclasses class com.hpnightowl.pintask.data.model.** { *; }
-keepclassmembers class com.hpnightowl.pintask.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.hpnightowl.pintask.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ── DataStore ─────────────────────────────────────────────────────────────────
-keep class androidx.datastore.** { *; }
-keepclassmembers class * implements androidx.datastore.core.Serializer { *; }

# ── Android components ────────────────────────────────────────────────────────
# BroadcastReceivers must not be obfuscated (system resolves by class name)
-keep class com.hpnightowl.pintask.receiver.** { *; }
-keep class com.hpnightowl.pintask.MainActivity { *; }
-keep class com.hpnightowl.pintask.PintaskApplication { *; }

# Workers need no rules: WorkManager's consumer rules already keep ListenableWorker
# subclasses and their (Context, WorkerParameters) constructors.

# ── Coroutines ────────────────────────────────────────────────────────────────
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# ── Debug info ────────────────────────────────────────────────────────────────
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ── Suppress warnings ─────────────────────────────────────────────────────────
-dontwarn kotlinx.serialization.**
-dontwarn kotlin.reflect.jvm.internal.**
