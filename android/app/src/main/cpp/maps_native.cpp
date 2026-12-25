#include <cmath>
#include <cstdint>
#include <string>
#include <vector>
#include <algorithm>

namespace draven {

// Part tags:
// 0 = floor / deck, 1 = wall / perimeter, 2 = crate / cover, 3 = ramp / stair,
// 4 = metal / catwalk / bridge, 5 = pillar / arch / torii, 6 = roof / silo / bastion, 7 = accent / core / target
struct MapBox {
    float cx, cy, cz;
    float sx, sy, sz;
    int tag;
    bool solid; // true = blocks player & bullets
    bool walkableTop;
};

struct LoadedMap {
    std::string id;
    std::string archetype;
    std::string surface;
    float halfExtent = 34.0f;
    float spawnX = 0.0f, spawnY = 0.0f, spawnZ = 24.0f;
    float spawnYaw = 0.0f;
    std::vector<MapBox> boxes;
};

static LoadedMap g_map;

static uint32_t fnvHash(const std::string& s) {
    uint32_t h = 2166136261u;
    for (unsigned char c : s) {
        h ^= c;
        h *= 16777619u;
    }
    return h;
}

static void addBox(float cx, float cy, float cz, float sx, float sy, float sz, int tag, bool solid = true, bool walkTop = true) {
    g_map.boxes.push_back({cx, cy, cz, sx, sy, sz, tag, solid, walkTop});
}

static void addPerimeter(float h, float wallH, int wallTag = 1) {
    addBox(0, -0.25f, 0, h * 2.0f + 4.0f, 0.5f, h * 2.0f + 4.0f, 0, false, true);
    addBox(0, wallH * 0.5f, -h, h * 2.0f + 2.0f, wallH, 1.6f, wallTag, true, false);
    addBox(0, wallH * 0.5f,  h, h * 2.0f + 2.0f, wallH, 1.6f, wallTag, true, false);
    addBox(-h, wallH * 0.5f, 0, 1.6f, wallH, h * 2.0f, wallTag, true, false);
    addBox( h, wallH * 0.5f, 0, 1.6f, wallH, h * 2.0f, wallTag, true, false);
}

static void addArch(float cx, float cz, float span, float height, float depth, bool alongX, int tag = 5) {
    float pThick = 1.6f;
    if (alongX) {
        addBox(cx - span * 0.5f, height * 0.5f, cz, pThick, height, depth, tag, true, false);
        addBox(cx + span * 0.5f, height * 0.5f, cz, pThick, height, depth, tag, true, false);
        addBox(cx, height + 0.9f, cz, span + pThick * 1.4f, 1.8f, depth + 0.4f, tag, true, false);
    } else {
        addBox(cx, height * 0.5f, cz - span * 0.5f, depth, height, pThick, tag, true, false);
        addBox(cx, height * 0.5f, cz + span * 0.5f, depth, height, pThick, tag, true, false);
        addBox(cx, height + 0.9f, cz, depth + 0.4f, 1.8f, span + pThick * 1.4f, tag, true, false);
    }
}

static void addRamp(float x0, float z0, float width, float length, float totalH, bool alongNegZ, int steps, int tag = 3) {
    for (int i = 0; i < steps; ++i) {
        float t = static_cast<float>(i + 1) / static_cast<float>(steps);
        float sh = totalH * t;
        float sl = length / static_cast<float>(steps);
        float off = (i + 0.5f) * sl;
        float cx = alongNegZ ? x0 : (x0 + off - length * 0.5f);
        float cz = alongNegZ ? (z0 - off + length * 0.5f) : z0;
        float sx = alongNegZ ? width : (sl + 0.1f);
        float sz = alongNegZ ? (sl + 0.1f) : width;
        addBox(cx, sh * 0.5f, cz, sx, sh, sz, tag, true, true);
    }
}

static void buildSandstoneClassic(uint32_t seed) {
    g_map.archetype = "Desert Double-Gates & Bombsites";
    g_map.surface = "sand";
    float h = 38.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 30.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 8.5f, 1);
    // Double mid gates with peek gap
    addBox(-5.2f, 4.0f, 0.0f, 7.6f, 8.0f, 1.6f, 1);
    addBox( 5.2f, 4.0f, 0.0f, 7.6f, 8.0f, 1.6f, 1);
    addBox(0.0f, 6.8f, 0.0f, 18.0f, 2.4f, 2.4f, 5, true, false); // lintel over mid gate
    // A site elevated platform + double ramp
    addBox(22.0f, 1.1f, -14.0f, 16.0f, 2.2f, 18.0f, 0, true, true);
    addRamp(22.0f, -2.0f, 6.0f, 6.0f, 2.2f, true, 6, 3);
    addRamp(11.0f, -14.0f, 6.0f, 6.0f, 2.2f, false, 6, 3);
    addBox(24.0f, 3.0f, -16.0f, 2.8f, 1.6f, 2.8f, 2); // site A stack
    addBox(18.0f, 3.0f, -19.0f, 2.6f, 1.6f, 2.6f, 2);
    // B site enclosed tunnels & arches
    addArch(-20.0f, -8.0f, 7.0f, 5.2f, 1.8f, true, 5);
    addArch(-20.0f, -22.0f, 7.0f, 5.2f, 1.8f, true, 5);
    addBox(-29.0f, 3.5f, -15.0f, 1.8f, 7.0f, 20.0f, 1);
    addBox(-11.0f, 3.5f, -15.0f, 1.8f, 7.0f, 14.0f, 1);
    addBox(-22.0f, 1.0f, -16.0f, 3.2f, 2.0f, 3.2f, 2);
    // Long corridor cover & mid crates
    addBox(11.0f, 3.8f, 16.0f, 1.6f, 7.6f, 18.0f, 1);
    addBox(-12.0f, 3.8f, 16.0f, 1.6f, 7.6f, 16.0f, 1);
    addBox(0.0f, 0.9f, 12.0f, 3.0f, 1.8f, 2.4f, 2);
    addBox(3.5f, 1.1f, -10.0f, 2.2f, 2.2f, 2.2f, 2);
    // Palm/bazaar variation props by seed
    float shift = (seed % 5) * 1.4f - 2.8f;
    addBox(-5.0f + shift, 0.9f, -24.0f, 4.0f, 1.8f, 2.2f, 2);
    addBox( 5.0f - shift, 1.1f,  20.0f, 3.2f, 2.2f, 2.2f, 2);
}

