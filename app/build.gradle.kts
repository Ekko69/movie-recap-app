import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

// Release signing is read from local.properties, which is gitignored, so the keystore
// passwords never enter the repository. With any value missing the release build is left
// unsigned rather than failing, so debug and CI builds keep working without the key.
val releaseSigning = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val hasReleaseSigning = listOf(
    "RELEASE_STORE_FILE", "RELEASE_STORE_PASSWORD", "RELEASE_KEY_ALIAS", "RELEASE_KEY_PASSWORD"
).all { !releaseSigning.getProperty(it).isNullOrBlank() }

android {
    namespace = "com.threepointogames.movierecap"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.threepointogames.movierecap"
        minSdk = 24
        targetSdk = 36
        versionCode = 20
        versionName = "2.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getProperty("RELEASE_STORE_FILE"))
                storePassword = releaseSigning.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = releaseSigning.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = releaseSigning.getProperty("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // No crash reports from development builds (read by the Crashlytics SDK from the
            // manifest); debug builds are not minified, so there is no mapping to upload.
            manifestPlaceholders["crashlyticsCollectionEnabled"] = false
        }
        release {
            manifestPlaceholders["crashlyticsCollectionEnabled"] = true
            // Release builds upload the R8 mapping file to Crashlytics (the plugin's default
            // for minified builds) so stack traces are deobfuscated in the console.
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.4.3"
    }
    // packaging block removed for simplicity
    // packaging {
    //    resources {
    //        excludes += "/META-INF/{AL2.0,LGPL2.1}"
    //    }
    // }
}

dependencies {

    implementation("androidx.core:core-ktx:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.2")
    implementation("androidx.lifecycle:lifecycle-process:2.6.2")
    
    // Compose
    // activity-compose was previously only on the classpath transitively (via
    // navigation-compose); declared explicitly since we use ComponentActivity,
    // setContent and BackHandler directly.
    implementation("androidx.activity:activity-compose:1.7.1")
    implementation("androidx.compose.ui:ui:1.4.3")
    implementation("androidx.compose.ui:ui-graphics:1.4.3")
    implementation("androidx.compose.ui:ui-tooling-preview:1.4.3")
    implementation("androidx.compose.material3:material3:1.1.1")
    
    // Navigation
    implementation("androidx.navigation:navigation-compose:2.7.2")

    // Video - Media3 (ExoPlayer)
    implementation("androidx.media3:media3-exoplayer:1.1.1")
    implementation("androidx.media3:media3-ui:1.1.1")
    implementation("androidx.media3:media3-common:1.1.1")
    
    // Image Loading
    implementation("io.coil-kt:coil-compose:2.4.0")

    // JSON Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.4.3")
    debugImplementation("androidx.compose.ui:ui-tooling:1.4.3")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.4.3")
    // AdMob
    implementation("com.google.android.gms:play-services-ads:23.6.0")

    // Google Play Billing
    implementation("com.android.billingclient:billing:8.3.0")

    // GDPR consent (UMP)
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")

    // Firebase Analytics
    implementation(platform("com.google.firebase:firebase-bom:32.3.1"))
    implementation("com.google.firebase:firebase-analytics-ktx")
    // Remote Config: ad-pressure and monetization knobs tunable without a new build.
    implementation("com.google.firebase:firebase-config-ktx")
    // Crash reporting; collection is disabled in debug builds via the manifest.
    implementation("com.google.firebase:firebase-crashlytics-ktx")
}
