# Add project specific ProGuard rules here.

# --- SECURITY RULES FOR GSON ---
# Keep the Motor data class names so JSON parsing works
-keep class com.hl.motorlist.Motor { *; }

# Keep generic Gson classes
-keep class com.google.gson.** { *; }
-keep interface com.google.gson.** { *; }