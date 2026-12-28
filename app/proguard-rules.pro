# PinPlot (com.pixxelight.satmeasure) Release R8 / ProGuard Rules

# Preserve readable file names and line numbers for Firebase Crashlytics stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep runtime annotations & generic signatures needed by Firestore, Hilt, and Coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Firestore POJOs & domain data models (prevent field/constructor stripping during serialization)
-keep class com.pixxelight.satmeasure.data.model.** { *; }
-keep class com.pixxelight.satmeasure.domain.model.** { *; }
-keep class com.pixxelight.satmeasure.data.remote.AppLegalConfig { *; }
-keep class com.pixxelight.satmeasure.data.remote.RemoteAnnouncementConfig { *; }

# Classes instantiated by Android / WorkManager / FCM reflection
-keep class com.pixxelight.satmeasure.data.notifications.LocalReminderWorker { *; }
-keep class com.pixxelight.satmeasure.data.notifications.PinPlotFirebaseMessagingService { *; }

# Keep @androidx.annotation.Keep classes & members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# RevenueCat + Google Play Billing safety rules
-keep class com.revenuecat.purchases.** { *; }
-dontwarn com.revenuecat.purchases.**

# Google Play Services / Maps / Places / AdMob / UMP / Credentials safety
-keep class com.google.android.gms.** { *; }
-keep class com.google.android.ump.** { *; }
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.ump.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
