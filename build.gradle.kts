plugins {
    id("com.android.application") version "8.9.3" apply false
    id("org.jetbrains.kotlin.android") version "1.8.10" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "1.8.10" apply false
    // 4.4.1+ is required by the Crashlytics Gradle plugin 3.x.
    id("com.google.gms.google-services") version "4.4.2" apply false
    // Crashlytics Gradle plugin 3.x: supports AGP 8.1+ / Gradle 8; uploads R8 mapping files.
    id("com.google.firebase.crashlytics") version "3.0.2" apply false
}
