#include <jni.h>
#include <string>
#include <vector>
#include <cstdint>
#include "ballistics.hpp"

// Forward declarations from maps_native.cpp & skins_native.cpp
namespace draven {
    struct MapBox {
        float cx, cy, cz, sx, sy, sz;
        int tag;
        bool solid;
        bool walkableTop;
    };
    struct LoadedMap {
        std::string id;
        std::string archetype;
        std::string surface;
        float halfExtent;
        float spawnX, spawnY, spawnZ, spawnYaw;
        std::vector<MapBox> boxes;
    };
    void loadMapNative(const std::string& mapId);
    const LoadedMap& getCurrentMap();
    void resolveMoveNative(float oldX, float oldY, float oldZ, float reqX, float reqZ, float radius,
                           float& outX, float& outY, float& outZ);
    bool isLineBlockedNative(float x0, float y0, float z0, float x1, float y1, float z1);
    void generateSkinRGBA(int patternId, uint32_t colorA, uint32_t colorB, uint32_t seed, int size, std::vector<uint8_t>& outRgba);
    void buildWeaponMesh(int weaponId, std::vector<float>& out);
}

static std::string jstr(JNIEnv* env, jstring s) {
    if (!s) return "";
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string out = c ? c : "";
    if (c) env->ReleaseStringUTFChars(s, c);
    return out;
}

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_standoff_casesim_NativeEngine_nativeGetVersion(JNIEnv* env, jclass) {
    return env->NewStringUTF("DRAVEN-NDK 3.1.0 (C++17)");
}

JNIEXPORT jfloatArray JNICALL
Java_com_standoff_casesim_NativeEngine_nativeLoadMap(JNIEnv* env, jclass, jstring mapId) {
    draven::loadMapNative(jstr(env, mapId));
    const auto& m = draven::getCurrentMap();
    std::vector<float> flat;
    flat.reserve(m.boxes.size() * 7);
    for (const auto& b : m.boxes) {
        flat.push_back(b.cx); flat.push_back(b.cy); flat.push_back(b.cz);
        flat.push_back(b.sx); flat.push_back(b.sy); flat.push_back(b.sz);
        flat.push_back(static_cast<float>(b.tag));
    }
    jfloatArray arr = env->NewFloatArray(static_cast<jsize>(flat.size()));
    if (arr && !flat.empty()) {
        env->SetFloatArrayRegion(arr, 0, static_cast<jsize>(flat.size()), flat.data());
    }
    return arr;
}

JNIEXPORT jfloatArray JNICALL
Java_com_standoff_casesim_NativeEngine_nativeGetMapMeta(JNIEnv* env, jclass) {
    const auto& m = draven::getCurrentMap();
    float meta[5] = { m.halfExtent, m.spawnX, m.spawnY, m.spawnZ, m.spawnYaw };
    jfloatArray arr = env->NewFloatArray(5);
    env->SetFloatArrayRegion(arr, 0, 5, meta);
    return arr;
}

// team: 0 = CT (north/defender), 1 = T (south/attacker)
JNIEXPORT jfloatArray JNICALL
Java_com_standoff_casesim_NativeEngine_nativeGetTeamSpawn(JNIEnv* env, jclass, jint team) {
    const auto& m = draven::getCurrentMap();
    float sx = (team == 0) ? -m.spawnX : m.spawnX;
    float sy = m.spawnY;
    float sz = (team == 0) ? (-m.spawnZ * 0.86f) : (m.spawnZ * 0.86f);
    float yaw = (team == 0) ? 180.0f : 0.0f;
    float sp[4] = { sx, sy, sz, yaw };
    jfloatArray arr = env->NewFloatArray(4);
    env->SetFloatArrayRegion(arr, 0, 4, sp);
    return arr;
}

JNIEXPORT jstring JNICALL
Java_com_standoff_casesim_NativeEngine_nativeGetMapArchetype(JNIEnv* env, jclass) {
    return env->NewStringUTF(draven::getCurrentMap().archetype.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_standoff_casesim_NativeEngine_nativeGetMapSurface(JNIEnv* env, jclass) {
    return env->NewStringUTF(draven::getCurrentMap().surface.c_str());
}

JNIEXPORT jfloatArray JNICALL
Java_com_standoff_casesim_NativeEngine_nativeResolveMove(
    JNIEnv* env, jclass, jfloat oldX, jfloat oldY, jfloat oldZ, jfloat reqX, jfloat reqZ, jfloat radius) {
    float ox, oy, oz;
    draven::resolveMoveNative(oldX, oldY, oldZ, reqX, reqZ, radius, ox, oy, oz);
    float res[3] = { ox, oy, oz };
    jfloatArray arr = env->NewFloatArray(3);
    env->SetFloatArrayRegion(arr, 0, 3, res);
    return arr;
}

JNIEXPORT jboolean JNICALL
Java_com_standoff_casesim_NativeEngine_nativeIsBlocked(
    JNIEnv*, jclass, jfloat x0, jfloat y0, jfloat z0, jfloat x1, jfloat y1, jfloat z1) {
    return draven::isLineBlockedNative(x0, y0, z0, x1, y1, z1) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloatArray JNICALL
Java_com_standoff_casesim_NativeEngine_nativeComputeBallistics(
    JNIEnv* env, jclass, jint weaponId, jint sprayCount, jboolean isHeadshot, jfloat distMeters, jboolean scoped, jboolean crouched) {
    auto r = draven::computeShot(weaponId, sprayCount, isHeadshot == JNI_TRUE, distMeters, scoped == JNI_TRUE, crouched == JNI_TRUE);
    const auto& w = draven::getWeaponSpec(weaponId);
    float out[8] = {
        r.damage, r.recoilPitch, r.recoilYaw, r.spreadDeg, r.falloffFactor,
        w.fireIntervalSec, static_cast<float>(w.magSize), w.reloadSec
    };
    jfloatArray arr = env->NewFloatArray(8);
    env->SetFloatArrayRegion(arr, 0, 8, out);
    return arr;
}

JNIEXPORT jfloatArray JNICALL
Java_com_standoff_casesim_NativeEngine_nativeGetWeaponMesh(JNIEnv* env, jclass, jint weaponId) {
    std::vector<float> mesh;
    draven::buildWeaponMesh(weaponId, mesh);
    jfloatArray arr = env->NewFloatArray(static_cast<jsize>(mesh.size()));
    if (arr && !mesh.empty()) {
        env->SetFloatArrayRegion(arr, 0, static_cast<jsize>(mesh.size()), mesh.data());
    }
    return arr;
}

JNIEXPORT jbyteArray JNICALL
Java_com_standoff_casesim_NativeEngine_nativeGenerateSkinRGBA(
    JNIEnv* env, jclass, jint patternId, jint colorA, jint colorB, jint seed, jint size) {
    int sz = size < 32 ? 32 : (size > 256 ? 256 : size);
    std::vector<uint8_t> rgba;
    draven::generateSkinRGBA(patternId, static_cast<uint32_t>(colorA), static_cast<uint32_t>(colorB),
                             static_cast<uint32_t>(seed), sz, rgba);
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(rgba.size()));
    if (arr && !rgba.empty()) {
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(rgba.size()), reinterpret_cast<const jbyte*>(rgba.data()));
    }
    return arr;
}

} // extern "C"