static void buildProvinceVillage(uint32_t seed) {
    g_map.archetype = "Bell-Tower Village & Sniper Terrace";
    g_map.surface = "stone";
    float h = 40.0f;
    g_map.halfExtent = h;
    g_map.spawnX = -2.0f; g_map.spawnZ = 31.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 9.0f, 1);
    // Central bell tower landmark
    addBox(0.0f, 7.5f, -4.0f, 6.2f, 15.0f, 6.2f, 5);
    addBox(0.0f, 15.6f, -4.0f, 7.6f, 1.6f, 7.6f, 6, false, false);
    addBox(0.0f, 18.2f, -4.0f, 3.8f, 4.2f, 3.8f, 6, false, false);
    // Narrow European cobblestone alleys (left & right houses)
    addBox(-14.0f, 4.5f, 10.0f, 12.0f, 9.0f, 14.0f, 1);
    addBox( 14.0f, 4.5f, 10.0f, 12.0f, 9.0f, 14.0f, 1);
    addBox(-18.0f, 4.5f, -14.0f, 10.0f, 9.0f, 12.0f, 1);
    addBox( 18.0f, 4.5f, -14.0f, 10.0f, 9.0f, 12.0f, 1);
    // Upper stone sniper terrace at back end
    addBox(0.0f, 1.6f, -29.0f, 34.0f, 3.2f, 10.0f, 0, true, true);
    addRamp(-19.0f, -24.0f, 5.0f, 7.0f, 3.2f, true, 7, 3);
    addRamp( 19.0f, -24.0f, 5.0f, 7.0f, 3.2f, true, 7, 3);
    // Terrace parapet pillars
    for (int i = -2; i <= 2; ++i) {
        addBox(i * 7.0f, 4.2f, -24.4f, 1.6f, 2.0f, 1.0f, 5);
    }
    // Fountain courtyard center
    addBox(0.0f, 0.7f, 14.0f, 5.4f, 1.4f, 5.4f, 5);
    addBox(0.0f, 1.9f, 14.0f, 1.2f, 2.2f, 1.2f, 5);
    addArch(-28.0f, -2.0f, 6.5f, 5.2f, 1.8f, false, 5);
    addArch( 28.0f, -2.0f, 6.5f, 5.2f, 1.8f, false, 5);
    float off = (seed % 3) * 2.0f;
    addBox(-28.0f, 1.0f, 16.0f - off, 3.0f, 2.0f, 2.0f, 2);
    addBox( 28.0f, 1.0f, 16.0f + off, 3.0f, 2.0f, 2.0f, 2);
}

