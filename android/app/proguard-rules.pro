# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep VPN service classes
-keep class com.zapret.android.vpn.** { *; }

# Keep domain filter classes
-keep class com.zapret.android.vpn.DomainFilter { *; }

# Keep packet processor
-keep class com.zapret.android.vpn.PacketProcessor { *; }

# Keep DPI bypass
-keep class com.zapret.android.vpn.DpiBypass { *; }

