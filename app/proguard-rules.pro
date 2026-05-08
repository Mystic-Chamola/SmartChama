# --- Firebase / Crashlytics ---
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**

# --- Hilt / Dagger ---
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class com.google.dagger.** { *; }
-dontwarn dagger.**

# --- MPAndroidChart ---
-keep class com.github.mikephil.charting.** { *; }
-dontwarn com.github.mikephil.charting.**

# --- Accompanist ---
-keep class com.google.accompanist.** { *; }
-dontwarn com.google.accompanist.**

# --- Kotlin Coroutines / Flow ---
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# --- Keep our app classes (optional, but prevents reflection issues) ---
-keep class com.smartchama.app.** { *; }

# --- Preserve line numbers for crash reports ---
-keepattributes SourceFile,LineNumberTable

# --- Keep generated Hilt component factories ---
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentComponentBuilder