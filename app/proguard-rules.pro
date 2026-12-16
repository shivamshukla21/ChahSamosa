# ChahSamosa Production R8 / ProGuard Rules
# Preserves reflection/codegen contracts for Retrofit, Moshi, Room, Razorpay Checkout,
# Jetpack Credential Manager (Google Sign-In), CameraX, and ML Kit while keeping APK tiny.

-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepattributes SourceFile, LineNumberTable
-keep class kotlin.Metadata { *; }

# Keep all Moshi DTOs & generated adapters (used by Retrofit + KSP Moshi codegen & reflection fallback)
-keep class com.chahsamosa.data.remote.** { *; }
-keep @com.squareup.moshi.JsonClass class * { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
    @com.squareup.moshi.Json <methods>;
}
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}

# Retrofit service interfaces
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep class com.chahsamosa.data.remote.ChahApiService { *; }

# Room database & entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class com.chahsamosa.data.local.** { *; }

# Razorpay Checkout SDK (required for WebView JS bridge & PaymentResultWithDataListener reflection)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*
-dontwarn com.razorpay.**
-keep class com.razorpay.** { *; }
-keepclasseswithmembers class * {
    public void onPayment*(...);
}
-keep class * implements com.razorpay.PaymentResultWithDataListener { *; }
-keep class * implements com.razorpay.PaymentResultListener { *; }
-keep class * implements com.razorpay.ExternalWalletListener { *; }

# Jetpack Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# OkHttp / Conscrypt optional platform warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
