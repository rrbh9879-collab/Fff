#pragma once
#include <cmath>
#include <algorithm>

namespace draven {

struct Vec3 {
    float x, y, z;
    float length() const { return std::sqrt(x * x + y * y + z * z); }
};

struct WeaponSpec {
    int id;
    float baseDamage;
    float armorPen;
    float hsMult;
    float fireIntervalSec;
    int magSize;
    float reloadSec;
    float recoilPitchDeg;
    float recoilYawDeg;
    float baseSpreadDeg;
    float falloffPerMeter;
    float maxRange;
    bool silenced;
    bool isMelee;
    bool isSniper;
};

// 0=AKR-12, 1=M4A1-S, 2=AWM, 3=Deagle, 4=USP-S, 5=P90, 6=SM1014, 7=Karambit
inline const WeaponSpec& getWeaponSpec(int weaponId) {
    static const WeaponSpec SPECS[8] = {
        {0, 36.0f, 0.78f, 3.6f, 0.100f, 30, 2.30f, 2.25f, 0.85f, 0.42f, 0.0085f, 160.0f, false, false, false},
        {1, 31.0f, 0.70f, 3.4f, 0.088f, 25, 2.15f, 1.55f, 0.55f, 0.30f, 0.0075f, 155.0f, true,  false, false},
        {2, 118.0f,0.97f, 4.0f, 1.250f,  5, 3.20f, 4.80f, 0.90f, 0.06f, 0.0020f, 220.0f, false, false, true },
        {3, 56.0f, 0.90f, 3.8f, 0.280f,  7, 1.85f, 3.80f, 1.15f, 0.45f, 0.0110f, 120.0f, false, false, false},
        {4, 30.0f, 0.54f, 3.5f, 0.155f, 12, 1.65f, 1.25f, 0.40f, 0.28f, 0.0120f, 105.0f, true,  false, false},
        {5, 23.0f, 0.65f, 2.9f, 0.068f, 50, 2.55f, 1.10f, 0.72f, 0.88f, 0.0145f,  95.0f, false, false, false},
        {6, 20.0f, 0.48f, 2.0f, 0.360f,  7, 2.40f, 4.20f, 1.40f, 3.60f, 0.0280f,  45.0f, false, false, false},
        {7, 65.0f, 1.00f, 2.2f, 0.420f,  1, 0.10f, 0.00f, 0.00f, 0.00f, 0.0000f,   3.2f, false, true,  false}
    };
    if (weaponId < 0 || weaponId > 7) return SPECS[0];
    return SPECS[weaponId];
}

struct ShotResult {
    float damage;
    float recoilPitch;
    float recoilYaw;
    float spreadDeg;
    float falloffFactor;
};

inline ShotResult computeShot(int weaponId, int sprayCount, bool isHeadshot, float distanceMeters, bool scoped, bool crouched) {
    const WeaponSpec& w = getWeaponSpec(weaponId);
    float dist = std::max(0.0f, distanceMeters);
    float falloff = w.isMelee ? 1.0f : std::max(0.32f, 1.0f - dist * w.falloffPerMeter);
    float dmg = w.baseDamage * falloff * (isHeadshot ? w.hsMult : 1.0f);
    if (!isHeadshot) dmg *= (0.72f + 0.28f * w.armorPen);
    float sIdx = static_cast<float>(std::min(20, std::max(0, sprayCount)));
    float stanceMult = crouched ? 0.68f : 1.0f;
    float scopeMult = scoped ? 0.22f : 1.0f;
    float pitch = w.recoilPitchDeg * (1.0f + std::min(1.65f, sIdx * 0.13f)) * stanceMult;
    float yawPattern = std::sin(sIdx * 0.85f) * (0.45f + sIdx * 0.08f);
    float yaw = w.recoilYawDeg * yawPattern * stanceMult;
    float spread = (w.baseSpreadDeg + sIdx * 0.14f) * stanceMult * scopeMult;
    return {dmg, pitch, yaw, spread, falloff};
}

} // namespace draven