static void buildFoundryIndustrial(uint32_t seed) {
    g_map.archetype = "Foundry Silos & Elevated Catwalks";
    g_map.surface = "metal";
    float h = 42.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 33.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 10.0f, 4);
    // 4 huge industrial silos
    float sx[] = {-24.0f, 24.0f, -24.0f, 24.0f};
    float sz[] = {-20.0f, -20.0f, 14.0f, 14.0f};
    for (int i = 0; i < 4; ++i) {
        addBox(sx[i], 6.5f, sz[i], 8.2f, 13.0f, 8.2f, 6);
        addBox(sx[i], 13.4f, sz[i], 9.0f, 0.9f, 9.0f, 4, false, false);
    }
    // Cross-shaped elevated steel catwalk bridge
    addBox(0.0f, 4.0f, 0.0f, 48.0f, 0.45f, 5.2f, 4, true, true);
    addBox(0.0f, 4.0f, 0.0f, 5.2f, 0.45f, 48.0f, 4, true, true);
    // Ramps up to catwalks
    addRamp(-26.0f, 0.0f, 4.6f, 8.5f, 4.0f, false, 8, 3);
    addRamp( 26.0f, 0.0f, 4.6f, 8.5f, 4.0f, false, 8, 3);
    addRamp(0.0f, 25.0f, 4.6f, 8.5f, 4.0f, true, 8, 3);
    // Heavy cargo crane spanning the center
    addBox(-12.0f, 6.0f, -6.0f, 1.4f, 12.0f, 1.4f, 4);
    addBox( 12.0f, 6.0f, -6.0f, 1.4f, 12.0f, 1.4f, 4);
    addBox(0.0f, 12.0f, -6.0f, 28.0f, 1.6f, 1.8f, 7, false, false);
    // Ground-level metal shipping containers
    addBox(-10.0f, 1.5f, 18.0f, 3.0f, 3.0f, 9.0f, 2);
    addBox( 10.0f, 1.5f, 18.0f, 3.0f, 3.0f, 9.0f, 2);
    addBox(-11.0f, 1.5f, -15.0f, 8.5f, 3.0f, 3.0f, 2);
    addBox( 11.0f, 1.5f, -15.0f, 8.5f, 3.0f, 3.0f, 2);
    if ((seed & 1) != 0) addBox(0.0f, 1.4f, -29.0f, 12.0f, 2.8f, 3.2f, 2);
}

static void buildFrostDepotDam(uint32_t seed) {
    g_map.archetype = "Snow Train Depot & Hydro Dam";
    g_map.surface = "snow";
    float h = 44.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 34.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 9.0f, 1);
    // Train tracks + armored freight cars along X= -10 and X= +10
    for (int row = 0; row < 2; ++row) {
        float x = row == 0 ? -12.0f : 12.0f;
        addBox(x, 0.12f, 0.0f, 3.6f, 0.24f, 76.0f, 4, false, true);
        addBox(x, 1.8f, -14.0f + (row * 6.0f), 3.4f, 3.6f, 12.5f, 6);
        addBox(x, 1.8f,  10.0f - (row * 5.0f), 3.4f, 3.6f, 11.0f, 2);
    }
    // Giant dam wall at north end with top sniper catwalk
    addBox(0.0f, 5.5f, -34.0f, 84.0f, 11.0f, 5.5f, 6, true, true);
    addBox(0.0f, 3.0f, -28.0f, 28.0f, 0.5f, 4.5f, 4, true, true);
    addRamp(-18.0f, -28.0f, 4.2f, 7.0f, 3.0f, false, 7, 3);
    // Two arctic watchtowers
    addBox(-30.0f, 4.5f, -6.0f, 5.0f, 9.0f, 5.0f, 5);
    addBox( 30.0f, 4.5f, -6.0f, 5.0f, 9.0f, 5.0f, 5);
    // Ice block barricades
    addBox(0.0f, 0.9f, -2.0f, 5.5f, 1.8f, 1.8f, 2);
    addBox(0.0f, 0.9f,  18.0f + (seed % 3) * 1.5f, 4.5f, 1.8f, 1.8f, 2);
    addBox(-26.0f, 1.2f, 18.0f, 6.0f, 2.4f, 3.0f, 2);
    addBox( 26.0f, 1.2f, 18.0f, 6.0f, 2.4f, 3.0f, 2);
}

