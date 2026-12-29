# KeySoft Self-Brailling AIDL interface, Stub, and Proxy
-keep class com.humanware.keysoftsdk.selfbrailling.aidl.** { *; }

# Android manifest components and Monarch accessibility view
-keep class com.bubblebreaker.monarch.XmlResource { *; }
-keep class com.bubblebreaker.monarch.android.MainActivity { *; }
-keep class com.bubblebreaker.monarch.android.MenuActivity { *; }
-keep class com.bubblebreaker.monarch.android.MonarchBrailleView { *; }

# Core enums serialized by name via enumValues<T>()
-keep enum com.bubblebreaker.monarch.core.** { *; }

# Strip any remaining verbose/debug log calls
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
