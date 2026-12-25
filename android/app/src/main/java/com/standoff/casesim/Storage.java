package com.standoff.casesim;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * DRAVEN v3.0.0 persistent storage.
 * - Zero fake friends (starts empty; added via real Firestore REST lookup by ID).
 * - Hard Standoff-like economy (starts at 0 G / 250 Silver; gold earned via matches, levels, medals, ranks).
 * - Full Standoff 2 profile stats: Level, XP, MMR, Rank, Medals, Kills, Deaths, Headshots, Matches, Wins.
 * - Phone touch HUD layout customization (scale, opacity, button positions).
 */
public final class Storage {
    private static final String PREF = "draven_v3_prefs";
    private final SharedPreferences sp;

    public static final String[] RANKS = {
        "Bronze I", "Bronze II", "Bronze III", "Bronze IV",
        "Silver I", "Silver II", "Silver III", "Silver IV",
        "Gold I", "Gold II", "Gold III", "Gold IV",
        "Phoenix", "Ranger", "Champion", "Master", "Elite", "The Legend"
    };

    public static final int[] RANK_COLORS = {
        0xFFA16207, 0xFFB45309, 0xFFC2410C, 0xFFD97706,
        0xFF94A3B8, 0xFFCBD5E1, 0xFFE2E8F0, 0xFFF1F5F9,
        0xFFEAB308, 0xFFFACC15, 0xFFF59E0B, 0xFFFBBF24,
        0xFFF97316, 0xFF10B981, 0xFF06B6D4, 0xFF3B82F6,
        0xFFA855F7, 0xFFEF4444
    };

    public static final class MedalDef {
        public final String id, title, desc;
        public final int color;
        MedalDef(String id, String title, String desc, int color) {
            this.id = id; this.title = title; this.desc = desc; this.color = color;
        }
    }

    public static final MedalDef[] MEDALS = {
        new MedalDef("first_blood", "Первая кровь", "Соверши первое попадание в полигоне или матче", 0xFFEF4444),
        new MedalDef("veteran_5", "Ветеран I", "Уровень 5 профиля DRAVEN", 0xFF10B981),
        new MedalDef("veteran_15", "Ветеран II", "Уровень 15 профиля DRAVEN", 0xFF3B82F6),
        new MedalDef("headhunter", "Снайпер", "10 попаданий в голову", 0xFFF5A623),
        new MedalDef("gold_rank", "Золотой ранг", "Достигни ранга Gold I (900 MMR)", 0xFFFBBF24),
        new MedalDef("legend_rank", "Легенда", "Достигни ранга The Legend (1800 MMR)", 0xFFDC2626),
        new MedalDef("collector", "Коллекционер", "Собери 5 скинов в инвентаре", 0xFFA855F7),
        new MedalDef("match_10", "Боец", "Заверши 10 матчей", 0xFF06B6D4)
    };

    public boolean signedIn;
    public String authProvider; // "firebase"
    public String authUid;
    public String authIdToken;
    public String playerId;
    public String nickname;
    public String email;

    // Hard Standoff-like economy
    public double balance;
    public int silver;
    public int openedCases;
    public int arcaneDrops;
    public double bestDropValue;
    public String bestDropName;

    // Profile progression
    public int level;
    public int xp;
    public int mmr;
    public int matchesPlayed;
    public int matchesWon;
    public int kills;
    public int deaths;
    public int headshots;
    public String equippedSkinId;
    public final Set<String> medals = new HashSet<>();

    // Settings
    public float sensitivity;
    public float scopeSensitivity;
    public int fov;
    public int crosshairColor;
    public int crosshairSize;
    public int crosshairGap;
    public int crosshairThickness;
    public boolean muted;

    // Phone touch HUD customization (0..1 normalized center ratios)
    public float hudScale;
    public float hudAlpha;
    public float fireX, fireY;
    public float jumpX, jumpY;
    public float crouchX, crouchY;
    public float reloadX, reloadY;
    public float scopeX, scopeY;
    public float joyX, joyY;
    public float walkX, walkY;
    public float inspectX, inspectY;
    public float nadeX, nadeY;

    // Selection & cache
    public String selectedMapId;
    public String selectedModeId;
    public String cacheUrl;