static void buildSakuraPagoda(uint32_t seed) {
    g_map.archetype = "Pagoda Courtyard & 4 Torii Gates";
    g_map.surface = "wood";
    float h = 38.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 30.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 7.5f, 1);
    // Multi-tier Japanese Pagoda centerpiece
    addBox(0.0f, 0.6f, 0.0f, 14.0f, 1.2f, 14.0f, 0, true, true);
    addBox(0.0f, 3.4f, 0.0f, 9.2f, 4.6f, 9.2f, 5);
    addBox(0.0f, 6.0f, 0.0f, 13.5f, 0.8f, 13.5f, 6, false, false);
    addBox(0.0f, 8.6f, 0.0f, 6.2f, 4.4f, 6.2f, 5);
    addBox(0.0f, 11.2f, 0.0f, 10.0f, 0.8f, 10.0f, 6, false, false);
    addBox(0.0f, 13.2f, 0.0f, 3.6f, 3.6f, 3.6f, 7, false, false);
    // 4 Torii gates at N, S, E, W
    addArch(0.0f, -18.0f, 8.0f, 6.0f, 1.4f, true, 7);
    addArch(0.0f,  18.0f, 8.0f, 6.0f, 1.4f, true, 7);
    addArch(-18.0f, 0.0f, 8.0f, 6.0f, 1.4f, false, 7);
    addArch( 18.0f, 0.0f, 8.0f, 6.0f, 1.4f, false, 7);
    // Corner shrine pavilions & stone lanterns
    float c = 24.0f;
    addBox(-c, 2.2f, -c, 6.0f, 4.4f, 6.0f, 1);
    addBox( c, 2.2f, -c, 6.0f, 4.4f, 6.0f, 1);
    addBox(-c, 1.2f,  c, 4.2f, 2.4f, 4.2f, 2);
    addBox( c, 1.2f,  c, 4.2f, 2.4f, 4.2f, 2);
    if ((seed % 2) == 0) {
        addBox(-11.0f, 0.9f, 11.0f, 2.4f, 1.8f, 2.4f, 2);
        addBox( 11.0f, 0.9f, -11.0f, 2.4f, 1.8f, 2.4f, 2);
    }
}

static void buildReactorCore(uint32_t seed) {
    g_map.archetype = "Circular Reactor Core & Blast Corridors";
    g_map.surface = "concrete";
    float h = 44.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 34.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 11.0f, 4);
    // Glowing central energy core spire
    addBox(0.0f, 0.8f, 0.0f, 9.0f, 1.6f, 9.0f, 4, true, true);
    addBox(0.0f, 6.0f, 0.0f, 3.8f, 10.0f, 3.8f, 7);
    addBox(0.0f, 11.6f, 0.0f, 7.6f, 1.2f, 7.6f, 4, false, false);
    // Outer ring of 8 heavy octagonal blast pillars
    for (int i = 0; i < 8; ++i) {
        float a = i * 3.14159265f / 4.0f;
        float r = 17.5f;
        addBox(std::cos(a) * r, 4.2f, std::sin(a) * r, 3.2f, 8.4f, 3.2f, 5);
    }
    // 4 radial blast corridor walls
    addBox(0.0f, 2.4f, -29.0f, 18.0f, 4.8f, 2.0f, 1);
    addBox(0.0f, 2.4f,  29.0f, 18.0f, 4.8f, 2.0f, 1);
    addBox(-29.0f, 2.4f, 0.0f, 2.0f, 4.8f, 18.0f, 1);
    addBox( 29.0f, 2.4f, 0.0f, 2.0f, 4.8f, 18.0f, 1);
    // Elevated outer balcony rings
    addBox(-28.0f, 2.6f, -24.0f, 14.0f, 0.5f, 10.0f, 4, true, true);
    addBox( 28.0f, 2.6f, -24.0f, 14.0f, 0.5f, 10.0f, 4, true, true);
    addRamp(-28.0f, -15.0f, 4.4f, 8.0f, 2.6f, true, 6, 3);
    addRamp( 28.0f, -15.0f, 4.4f, 8.0f, 2.6f, true, 6, 3);
    addBox(0.0f, 1.0f, 14.0f + (seed % 3), 3.4f, 2.0f, 2.0f, 2);
}

