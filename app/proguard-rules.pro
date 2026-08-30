# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.

# Keep notification listener service
-keep class com.example.paymentalert.PaymentNotificationListener { *; }
