package com.standoff.casesim;

/**
 * JNI bridge to compiled C++17 engine (libdraven_native.so).
 * Handles all 48 distinct 3D map blueprints, AABB slide + ramp collision,
 * line-of-sight blocking, ballistics, weapon viewmodel meshes, and PBR skin textures.
 */
public final class NativeEngine {
    private static final boolean LOADED;

    static {
        boolean ok = false;
        try {
            System.loadLibrary("draven_native");
            ok = true;
        } catch (Throwable ignored) {
            ok = false;
        }
        LOADED = ok;
    }

    private NativeEngine() {}

    public static boolean isLoaded() {
        return LOADED;
    }

    public static native String nativeGetVersion();
    public static native float[] nativeLoadMap(String mapId);
    public static native float[] nativeGetMapMeta();
    public static native float[] nativeGetTeamSpawn(int team);
    public static native String nativeGetMapArchetype();
    public static native String nativeGetMapSurface();
    public static native float[] nativeResolveMove(float oldX, float oldY, float oldZ, float reqX, float reqZ, float radius);
    public static native boolean nativeIsBlocked(float x0, float y0, float z0, float x1, float y1, float z1);
    public static native float[] nativeComputeBallistics(int weaponId, int sprayCount, boolean isHeadshot, float distMeters, boolean scoped, boolean crouched);
    public static native float[] nativeGetWeaponMesh(int weaponId);
    public static native byte[] nativeGenerateSkinRGBA(int patternId, int colorA, int colorB, int seed, int size);
}