static void buildDuelBridge(uint32_t seed) {
    g_map.archetype = "Long Arched Duel Bridge & Towers";
    g_map.surface = "stone";
    float h = 50.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 40.0f; g_map.spawnYaw = 0.0f;
    addBox(0.0f, -0.3f, 0.0f, 22.0f, 0.6f, h * 2.0f + 4.0f, 0, false, true);
    // Side bridge guard walls
    addBox(-11.0f, 1.1f, 0.0f, 1.4f, 2.2f, h * 2.0f, 5);
    addBox( 11.0f, 1.1f, 0.0f, 1.4f, 2.2f, h * 2.0f, 5);
    addBox(0.0f, 3.0f, -h, 24.0f, 6.0f, 1.8f, 1);
    addBox(0.0f, 3.0f,  h, 24.0f, 6.0f, 1.8f, 1);
    // Overhead cable arches every 24m
    for (int z = -24; z <= 24; z += 24) {
        addArch(0.0f, static_cast<float>(z), 21.0f, 8.5f, 1.8f, true, 4);
    }
    // Symmetric duel cover blocks
    addBox(-5.5f, 1.1f,  26.0f, 3.0f, 2.2f, 2.0f, 2);
    addBox( 5.5f, 1.1f,  26.0f, 3.0f, 2.2f, 2.0f, 2);
    addBox(-5.5f, 1.1f, -26.0f, 3.0f, 2.2f, 2.0f, 2);
    addBox( 5.5f, 1.1f, -26.0f, 3.0f, 2.2f, 2.0f, 2);
    addBox(0.0f, 1.2f, 0.0f, 4.2f, 2.4f, 4.2f, 2);
    // Raised spawn decks
    addBox(0.0f, 1.2f, -44.0f, 18.0f, 2.4f, 8.0f, 0, true, true);
    addBox(0.0f, 1.2f,  44.0f, 18.0f, 2.4f, 8.0f, 0, true, true);
    addRamp(0.0f, -38.0f, 6.0f, 5.0f, 2.4f, true, 5, 3);
    addRamp(0.0f,  38.0f, 6.0f, 5.0f, 2.4f, true, 5, 3);
    if ((seed & 1) == 1) {
        addBox(-3.0f, 1.0f, -12.0f, 2.6f, 2.0f, 2.0f, 2);
        addBox( 3.0f, 1.0f,  12.0f, 2.6f, 2.0f, 2.0f, 2);
    }
}

static void buildTrainingRange(uint32_t seed) {
    g_map.archetype = "150m Ballistics Range & CQB Killhouse";
    g_map.surface = "gravel";
    float h = 82.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 56.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 8.0f, 1);
    // Firing line shelter & bench
    addBox(0.0f, 0.55f, 50.0f, 36.0f, 1.1f, 1.6f, 4, true, false);
    addBox(-16.0f, 2.4f, 53.0f, 1.2f, 4.8f, 1.2f, 4);
    addBox( 16.0f, 2.4f, 53.0f, 1.2f, 4.8f, 1.2f, 4);
    addBox(0.0f, 4.8f, 53.0f, 34.0f, 0.6f, 6.0f, 6, false, false);
    // Marked distance berms (25m, 50m, 100m, 150m forward from firing line)
    float dists[] = {25.0f, -2.0f, -45.0f, -72.0f};
    for (int i = 0; i < 4; ++i) {
        addBox(-22.0f, 0.6f, dists[i], 6.0f, 1.2f, 1.0f, 7);
        addBox( 22.0f, 0.6f, dists[i], 6.0f, 1.2f, 1.0f, 7);
        addBox(0.0f, 0.08f, dists[i], 40.0f, 0.16f, 0.6f, 7, false, true);
    }
    // Side CQB Killhouse rooms
    addBox(-34.0f, 2.0f, 18.0f, 18.0f, 4.0f, 1.0f, 1);
    addBox(-34.0f, 2.0f,  4.0f, 18.0f, 4.0f, 1.0f, 1);
    addBox(-43.0f, 2.0f, 11.0f, 1.0f, 4.0f, 15.0f, 1);
    addBox(-25.0f, 2.0f, 14.0f, 1.0f, 4.0f, 7.0f, 1);
    addBox(-34.0f, 2.0f, 11.0f, 1.0f, 4.0f, 8.0f, 2);
    // Right side peeking wall course
    addBox(30.0f, 1.4f, 32.0f, 6.0f, 2.8f, 1.4f, 2);
    addBox(34.0f, 1.4f, 20.0f, 6.0f, 2.8f, 1.4f, 2);
    addBox(28.0f, 1.4f,  8.0f, 6.0f, 2.8f, 1.4f, 2);
    if ((seed % 2) == 0) addBox(12.0f, 1.0f, 12.0f, 3.0f, 2.0f, 3.0f, 2);
}

