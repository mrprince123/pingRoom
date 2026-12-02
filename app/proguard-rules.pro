# PingRoom Proguard Rules for R8 Optimization

# Keep WebRTC Native & Java wrappers
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# Keep Firebase & App Data Models serialized with Firestore/Database reflection
-keepclassmembers class com.example.pingroom.data.model.** {
    <fields>;
    <init>(...);
}
-keep class com.example.pingroom.data.model.** { *; }
-keepclassmembers class com.example.pingroom.friends.domain.** {
    <fields>;
    <init>(...);
}
-keep class com.example.pingroom.friends.domain.** { *; }
-keepclassmembers class com.example.pingroom.call.data.** {
    <fields>;
    <init>(...);
}
-keep class com.example.pingroom.call.data.** { *; }

# Coil image loader
-dontwarn coil.**
-keep class coil.** { *; }

# Credential Manager & Google Play Services
-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.android.libraries.identity.googleid.**

# MediaPipe & MLKit
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-keep class com.google.common.flogger.** { *; }
-dontwarn com.google.common.flogger.**
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn javax.lang.model.**

# Friend Circles Firestore model
-keepclassmembers class com.example.pingroom.friends.ui.FriendCircle {
    <fields>;
    <init>(...);
}
-keep class com.example.pingroom.friends.ui.FriendCircle { *; }

# WorkManager, Room & Startup (reflection instantiation of WorkDatabase_Impl & Workers)
-keep class com.example.pingroom.chat.worker.** { *; }
-keep class * extends androidx.room.RoomDatabase {
    <init>(...);
}
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class androidx.work.** { *; }
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class androidx.startup.** { *; }
-dontwarn androidx.biometric.**
