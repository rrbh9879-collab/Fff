#include <cmath>
#include <cstdint>
#include <vector>
#include <algorithm>
#include <cstring>

namespace draven {

static inline float hash2(int x, int y, uint32_t seed) {
    uint32_t h = static_cast<uint32_t>(x) * 374761393u + static_cast<uint32_t>(y) * 668265263u + seed * 1442695041u;
    h = (h ^ (h >> 13u)) * 1274126177u;
    return static_cast<float>((h ^ (h >> 16u)) & 0xFFFFu) / 65535.0f;
}

static inline float smoothNoise(float x, float y, uint32_t seed) {
    int ix = static_cast<int>(std::floor(x));
    int iy = static_cast<int>(std::floor(y));
    float fx = x - ix, fy = y - iy;
    fx = fx * fx * (3.0f - 2.0f * fx);
    fy = fy * fy * (3.0f - 2.0f * fy);
    float a = hash2(ix, iy, seed);
    float b = hash2(ix + 1, iy, seed);
    float c = hash2(ix, iy + 1, seed);
    float d = hash2(ix + 1, iy + 1, seed);
    return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
}

static inline uint8_t clampByte(float v) {
    if (v < 0.0f) return 0;
    if (v > 255.0f) return 255;
    return static_cast<uint8_t>(v);
}

static inline void lerpColor(uint32_t ca, uint32_t cb, float t, float& r, float& g, float& b) {
    t = std::max(0.0f, std::min(1.0f, t));
    float ra = (ca >> 16) & 0xFF, ga = (ca >> 8) & 0xFF, ba = ca & 0xFF;
    float rb = (cb >> 16) & 0xFF, gb = (cb >> 8) & 0xFF, bb = cb & 0xFF;
    r = ra + (rb - ra) * t;
    g = ga + (gb - ga) * t;
    b = ba + (bb - ba) * t;
}

// Generate genuine PBR-style procedural skin RGBA8888 texture in C++
void generateSkinRGBA(int patternId, uint32_t colorA, uint32_t colorB, uint32_t seed, int size, std::vector<uint8_t>& outRgba) {
    outRgba.resize(static_cast<size_t>(size) * static_cast<size_t>(size) * 4);
    int p = ((patternId % 8) + 8) % 8;
    float inv = 1.0f / static_cast<float>(size);

    for (int y = 0; y < size; ++y) {
        float v = y * inv;
        for (int x = 0; x < size; ++x) {
            float u = x * inv;
            float t = 0.5f;
            float micro = (hash2(x, y, seed) - 0.5f) * 14.0f;
            float gloss = 1.0f;

            switch (p) {
                case 0: { // Damascus steel waves
                    float n = smoothNoise(u * 8.0f, v * 8.0f, seed) * 2.2f;
                    float wave = std::sin((u * 26.0f + v * 12.0f + n * 4.5f) * 3.14159f);
                    t = 0.5f + 0.5f * wave;
                    gloss = 0.90f + 0.22f * std::abs(wave);
                    break;
                }
                case 1: { // Carbon fiber twill weave
                    int cellX = (x / 6);
                    int cellY = (y / 6);
                    int diag = (cellX + cellY) & 1;
                    float fx = (x % 6) / 6.0f;
                    float fy = (y % 6) / 6.0f;
                    t = diag ? (0.18f + 0.65f * std::sin(fx * 3.14159f)) : (0.10f + 0.45f * std::sin(fy * 3.14159f));
                    gloss = diag ? 1.15f : 0.85f;
                    break;
                }
                case 2: { // Dragon / Tiger aggressive stripes
                    float n = smoothNoise(u * 6.0f, v * 10.0f, seed);
                    float stripe = std::sin((u * 14.0f + n * 5.0f - v * 6.0f) * 3.14159f);
                    t = stripe > 0.15f ? 0.92f : (stripe > -0.1f ? 0.52f : 0.08f);
                    break;
                }
                case 3: { // Fade prism anodized gradient
                    float diag = (u * 0.65f + v * 0.55f);
                    t = 0.5f + 0.5f * std::sin((diag * 2.2f + (seed % 7) * 0.3f) * 3.14159f);
                    float sheen = std::pow(std::max(0.0f, std::sin((u - v) * 3.14159f)), 4.0f);
                    gloss = 1.0f + sheen * 0.28f;
                    break;
                }
                case 4: { // Digital tactical camo
                    float q1 = hash2(static_cast<int>(u * 12), static_cast<int>(v * 12), seed);
                    float q2 = hash2(static_cast<int>(u * 24), static_cast<int>(v * 24), seed + 91);
                    t = (q1 * 0.65f + q2 * 0.35f) > 0.52f ? 0.85f : ((q1 > 0.3f) ? 0.45f : 0.10f);
                    gloss = 0.92f;
                    break;
                }
                case 5: { // Cyber circuit traces
                    int gx = x % 32, gy = y % 32;
                    bool trace = (gx == 4 || gy == 16) || (std::abs(gx - gy) <= 1 && gx > 16);
                    bool node = (std::abs(gx - 4) <= 2 && std::abs(gy - 16) <= 2);
                    t = node ? 1.0f : (trace ? 0.78f : 0.08f + 0.12f * smoothNoise(u * 10, v * 10, seed));
                    gloss = trace ? 1.25f : 0.88f;
                    break;
                }
                case 6: { // Marble with metallic gold veins
                    float n1 = smoothNoise(u * 5.0f, v * 5.0f, seed);
                    float n2 = smoothNoise(u * 12.0f + n1 * 2.0f, v * 12.0f, seed + 17);
                    float vein = 1.0f - std::abs(std::sin((u * 6.0f + n2 * 4.0f) * 3.14159f));
                    t = vein > 0.90f ? 1.0f : (0.12f + 0.35f * n1);
                    gloss = vein > 0.90f ? 1.32f : 0.96f;
                    break;
                }
                default: { // Anodized hex armor
                    float sx = u * 16.0f, sy = v * 16.0f;
                    float row = std::floor(sy);
                    float fx = std::fmod(sx + (static_cast<int>(row) % 2) * 0.5f, 1.0f) - 0.5f;
                    float fy = std::fmod(sy, 1.0f) - 0.5f;
                    float d = std::max(std::abs(fx), std::abs(fx) * 0.5f + std::abs(fy) * 0.866f);
                    t = d > 0.42f ? 0.92f : (0.20f + 0.40f * smoothNoise(u * 8, v * 8, seed));
                    gloss = d > 0.42f ? 1.20f : 0.94f;
                    break;
                }
            }

            float r, g, b;
            lerpColor(colorB, colorA, t, r, g, b);
            // Subtle wear edge darkening for realism
            float wear = 1.0f - 0.14f * std::pow(std::abs(v - 0.5f) * 2.0f, 3.0f);
            r = (r * gloss + micro) * wear;
            g = (g * gloss + micro) * wear;
            b = (b * gloss + micro) * wear;

            size_t idx = (static_cast<size_t>(y) * size + x) * 4;
            outRgba[idx + 0] = clampByte(r);
            outRgba[idx + 1] = clampByte(g);
            outRgba[idx + 2] = clampByte(b);
            outRgba[idx + 3] = 255;
        }
    }
}

// Helper to append a box part: cx,cy,cz, sx,sy,sz, colorTag (0=skin, 1=darkMetal, 2=steel, 3=polymer, 4=goldAccent)
static void pushPart(std::vector<float>& out, float cx, float cy, float cz, float sx, float sy, float sz, float matTag) {
    out.push_back(cx); out.push_back(cy); out.push_back(cz);
    out.push_back(sx); out.push_back(sy); out.push_back(sz);
    out.push_back(matTag);
}

// C++ detailed multi-part 3D viewmodel weapon parts (rendered with native skin PBR texture)
void buildWeaponMesh(int weaponId, std::vector<float>& out) {
    out.clear();
    switch (weaponId) {
        case 7: // Karambit curved blade + finger ring + ergonomic grip
            // Ergonomic handle segments
            pushPart(out, 0.0f, -0.02f, 0.08f, 0.036f, 0.055f, 0.16f, 3.0f);
            pushPart(out, 0.0f, -0.04f, 0.18f, 0.034f, 0.050f, 0.08f, 1.0f);
            // Finger ring segments (hex approximation)
            for (int i = 0; i < 6; ++i) {
                float a = i * 3.14159f / 3.0f;
                pushPart(out, 0.0f, -0.05f + std::sin(a) * 0.040f, 0.245f + std::cos(a) * 0.040f, 0.020f, 0.018f, 0.018f, 4.0f);
            }
            // Curved hawkbill blade segments (skin textured!)
            for (int i = 0; i < 7; ++i) {
                float t = i / 6.0f;
                float z = -0.02f - t * 0.25f;
                float y = -0.01f - t * t * 0.09f;
                float h = 0.048f * (1.0f - t * 0.72f);
                pushPart(out, 0.0f, y, z, 0.014f, h, 0.048f, 0.0f);
            }
            break;

        case 2: // AWM Sniper w/ fluted barrel, high-power scope, muzzle brake, bipod
            pushPart(out, 0.0f, 0.00f, 0.05f, 0.068f, 0.095f, 0.42f, 0.0f); // Main body chassis
            pushPart(out, 0.0f, -0.02f, 0.38f, 0.058f, 0.110f, 0.30f, 0.0f); // Thumbhole stock
            pushPart(out, 0.0f, 0.02f, 0.34f, 0.042f, 0.032f, 0.14f, 3.0f);  // Cheek rest
            pushPart(out, 0.0f, -0.09f, 0.02f, 0.052f, 0.095f, 0.11f, 1.0f); // Box mag
            pushPart(out, 0.0f, -0.09f, 0.20f, 0.040f, 0.120f, 0.05f, 3.0f); // Grip
            pushPart(out, 0.0f, 0.02f, -0.45f, 0.028f, 0.028f, 0.68f, 2.0f); // Long barrel
            pushPart(out, 0.0f, 0.02f, -0.82f, 0.046f, 0.044f, 0.09f, 1.0f); // Muzzle brake
            // Scope mounts + optic tube + objective bell
            pushPart(out, 0.0f, 0.06f, 0.06f, 0.036f, 0.036f, 0.035f, 1.0f);
            pushPart(out, 0.0f, 0.06f, -0.08f, 0.036f, 0.036f, 0.035f, 1.0f);
            pushPart(out, 0.0f, 0.098f, -0.02f, 0.046f, 0.046f, 0.32f, 1.0f);
            pushPart(out, 0.0f, 0.098f, -0.20f, 0.068f, 0.068f, 0.09f, 1.0f);
            pushPart(out, 0.0f, 0.098f, 0.14f, 0.056f, 0.056f, 0.05f, 1.0f);
            // Bolt handle
            pushPart(out, 0.045f, 0.015f, 0.12f, 0.045f, 0.018f, 0.018f, 4.0f);
            // Folded bipod
            pushPart(out, -0.032f, -0.035f, -0.34f, 0.016f, 0.016f, 0.24f, 1.0f);
            pushPart(out,  0.032f, -0.035f, -0.34f, 0.016f, 0.016f, 0.24f, 1.0f);
            break;

        case 3: // Desert Eagle heavy pistol
        case 4: // USP-S tactical pistol
            pushPart(out, 0.0f, 0.035f, -0.02f, 0.044f, 0.056f, 0.28f, 0.0f); // Slide (skin)
            pushPart(out, 0.0f, -0.01f, 0.02f, 0.040f, 0.038f, 0.24f, 2.0f);  // Frame
            pushPart(out, 0.0f, -0.085f, 0.08f, 0.038f, 0.130f, 0.072f, 3.0f);// Grip
            pushPart(out, 0.0f, 0.068f, -0.14f, 0.012f, 0.014f, 0.016f, 4.0f);// Front sight
            pushPart(out, 0.0f, 0.068f, 0.10f, 0.028f, 0.016f, 0.014f, 4.0f); // Rear sight
            if (weaponId == 4) { // Suppressor on USP-S
                pushPart(out, 0.0f, 0.032f, -0.29f, 0.034f, 0.034f, 0.27f, 1.0f);
            } else { // Compensator vent slots on Deagle
                pushPart(out, 0.0f, 0.035f, -0.17f, 0.046f, 0.058f, 0.04f, 1.0f);
            }
            break;

        case 5: // P90 bullpup SMG
            pushPart(out, 0.0f, 0.00f, 0.02f, 0.074f, 0.115f, 0.42f, 0.0f);
            pushPart(out, 0.0f, 0.066f, -0.04f, 0.058f, 0.028f, 0.34f, 1.0f); // Top magazine
            pushPart(out, 0.0f, 0.095f, 0.04f, 0.034f, 0.034f, 0.12f, 1.0f);  // Red dot
            pushPart(out, 0.0f, 0.01f, -0.24f, 0.026f, 0.026f, 0.10f, 2.0f);  // Barrel tip
            break;

        case 6: // SM1014 tactical shotgun
            pushPart(out, 0.0f, 0.01f, 0.04f, 0.062f, 0.088f, 0.38f, 0.0f);
            pushPart(out, 0.0f, 0.025f, -0.34f, 0.036f, 0.036f, 0.44f, 2.0f); // Barrel
            pushPart(out, 0.0f, -0.018f, -0.30f, 0.032f, 0.032f, 0.38f, 1.0f);// Tube mag
            pushPart(out, 0.0f, -0.02f, -0.18f, 0.068f, 0.055f, 0.18f, 3.0f); // Forend
            pushPart(out, 0.0f, -0.025f, 0.32f, 0.050f, 0.098f, 0.24f, 3.0f); // Stock
            break;

        default: { // AKR-12 (0) & M4A1-S (1) full detailed rifles
            bool isM4 = (weaponId == 1);
            pushPart(out, 0.0f, 0.00f, 0.04f, 0.064f, 0.096f, 0.34f, 0.0f);  // Receiver
            pushPart(out, 0.0f, 0.008f, -0.24f, 0.054f, 0.072f, 0.26f, 0.0f);// Handguard
            // Picatinny rail teeth along top receiver
            for (int i = 0; i < 6; ++i) {
                pushPart(out, 0.0f, 0.054f, 0.16f - i * 0.055f, 0.030f, 0.012f, 0.022f, 1.0f);
            }
            // Holo optic sight
            pushPart(out, 0.0f, 0.084f, 0.02f, 0.042f, 0.040f, 0.085f, 1.0f);
            // Barrel + gas block + muzzle/suppressor
            pushPart(out, 0.0f, 0.018f, -0.49f, 0.026f, 0.026f, 0.32f, 2.0f);
            pushPart(out, 0.0f, 0.042f, -0.42f, 0.018f, 0.036f, 0.022f, 1.0f);
            if (isM4) {
                pushPart(out, 0.0f, 0.018f, -0.72f, 0.038f, 0.038f, 0.24f, 1.0f); // Suppressor
            } else {
                pushPart(out, 0.0f, 0.018f, -0.66f, 0.034f, 0.034f, 0.06f, 4.0f); // AK compensator
            }
            // Pistol grip & buttstock
            pushPart(out, 0.0f, -0.092f, 0.14f, 0.042f, 0.120f, 0.056f, 3.0f);
            pushPart(out, 0.0f, -0.008f, 0.34f, 0.046f, 0.082f, 0.28f, isM4 ? 3.0f : 0.0f);
            pushPart(out, 0.0f, -0.018f, 0.48f, 0.050f, 0.115f, 0.035f, 1.0f); // Buttpad
            // Magazine (curved for AKR-12, straight angled for M4)
            if (isM4) {
                pushPart(out, 0.0f, -0.105f, -0.04f, 0.038f, 0.145f, 0.072f, 1.0f);
            } else {
                pushPart(out, 0.0f, -0.085f, -0.04f, 0.038f, 0.095f, 0.074f, 0.0f);
                pushPart(out, 0.0f, -0.165f, -0.07f, 0.038f, 0.095f, 0.070f, 1.0f);
            }
            break;
        }
    }
}

} // namespace draven
