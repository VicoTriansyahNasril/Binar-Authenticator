# Hilt, Room, Navigation (type-safe routes via kotlinx.serialization), CameraX and ML Kit
# all ship consumer R8 rules, so no project-specific keeps are needed.

# Strip verbose/debug logging from release builds.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
