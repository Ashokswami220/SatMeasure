import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
}

android {
    namespace = "com.pixxelight.satmeasure"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.pixxelight.satmeasure"
        minSdk = 24
        targetSdk = 36
        versionCode = 6
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val localProperties = Properties()
        val localPropertiesFile = rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            localProperties.load(localPropertiesFile.inputStream())
        }
        val mapsApiKey = localProperties.getProperty("MAPS_API_KEY") ?: ""
        val releaseAdMobAppId = localProperties.getProperty("ADMOB_APP_ID")
            ?: "ca-app-pub-3940256099942544~3347511713"
        val releaseRewardedCloudSaveId = localProperties.getProperty("ADMOB_REWARDED_CLOUD_SAVE_ID")
            ?: "ca-app-pub-3940256099942544/5224354917"
        val releaseRewardedPdfExportId = localProperties.getProperty("ADMOB_REWARDED_PDF_EXPORT_ID")
            ?: "ca-app-pub-3940256099942544/5224354917"
        val revenueCatReleaseKey = localProperties.getProperty("REVENUECAT_ANDROID_KEY") ?: ""
        val revenueCatTestKey = localProperties.getProperty("REVENUECAT_TEST_KEY") ?: revenueCatReleaseKey

        // Expose API key safely to Manifest and Kotlin BuildConfig (for Places SDK init)
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        manifestPlaceholders["ADMOB_APP_ID"] = releaseAdMobAppId
        buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
        buildConfigField("String", "ADMOB_REWARDED_CLOUD_SAVE_ID", "\"$releaseRewardedCloudSaveId\"")
        buildConfigField("String", "ADMOB_REWARDED_PDF_EXPORT_ID", "\"$releaseRewardedPdfExportId\"")
        buildConfigField("String", "REVENUECAT_API_KEY", "\"$revenueCatReleaseKey\"")
    }

    buildTypes {
        debug {
            // Always use Google's official AdMob test IDs in debug builds to prevent invalid traffic.
            manifestPlaceholders["ADMOB_APP_ID"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField(
                "String",
                "ADMOB_REWARDED_CLOUD_SAVE_ID",
                "\"ca-app-pub-3940256099942544/5224354917\""
            )
            buildConfigField(
                "String",
                "ADMOB_REWARDED_PDF_EXPORT_ID",
                "\"ca-app-pub-3940256099942544/5224354917\""
            )
            val debugLocalProperties = Properties()
            val debugLocalPropertiesFile = rootProject.file("local.properties")
            if (debugLocalPropertiesFile.exists()) {
                debugLocalProperties.load(debugLocalPropertiesFile.inputStream())
            }
            val rcTestKey = debugLocalProperties.getProperty("REVENUECAT_TEST_KEY")
                ?: debugLocalProperties.getProperty("REVENUECAT_ANDROID_KEY")
                ?: ""
            buildConfigField("String", "REVENUECAT_API_KEY", "\"$rcTestKey\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true // REQUIRED to use BuildConfig in Kotlin
        resValues = true
    }

    // Keep all 13 app languages bundled in Play Store .aab installs so the in-app
    // language switcher always works regardless of the user's phone system language (~93 KB total).
    bundle {
        language {
            enableSplit = false
        }
    }
}

dependencies {
    implementation(libs.lottie.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    implementation("androidx.compose.ui:ui-text-google-fonts:1.7.5")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.compose.material:material-icons-extended:1.7.6")
    implementation("androidx.datastore:datastore-preferences:1.0.0")

    // Google Maps & Places SDK
    implementation(libs.maps.compose)
    implementation(libs.play.services.maps)
    implementation(libs.places)

    // Google AdMob & UMP Consent SDK (Rewarded Ads only)
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)

    // RevenueCat + Google Play Billing + Play Install Referrer
    implementation(libs.revenuecat.purchases)
    implementation(libs.install.referrer)

    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.functions)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.work.runtime.ktx)

    // Hilt DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Auth
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation("io.coil-kt:coil-compose:2.6.0")
}