# Nabung Lock Release ProGuard Rules
-keep class id.nabunglock.app.data.db.** { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