    public final List<Models.InvItem> inventory = new ArrayList<>();
    public final List<String> friends = new ArrayList<>();

    public Storage(Context ctx) {
        sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        load();
    }

    public void load() {
        signedIn = sp.getBoolean("signedIn", false);
        authProvider = sp.getString("authProvider", "firebase");
        authUid = sp.getString("authUid", "");
        authIdToken = sp.getString("authIdToken", "");
        playerId = sp.getString("playerId", String.valueOf(10000000 + new Random().nextInt(89999999)));
        nickname = sp.getString("nickname", "Player_" + playerId.substring(Math.max(0, playerId.length() - 4)));
        email = sp.getString("email", "");

        // Hard economy: start at 0 G and 250 silver!
        balance = Double.longBitsToDouble(sp.getLong("balance", Double.doubleToRawLongBits(0.0)));
        silver = sp.getInt("silver", 250);
        openedCases = sp.getInt("opened", 0);
        arcaneDrops = sp.getInt("arcane", 0);
        bestDropValue = Double.longBitsToDouble(sp.getLong("bestVal", Double.doubleToRawLongBits(0.0)));
        bestDropName = sp.getString("bestName", "—");

        level = sp.getInt("level", 1);
        xp = sp.getInt("xp", 0);
        mmr = sp.getInt("mmr", 150);
        matchesPlayed = sp.getInt("matchesPlayed", 0);
        matchesWon = sp.getInt("matchesWon", 0);
        kills = sp.getInt("kills", 0);
        deaths = sp.getInt("deaths", 0);
        headshots = sp.getInt("headshots", 0);
        equippedSkinId = sp.getString("equippedSkinId", "orig_5"); // AKR Carbon default

        medals.clear();
        try {
            JSONArray ma = new JSONArray(sp.getString("medals", "[]"));
            for (int i = 0; i < ma.length(); i++) medals.add(ma.getString(i));
        } catch (Exception ignored) {}

        sensitivity = sp.getFloat("sens", 1.0f);
        scopeSensitivity = sp.getFloat("scopeSens", 0.55f);
        fov = sp.getInt("fov", 74);
        crosshairColor = sp.getInt("chColor", 0xFF4ADE80);
        crosshairSize = sp.getInt("chSize", 10);
        crosshairGap = sp.getInt("chGap", 4);
        crosshairThickness = sp.getInt("chThick", 2);
        muted = sp.getBoolean("muted", false);

        hudScale = sp.getFloat("hudScale", 1.0f);
        hudAlpha = sp.getFloat("hudAlpha", 0.85f);
        joyX = sp.getFloat("joyX", 0.14f);
        joyY = sp.getFloat("joyY", 0.72f);
        walkX = sp.getFloat("walkX", 0.14f);
        walkY = sp.getFloat("walkY", 0.44f);
        fireX = sp.getFloat("fireX", 0.86f);
        fireY = sp.getFloat("fireY", 0.68f);
        jumpX = sp.getFloat("jumpX", 0.92f);
        jumpY = sp.getFloat("jumpY", 0.47f);
        crouchX = sp.getFloat("crouchX", 0.76f);
        crouchY = sp.getFloat("crouchY", 0.83f);
        reloadX = sp.getFloat("reloadX", 0.76f);
        reloadY = sp.getFloat("reloadY", 0.52f);
        scopeX = sp.getFloat("scopeX", 0.90f);
        scopeY = sp.getFloat("scopeY", 0.28f);
        inspectX = sp.getFloat("inspectX", 0.66f);
        inspectY = sp.getFloat("inspectY", 0.83f);
        nadeX = sp.getFloat("nadeX", 0.25f);
        nadeY = sp.getFloat("nadeY", 0.84f);

        selectedMapId = sp.getString("mapId", "sandstone");
        selectedModeId = sp.getString("modeId", "defuse");
        cacheUrl = sp.getString("cacheUrl", CacheManager.DEFAULT_CACHE_URL);

        inventory.clear();
        try {
            JSONArray arr = new JSONArray(sp.getString("inventory", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                inventory.add(new Models.InvItem(
                    o.getLong("uid"),
                    o.getString("skinId"),
                    o.optBoolean("st", false),
                    o.optDouble("wear", 0.12),
                    o.optLong("ts", System.currentTimeMillis())
                ));
            }
        } catch (Exception ignored) {}

        // ZERO fake friends! Starts empty until added via real Firestore lookup.
        friends.clear();
        try {
            JSONArray farr = new JSONArray(sp.getString("friends", "[]"));
            for (int i = 0; i < farr.length(); i++) {
                String f = farr.getString(i).trim();
                if (!f.isEmpty()) friends.add(f);
            }
        } catch (Exception ignored) {}
    }

    public void save() {
        JSONArray arr = new JSONArray();
        try {
            for (Models.InvItem item : inventory) {
                JSONObject o = new JSONObject();
                o.put("uid", item.uid);
                o.put("skinId", item.skinId);
                o.put("st", item.statTrack);
                o.put("wear", item.wear);
                o.put("ts", item.obtainedAt);
                arr.put(o);
            }
        } catch (Exception ignored) {}

        JSONArray farr = new JSONArray();
        for (String f : friends) farr.put(f);

        JSONArray ma = new JSONArray();
        for (String m : medals) ma.put(m);

        sp.edit()
            .putBoolean("signedIn", signedIn)
            .putString("authProvider", authProvider)
            .putString("authUid", authUid)
            .putString("authIdToken", authIdToken)
            .putString("playerId", playerId)
            .putString("nickname", nickname)
            .putString("email", email)
            .putLong("balance", Double.doubleToRawLongBits(balance))
            .putInt("silver", silver)
            .putInt("opened", openedCases)
            .putInt("arcane", arcaneDrops)
            .putLong("bestVal", Double.doubleToRawLongBits(bestDropValue))
            .putString("bestName", bestDropName)
            .putInt("level", level)
            .putInt("xp", xp)
            .putInt("mmr", mmr)
            .putInt("matchesPlayed", matchesPlayed)
            .putInt("matchesWon", matchesWon)
            .putInt("kills", kills)
            .putInt("deaths", deaths)
            .putInt("headshots", headshots)
            .putString("equippedSkinId", equippedSkinId)
            .putString("medals", ma.toString())
            .putFloat("sens", sensitivity)
            .putFloat("scopeSens", scopeSensitivity)
            .putInt("fov", fov)
            .putInt("chColor", crosshairColor)
            .putInt("chSize", crosshairSize)
            .putInt("chGap", crosshairGap)
            .putInt("chThick", crosshairThickness)
            .putBoolean("muted", muted)
            .putFloat("hudScale", hudScale)
            .putFloat("hudAlpha", hudAlpha)
            .putFloat("joyX", joyX).putFloat("joyY", joyY)
            .putFloat("walkX", walkX).putFloat("walkY", walkY)
            .putFloat("fireX", fireX).putFloat("fireY", fireY)
            .putFloat("jumpX", jumpX).putFloat("jumpY", jumpY)
            .putFloat("crouchX", crouchX).putFloat("crouchY", crouchY)
            .putFloat("reloadX", reloadX).putFloat("reloadY", reloadY)
            .putFloat("scopeX", scopeX).putFloat("scopeY", scopeY)
            .putFloat("inspectX", inspectX).putFloat("inspectY", inspectY)
            .putFloat("nadeX", nadeX).putFloat("nadeY", nadeY)
            .putString("mapId", selectedMapId)
            .putString("modeId", selectedModeId)
            .putString("cacheUrl", cacheUrl)
            .putString("inventory", arr.toString())
            .putString("friends", farr.toString())
            .apply();
    }

    public int rankIndex() {
        return Math.max(0, Math.min(RANKS.length - 1, mmr / 105));
    }

    public String rankName() {
        return RANKS[rankIndex()];
    }

    public int rankColor() {
        return RANK_COLORS[rankIndex()];
    }

    public int xpToNextLevel() {
        return 400 + level * 150;
    }

    /** Hard Standoff-like match reward progression. Returns summary message of earned rewards. */
    public String grantMatchReward(boolean isTraining, int matchKills, int matchHs, boolean won, int secondsPlayed) {
        int prevRank = rankIndex();
        double goldGain;
        int silverGain;
        int xpGain;
        int mmrDelta = 0;

        if (isTraining) {
            goldGain = 0.0; // No free gold farming on training bots!
            silverGain = Math.min(20, matchKills * 2);
            xpGain = Math.min(60, secondsPlayed / 2 + matchKills * 3);
        } else {
            goldGain = won ? 1.8 : 0.6;
            silverGain = (won ? 45 : 20) + Math.min(25, secondsPlayed / 8);
            xpGain = (won ? 180 : 90) + Math.min(140, secondsPlayed);
            mmrDelta = won ? 28 : -14;
            matchesPlayed++;
            if (won) matchesWon++;
        }

        kills += matchKills;
        headshots += matchHs;
        silver += silverGain;
        balance = Math.round((balance + goldGain) * 100.0) / 100.0;
        mmr = Math.max(0, mmr + mmrDelta);

        int leveledUp = 0;
        xp += xpGain;
        while (xp >= xpToNextLevel()) {
            xp -= xpToNextLevel();
            level++;
            leveledUp++;
            balance = Math.round((balance + 15.0) * 100.0) / 100.0;
            silver += 150;
        }

        int newRank = rankIndex();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(java.util.Locale.US, "+%.2f G · +%d S · +%d XP", goldGain, silverGain, xpGain));
        if (mmrDelta != 0) sb.append(mmrDelta > 0 ? " · +" + mmrDelta + " MMR" : " · " + mmrDelta + " MMR");
        if (leveledUp > 0) sb.append("\nНовый уровень ").append(level).append("! (+").append(leveledUp * 15).append(" G)");
        if (newRank > prevRank) {
            balance = Math.round((balance + 25.0) * 100.0) / 100.0;
            sb.append("\nПовышение ранга: ").append(rankName()).append("! (+25 G)");
        }

        List<String> newMedals = checkMedals();
        if (!newMedals.isEmpty()) {
            sb.append("\nМедаль: ").append(newMedals.get(0)).append(" (+20 G)");
        }
        save();
        return sb.toString();
    }

