# The accessibility service is declared in the manifest and bound by the system.
# Keeping the class name avoids surprises if a future R8 version rewrites it.
-keep class com.cleankets.app.accessibility.CleanketsAccessibilityService { *; }