static void buildHarborContainers(uint32_t seed) {
    g_map.archetype = "Harbor Dock Container Maze & Gantry Crane";
    g_map.surface = "concrete";
    float h = 42.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 33.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 8.0f, 4);
    // Stacked colorful shipping containers in maze lanes
    float rowsZ[] = {-20.0f, -6.0f, 8.0f, 22.0f};
    for (int r = 0; r < 4; ++r) {
        float shift = ((r + seed) % 2 == 0) ? -2.0f : 2.0f;
        addBox(-16.0f + shift, 1.6f, rowsZ[r], 11.0f, 3.2f, 3.4f, 2);
        addBox( 16.0f - shift, 1.6f, rowsZ[r], 11.0f, 3.2f, 3.4f, 2);
        if (r == 1 || r == 2) {
            addBox(-16.0f + shift, 4.8f, rowsZ[r], 11.0f, 3.2f, 3.4f, 6);
        }
    }
    // Central gantry crane spanning port lanes
    addBox(-24.0f, 7.5f, 0.0f, 2.0f, 15.0f, 2.0f, 4);
    addBox( 24.0f, 7.5f, 0.0f, 2.0f, 15.0f, 2.0f, 4);
    addBox(0.0f, 15.0f, 0.0f, 52.0f, 2.0f, 2.6f, 7, false, false);
    // Elevated loading dock platform
    addBox(0.0f, 1.2f, -31.0f, 38.0f, 2.4f, 10.0f, 0, true, true);
    addRamp(0.0f, -24.0f, 6.0f, 5.5f, 2.4f, true, 6, 3);
}

static void buildCitadelFortress(uint32_t seed) {
    g_map.archetype = "Obsidian Citadel Bastions & Skybridges";
    g_map.surface = "stone";
    float h = 46.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 36.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 12.0f, 1);
    // Twin towering citadel bastions
    addBox(-24.0f, 4.5f, -14.0f, 14.0f, 9.0f, 14.0f, 6, true, true);
    addBox( 24.0f, 4.5f, -14.0f, 14.0f, 9.0f, 14.0f, 6, true, true);
    // High skybridge connecting twin bastions
    addBox(0.0f, 8.8f, -14.0f, 36.0f, 0.7f, 4.8f, 4, true, true);
    // Mid courtyard obelisk
    addBox(0.0f, 5.0f, 6.0f, 4.4f, 10.0f, 4.4f, 5);
    addBox(0.0f, 10.6f, 6.0f, 2.2f, 2.2f, 2.2f, 7, false, false);
    // Flanking buttresses & staircases
    addBox(-24.0f, 2.4f, 18.0f, 10.0f, 4.8f, 8.0f, 1, true, true);
    addBox( 24.0f, 2.4f, 18.0f, 10.0f, 4.8f, 8.0f, 1, true, true);
    addRamp(-24.0f, 6.0f, 5.0f, 12.0f, 4.8f, true, 8, 3);
    addRamp( 24.0f, 6.0f, 5.0f, 12.0f, 4.8f, true, 8, 3);
    addBox(0.0f, 1.0f, 24.0f, 5.0f, 2.0f, 2.4f, 2);
    if ((seed & 1) == 0) addBox(0.0f, 1.2f, -30.0f, 6.0f, 2.4f, 2.4f, 2);
}

