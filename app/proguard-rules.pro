# R8 rules for the release build. Libraries (Firebase, Play Billing, AdMob, UMP, Media3,
# Coil, kotlinx.serialization) ship their own consumer rules in their AARs/JARs; the rules
# below cover reflection and serialization paths in this app plus a defensive safety net.

# Keep line numbers for readable Play Console / Crashlytics stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---- kotlinx.serialization ----
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.**
-dontwarn kotlinx.serialization.**

# App models are decoded from the remote movie/comment JSON and from SharedPreferences.
# Keep them whole so field names and generated serializers survive shrinking.
-keep class com.threepointogames.movierecap.model.** { *; }

# Any other @Serializable class in the app (e.g. download metadata): keep the generated
# serializer and the companion/INSTANCE accessors the runtime looks up.
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclassmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers @kotlinx.serialization.Serializable class com.threepointogames.movierecap.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

# ---- Google Play Billing ----
-keep class com.android.billingclient.api.** { *; }
-keep class com.android.vending.billing.** { *; }

# ---- AdMob / UMP / Play services ----
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-dontwarn com.google.android.gms.**

# ---- Firebase ----
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
