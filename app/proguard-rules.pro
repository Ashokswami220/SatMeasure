# PinPlot (com.pixxelight.satmeasure) Release R8 / ProGuard Rules

# Preserve readable file names and line numbers for Firebase Crashlytics stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep runtime annotations & generic signatures needed by Firestore, Hilt, and Coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Firestore POJOs, domain models & enums accessed via valueOf() / entries / reflection
-keep class com.pixxelight.satmeasure.data.model.** { *; }
-keep class com.pixxelight.satmeasure.domain.model.** { *; }
-keep class com.pixxelight.satmeasure.data.remote.AppLegalConfig { *; }
-keep class com.pixxelight.satmeasure.data.remote.RemoteAnnouncementConfig { *; }
-keep class com.pixxelight.satmeasure.data.settings.ThemeMode { *; }
-keep class com.pixxelight.satmeasure.data.settings.DebugPlanOverride { *; }
-keep class com.pixxelight.satmeasure.data.settings.DebugCurrencyOverride { *; }
-keep class com.pixxelight.satmeasure.data.settings.AutoBannerSignals { *; }
-keep class com.pixxelight.satmeasure.utils.TopBannerActionType { *; }
-keep class com.pixxelight.satmeasure.utils.TopBannerIconKey { *; }
-keep class com.pixxelight.satmeasure.utils.TopBannerAudience { *; }
-keep class com.pixxelight.satmeasure.ui.paywall.PaywallPlanOption { *; }
-keep class com.pixxelight.satmeasure.ui.paywall.ActivePremiumTier { *; }
-keep class com.pixxelight.satmeasure.ui.map.models.** { *; }

# Classes instantiated by Android / WorkManager / App Startup / FCM reflection
-keep class com.pixxelight.satmeasure.data.notifications.LocalReminderWorker { *; }
-keep class com.pixxelight.satmeasure.data.notifications.PinPlotFirebaseMessagingService { *; }
-keep class androidx.work.** { *; }
-keep class * extends androidx.startup.Initializer { *; }

# Keep @androidx.annotation.Keep classes & members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# DataStore Preferences protobuf safety under R8 Full Mode
-keep class androidx.datastore.preferences.** { *; }

# RevenueCat + Google Play Billing safety rules
-keep class com.revenuecat.purchases.** { *; }
-dontwarn com.revenuecat.purchases.**

# Google Play Services / Maps / Places / AdMob / UMP / Credentials / Lottie safety
-keep class com.google.android.gms.** { *; }
-keep class com.google.android.libraries.places.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.ump.** { *; }
-keep class com.airbnb.lottie.** { *; }
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.libraries.places.**
-dontwarn com.google.android.ump.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