static void buildSymmetricArena(uint32_t seed) {
    g_map.archetype = "Symmetric Competitive Arena";
    g_map.surface = "concrete";
    float h = 34.0f;
    g_map.halfExtent = h;
    g_map.spawnX = 0; g_map.spawnZ = 26.0f; g_map.spawnYaw = 0.0f;
    addPerimeter(h, 7.5f, 1);
    int variant = seed % 4;
    if (variant == 0) {
        addBox(0.0f, 1.8f, 0.0f, 10.0f, 3.6f, 10.0f, 5);
        addBox(-15.0f, 1.3f, -15.0f, 5.0f, 2.6f, 5.0f, 2);
        addBox( 15.0f, 1.3f, -15.0f, 5.0f, 2.6f, 5.0f, 2);
        addBox(-15.0f, 1.3f,  15.0f, 5.0f, 2.6f, 5.0f, 2);
        addBox( 15.0f, 1.3f,  15.0f, 5.0f, 2.6f, 5.0f, 2);
    } else if (variant == 1) {
        addBox(-12.0f, 2.0f, 0.0f, 2.2f, 4.0f, 24.0f, 1);
        addBox( 12.0f, 2.0f, 0.0f, 2.2f, 4.0f, 24.0f, 1);
        addBox(0.0f, 1.2f, -12.0f, 12.0f, 2.4f, 2.4f, 2);
        addBox(0.0f, 1.2f,  12.0f, 12.0f, 2.4f, 2.4f, 2);
    } else if (variant == 2) {
        for (int i = -1; i <= 1; ++i) {
            for (int j = -1; j <= 1; ++j) {
                if (i == 0 && j == 0) {
                    addBox(0.0f, 1.1f, 0.0f, 8.0f, 2.2f, 8.0f, 0, true, true);
                } else {
                    addBox(i * 14.0f, 2.8f, j * 14.0f, 3.2f, 5.6f, 3.2f, 5);
                }
            }
        }
    } else {
        addArch(0.0f, -10.0f, 14.0f, 6.0f, 1.6f, true, 5);
        addArch(0.0f,  10.0f, 14.0f, 6.0f, 1.6f, true, 5);
        addBox(-18.0f, 1.5f, 0.0f, 6.0f, 3.0f, 12.0f, 2);
        addBox( 18.0f, 1.5f, 0.0f, 6.0f, 3.0f, 12.0f, 2);
    }
    // Raised corner balconies
    addBox(-24.0f, 1.5f, -24.0f, 10.0f, 3.0f, 10.0f, 0, true, true);
    addBox( 24.0f, 1.5f,  24.0f, 10.0f, 3.0f, 10.0f, 0, true, true);
    addRamp(-16.0f, -24.0f, 4.0f, 6.0f, 3.0f, false, 6, 3);
    addRamp( 16.0f,  24.0f, 4.0f, 6.0f, 3.0f, false, 6, 3);
}

void loadMapNative(const std::string& mapId) {
    g_map.id = mapId;
    g_map.boxes.clear();
    uint32_t seed = fnvHash(mapId);

    if (mapId == "sandstone" || mapId == "dune_gate" || mapId == "dune" || mapId == "breeze" ||
        mapId == "solar_yard" || mapId == "mirage_outpost" || mapId == "canyon_outpost") {
        buildSandstoneClassic(seed);
    } else if (mapId == "province" || mapId == "old_quarter" || mapId == "market_bazaar" ||
               mapId == "red_monastery" || mapId == "stone_alley" || mapId == "courtyard") {
        buildProvinceVillage(seed);
    } else if (mapId == "rust" || mapId == "foundry_7" || mapId == "iron_bastion" ||
               mapId == "titan_hangar" || mapId == "cedar_mill" || mapId == "ashen_depot") {
        buildFoundryIndustrial(seed);
    } else if (mapId == "frost_station" || mapId == "glacier_dam" || mapId == "ridge_sniper" ||
               mapId == "eagle_peak") {
        buildFrostDepotDam(seed);
    } else if (mapId == "sakura" || mapId == "hanami") {
        buildSakuraPagoda(seed);
    } else if (mapId == "reactor_core" || mapId == "eclipse_sector" || mapId == "zone9" ||
               mapId == "vault_2v2" || mapId == "metro_hub" || mapId == "neon_overpass") {
        buildReactorCore(seed);
    } else if (mapId == "bridge" || mapId == "long_bridge" || mapId == "crimson_bridge" ||
               mapId == "canal_line" || mapId == "twin_towers") {
        buildDuelBridge(seed);
    } else if (mapId == "training_outside" || mapId == "killhouse_alpha" || mapId == "ballistics_range") {
        buildTrainingRange(seed);
    } else if (mapId == "harbor_dock" || mapId == "cargo_pit" || mapId == "container_row") {
        buildHarborContainers(seed);
    } else if (mapId == "obsidian_citadel" || mapId == "glass_atrium" || mapId == "roofline") {
        buildCitadelFortress(seed);
    } else {
        buildSymmetricArena(seed);
    }
}

