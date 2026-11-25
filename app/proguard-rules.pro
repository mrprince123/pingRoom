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