    public List<String> checkMedals() {
        List<String> unlocked = new ArrayList<>();
        if (kills >= 1) unlock("first_blood", "Первая кровь", unlocked);
        if (level >= 5) unlock("veteran_5", "Ветеран I", unlocked);
        if (level >= 15) unlock("veteran_15", "Ветеран II", unlocked);
        if (headshots >= 10) unlock("headhunter", "Снайпер", unlocked);
        if (mmr >= 900) unlock("gold_rank", "Золотой ранг", unlocked);
        if (mmr >= 1800) unlock("legend_rank", "Легенда", unlocked);
        if (inventory.size() >= 5) unlock("collector", "Коллекционер", unlocked);
        if (matchesPlayed >= 10) unlock("match_10", "Боец", unlocked);
        return unlocked;
    }

    private void unlock(String id, String title, List<String> out) {
        if (!medals.contains(id)) {
            medals.add(id);
            balance = Math.round((balance + 20.0) * 100.0) / 100.0;
            out.add(title);
        }
    }

    public void resetHudLayout() {
        hudScale = 1.0f;
        hudAlpha = 0.85f;
        joyX = 0.14f; joyY = 0.72f;
        walkX = 0.14f; walkY = 0.44f;
        fireX = 0.86f; fireY = 0.68f;
        jumpX = 0.92f; jumpY = 0.47f;
        crouchX = 0.76f; crouchY = 0.83f;
        reloadX = 0.76f; reloadY = 0.52f;
        scopeX = 0.90f; scopeY = 0.28f;
        inspectX = 0.66f; inspectY = 0.83f;
        nadeX = 0.25f; nadeY = 0.84f;
        save();
    }

    public String kdString() {
        if (deaths <= 0) return String.format(java.util.Locale.US, "%.2f", (double) kills);
        return String.format(java.util.Locale.US, "%.2f", (double) kills / deaths);
    }

    public String hsPercent() {
        if (kills <= 0) return "0%";
        return Math.min(100, Math.round(headshots * 100f / kills)) + "%";
    }

    public String winRatePercent() {
        if (matchesPlayed <= 0) return "0%";
        return Math.min(100, Math.round(matchesWon * 100f / matchesPlayed)) + "%";
    }

    public double inventoryTotalValue() {
        double sum = 0;
        for (Models.InvItem it : inventory) sum += it.price();
        return Math.round(sum * 100.0) / 100.0;
    }
}
