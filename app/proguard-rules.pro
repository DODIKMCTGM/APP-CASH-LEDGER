# Nabung Lock Release ProGuard / R8 Rules
-keep class id.nabunglock.app.data.db.** { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# DataStore & Coroutines
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn kotlinx.coroutines.**

# WorkManager
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.CoroutineWorker

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**
