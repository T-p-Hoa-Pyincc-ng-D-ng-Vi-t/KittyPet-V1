# Pyincc Pet release hardening.
# Keep rules are intentionally minimal; add only rules required by verified dependencies.

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