const LoadedMap& getCurrentMap() { return g_map; }

// Returns [newX, newY, newZ] with AABB wall sliding + ramp step-up
void resolveMoveNative(float oldX, float oldY, float oldZ, float reqX, float reqZ, float radius,
                       float& outX, float& outY, float& outZ) {
    float maxB = g_map.halfExtent - radius - 1.0f;
    float nx = std::max(-maxB, std::min(maxB, reqX));
    float nz = std::max(-maxB, std::min(maxB, reqZ));
    float maxStep = 0.72f;
    float baseSupport = 0.0f;

    auto blockedAt = [&](float px, float pz, float& supportOut) -> bool {
        float sup = 0.0f;
        for (const auto& b : g_map.boxes) {
            if (!b.solid) continue;
            float minX = b.cx - b.sx * 0.5f - radius;
            float maxX = b.cx + b.sx * 0.5f + radius;
            float minZ = b.cz - b.sz * 0.5f - radius;
            float maxZ = b.cz + b.sz * 0.5f + radius;
            if (px > minX && px < maxX && pz > minZ && pz < maxZ) {
                float topY = b.cy + b.sy * 0.5f;
                float botY = b.cy - b.sy * 0.5f;
                if (botY >= oldY + 2.0f) continue; // overhead bridge / lintel
                if (topY <= oldY + maxStep && b.walkableTop) {
                    if (topY > sup) sup = topY;
                    continue;
                }
                if (topY > oldY + maxStep && botY < oldY + 1.65f) {
                    return true;
                }
            }
        }
        supportOut = sup;
        return false;
    };

    float sFull = 0.0f;
    if (!blockedAt(nx, nz, sFull)) {
        outX = nx; outZ = nz; baseSupport = sFull;
    } else {
        float sx = 0.0f, sz = 0.0f;
        if (!blockedAt(nx, oldZ, sx)) {
            outX = nx; outZ = oldZ; baseSupport = sx;
        } else if (!blockedAt(oldX, nz, sz)) {
            outX = oldX; outZ = nz; baseSupport = sz;
        } else {
            outX = oldX; outZ = oldZ;
            blockedAt(oldX, oldZ, baseSupport);
        }
    }
    outY = baseSupport;
}

// Ray-segment AABB intersection for shooting through walls check
bool isLineBlockedNative(float x0, float y0, float z0, float x1, float y1, float z1) {
    float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
    for (const auto& b : g_map.boxes) {
        if (!b.solid || b.tag == 0) continue;
        float tmin = 0.0f, tmax = 1.0f;
        float mn[3] = {b.cx - b.sx * 0.5f, b.cy - b.sy * 0.5f, b.cz - b.sz * 0.5f};
        float mx[3] = {b.cx + b.sx * 0.5f, b.cy + b.sy * 0.5f, b.cz + b.sz * 0.5f};
        float p0[3] = {x0, y0, z0};
        float d[3]  = {dx, dy, dz};
        bool hit = true;
        for (int i = 0; i < 3; ++i) {
            if (std::abs(d[i]) < 1e-6f) {
                if (p0[i] < mn[i] || p0[i] > mx[i]) { hit = false; break; }
            } else {
                float inv = 1.0f / d[i];
                float t1 = (mn[i] - p0[i]) * inv;
                float t2 = (mx[i] - p0[i]) * inv;
                if (t1 > t2) std::swap(t1, t2);
                tmin = std::max(tmin, t1);
                tmax = std::min(tmax, t2);
                if (tmin > tmax) { hit = false; break; }
            }
        }
        if (hit && tmin > 0.02f && tmin < 0.98f) return true;
    }
    return false;
}

} // namespace draven
