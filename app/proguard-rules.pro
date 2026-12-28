# Keep the JavaScript bridge methods reachable if minification is ever enabled.
-keepclassmembers class com.tnw.harucontrol.HaruBridge {
    @android.webkit.JavascriptInterface <methods>;
}
