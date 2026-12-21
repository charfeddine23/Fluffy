# Keep source file and line numbers for readable stack traces
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Kotlin Serialization / Coroutines / Reflection
-keepattributes *Annotation*
-keepclassmembers class kotlinx.coroutines.android.AndroidExceptionPreHandler { *; }
-dontwarn kotlinx.coroutines.**

# Room & SQLite
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Data models, entities, and reminder/widget/scanner components
-keep class com.example.data.model.** { *; }
-keep class com.charfeddine.fluffy.scanner.data.model.** { *; }
-keep class com.example.reminders.** { *; }
-keep class com.example.widget.** { *; }
-keep class com.example.update.** { *; }

# Firebase Auth, Firestore, App Check, reCAPTCHA, AI Logic & Google Play Services / Credential Manager
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.android.gms.recaptchabase.** { *; }
-keep class com.google.android.play.core.integrity.** { *; }
-keepclassmembers class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
-dontwarn com.google.android.recaptcha.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Biometric
-keep class androidx.biometric.** { *; }

# ML Kit & CameraX (JNI native callbacks)
-keep class com.google.mlkit.** { *; }
-keepclassmembers class * {
    native <methods>;
}
-dontwarn com.google.mlkit.**

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil
-keep class coil.** { *; }

# Keep dynamically looked-up string resources (e.g. default_web_client_id, firestore_database_id)
-keepclassmembers class **.R$string {
    public static <fields>;
}

