plugins {
    id("com.android.application") version "9.4.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21" apply false
    // Gemini qua Firebase AI Logic (23/12/2026). Chỉ áp vào app khi có app/google-services.json.
    id("com.google.gms.google-services") version "4.6.0" apply false
}
