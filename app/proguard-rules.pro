# Kazhdyy R8 / ProGuard rules
# Keep line numbers for crash stack traces and reflection metadata for ML Kit / Firebase / Gson
-keepattributes SourceFile,LineNumberTable,*Annotation*,InnerClasses,Signature,EnclosingMethod
-renamesourcefileattribute SourceFile

# ML Kit & Firebase ComponentRegistrars (R8 full mode strips <init>() without explicit member rules!)
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_digital_ink.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class com.google.android.datatransport.** { *; }
-keep class androidx.work.** { *; }
-keep class androidx.room.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
