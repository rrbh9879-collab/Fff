package com.standoff.casesim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class Models {

    public enum Rarity {
        COMMON("Common", "Обычный", 0xFF94A3B8, 0xFF334155, 0),
        UNCOMMON("Uncommon", "Необычный", 0xFF60A5FA, 0xFF1E3A5F, 1),
        RARE("Rare", "Редкий", 0xFF3B82F6, 0xFF1D4ED8, 2),
        EPIC("Epic", "Эпический", 0xFFA855F7, 0xFF581C87, 3),
        LEGENDARY("Legendary", "Легендарный", 0xFFEC4899, 0xFF831843, 4),
        ARCANE("Arcane", "Аркана", 0xFFEF4444, 0xFF7F1D1D, 5),
        KNIFE("Nameless", "Нож / Перчатки", 0xFFF5A623, 0xFF78350F, 6);

        public final String enName;
        public final String ruName;
        public final int color;
        public final int bgTint;
        public final int tier;

        Rarity(String enName, String ruName, int color, int bgTint, int tier) {
            this.enName = enName;
            this.ruName = ruName;
            this.color = color;
            this.bgTint = bgTint;
            this.tier = tier;
        }

        public static Rarity byTier(int t) {
            for (Rarity r : values()) {
                if (r.tier == t) return r;
            }
            return COMMON;
        }
    }

    public enum WeaponType {
        RIFLE, SNIPER, PISTOL, SMG, SHOTGUN, KNIFE_KARAMBIT, KNIFE_M9, KNIFE_BUTTERFLY, KNIFE_FLIP
    }

    public static final class SkinDef {
        public final String id;
        public final String collection;
        public final String weapon;
        public final String name;
        public final Rarity rarity;
        public final WeaponType type;
        public final double price;
        public final int accentA;
        public final int accentB;

        public SkinDef(String id, String collection, String weapon, String name,
                       Rarity rarity, WeaponType type, double price, int accentA, int accentB) {
            this.id = id;
            this.collection = collection;
            this.weapon = weapon;
            this.name = name;
            this.rarity = rarity;
            this.type = type;
            this.price = price;
            this.accentA = accentA;
            this.accentB = accentB;
        }

        public String fullName() {
            return weapon + " | " + name;
        }
    }

    public static final class InvItem {
        public final long uid;
        public final String skinId;
        public final boolean statTrack;
        public final double wear;
        public final long obtainedAt;

        public InvItem(long uid, String skinId, boolean statTrack, double wear, long obtainedAt) {
            this.uid = uid;
            this.skinId = skinId;
            this.statTrack = statTrack;
            this.wear = wear;
            this.obtainedAt = obtainedAt;
        }

        public SkinDef def() {
            return findSkin(skinId);
        }

        public double price() {
            SkinDef s = def();
            if (s == null) return 0;
            double mult = statTrack ? 1.85 : 1.0;
            double wearBonus = wear < 0.07 ? 1.18 : (wear < 0.15 ? 1.06 : 1.0);
            return Math.round(s.price * mult * wearBonus * 100.0) / 100.0;
        }
    }

    public static final class CaseDef {
        public final String id;
        public final String title;
        public final String subtitle;
        public final String collection;
        public final double price;
        public final boolean isBox;
        public final int drawableRes;
        public final int accent;

        public CaseDef(String id, String title, String subtitle, String collection,
                       double price, boolean isBox, int drawableRes, int accent) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.collection = collection;
            this.price = price;
            this.isBox = isBox;
            this.drawableRes = drawableRes;
            this.accent = accent;
        }
    }

    public static final List<SkinDef> SKINS = Arrays.asList(
        // ORIGIN COLLECTION
        new SkinDef("orig_1", "Origin", "P350", "Savannah", Rarity.COMMON, WeaponType.PISTOL, 0.25, 0xFFD9B382, 0xFF6B5335),
        new SkinDef("orig_2", "Origin", "SM1014", "Pathfinder", Rarity.COMMON, WeaponType.SHOTGUN, 0.30, 0xFF8D99AE, 0xFF4A5759),
        new SkinDef("orig_3", "Origin", "UMP45", "Iron", Rarity.UNCOMMON, WeaponType.SMG, 0.85, 0xFFCBD5E1, 0xFF334155),
        new SkinDef("orig_4", "Origin", "M4", "Grand Prix", Rarity.RARE, WeaponType.RIFLE, 6.50, 0xFFF59E0B, 0xFF1F2937),
        new SkinDef("orig_5", "Origin", "AKR", "Carbon", Rarity.EPIC, WeaponType.RIFLE, 24.00, 0xFF475569, 0xFF0F172A),
        new SkinDef("orig_6", "Origin", "Desert Eagle", "Red Dragon", Rarity.LEGENDARY, WeaponType.PISTOL, 92.00, 0xFFEF4444, 0xFFF59E0B),
        new SkinDef("orig_7", "Origin", "AWM", "Sport", Rarity.ARCANE, WeaponType.SNIPER, 420.00, 0xFFEF4444, 0xFFF8FAFC),
        new SkinDef("orig_8", "Origin", "Karambit", "Gold", Rarity.KNIFE, WeaponType.KNIFE_KARAMBIT, 2850.00, 0xFFFBBF24, 0xFF92400E),

        // FURIOUS COLLECTION
        new SkinDef("fur_1", "Furious", "G22", "Frost Wyrm", Rarity.COMMON, WeaponType.PISTOL, 0.22, 0xFF93C5FD, 0xFF1E293B),
        new SkinDef("fur_2", "Furious", "MP7", "Offroad", Rarity.COMMON, WeaponType.SMG, 0.35, 0xFFF97316, 0xFF27272A),
        new SkinDef("fur_3", "Furious", "P90", "Radiation", Rarity.UNCOMMON, WeaponType.SMG, 1.10, 0xFF84CC16, 0xFF1A2E05),
        new SkinDef("fur_4", "Furious", "FAMAS", "Beagle", Rarity.RARE, WeaponType.RIFLE, 5.80, 0xFFFB7185, 0xFF3F3F46),
        new SkinDef("fur_5", "Furious", "M4", "Night Wolf", Rarity.EPIC, WeaponType.RIFLE, 32.00, 0xFFA855F7, 0xFF09090B),
        new SkinDef("fur_6", "Furious", "AKR", "Necromancer", Rarity.LEGENDARY, WeaponType.RIFLE, 118.00, 0xFFDC2626, 0xFF18181B),
        new SkinDef("fur_7", "Furious", "AWM", "Genesis", Rarity.ARCANE, WeaponType.SNIPER, 495.00, 0xFFEC4899, 0xFF1E1B4B),
        new SkinDef("fur_8", "Furious", "M9 Bayonet", "Scratch", Rarity.KNIFE, WeaponType.KNIFE_M9, 2350.00, 0xFFE11D48, 0xFF1F2937),

        // RIVAL COLLECTION
        new SkinDef("riv_1", "Rival", "USP", "Geometric", Rarity.COMMON, WeaponType.PISTOL, 0.28, 0xFF38BDF8, 0xFF1E293B),
        new SkinDef("riv_2", "Rival", "MP5", "Zone", Rarity.COMMON, WeaponType.SMG, 0.32, 0xFF64748B, 0xFF0F172A),
        new SkinDef("riv_3", "Rival", "P350", "Forest Spirit", Rarity.UNCOMMON, WeaponType.PISTOL, 1.25, 0xFF10B981, 0xFF064E3B),
        new SkinDef("riv_4", "Rival", "M16", "Winged", Rarity.RARE, WeaponType.RIFLE, 8.90, 0xFF60A5FA, 0xFF172554),
        new SkinDef("riv_5", "Rival", "AWM", "Scratch", Rarity.EPIC, WeaponType.SNIPER, 39.50, 0xFF2563EB, 0xFFE2E8F0),
        new SkinDef("riv_6", "Rival", "M4", "Samurai", Rarity.LEGENDARY, WeaponType.RIFLE, 145.00, 0xFFF43F5E, 0xFF0F172A),
        new SkinDef("riv_7", "Rival", "AKR", "Treasure Hunter", Rarity.ARCANE, WeaponType.RIFLE, 620.00, 0xFFF59E0B, 0xFF1E3A8A),
        new SkinDef("riv_8", "Rival", "Karambit", "Claw", Rarity.KNIFE, WeaponType.KNIFE_KARAMBIT, 2600.00, 0xFF3B82F6, 0xFF111827),

        // FABLE COLLECTION
        new SkinDef("fab_1", "Fable", "Tec-9", "Fable", Rarity.COMMON, WeaponType.PISTOL, 0.30, 0xFFD97706, 0xFF292524),
        new SkinDef("fab_2", "Fable", "SM1014", "Blaster", Rarity.COMMON, WeaponType.SHOTGUN, 0.40, 0xFFF59E0B, 0xFF1C1917),
        new SkinDef("fab_3", "Fable", "UMP45", "Cerberus", Rarity.UNCOMMON, WeaponType.SMG, 1.45, 0xFF10B981, 0xFF1F2937),
        new SkinDef("fab_4", "Fable", "P90", "Samurai", Rarity.RARE, WeaponType.SMG, 9.80, 0xFFD946EF, 0xFF1E1B4B),
        new SkinDef("fab_5", "Fable", "Desert Eagle", "Morgan", Rarity.EPIC, WeaponType.PISTOL, 44.00, 0xFF22C55E, 0xFF78350F),
        new SkinDef("fab_6", "Fable", "M4", "Lizard", Rarity.LEGENDARY, WeaponType.RIFLE, 165.00, 0xFF14B8A6, 0xFF134E4A),
        new SkinDef("fab_7", "Fable", "M16", "Triumphant", Rarity.ARCANE, WeaponType.RIFLE, 580.00, 0xFFFBBF24, 0xFF065F46),
        new SkinDef("fab_8", "Fable", "Butterfly", "Legacy", Rarity.KNIFE, WeaponType.KNIFE_BUTTERFLY, 3150.00, 0xFFF5A623, 0xFF14532D),
        new SkinDef("fab_9", "Fable", "Flip Knife", "Dragon Glass", Rarity.KNIFE, WeaponType.KNIFE_FLIP, 1950.00, 0xFF10B981, 0xFF0F172A),

        // SCORPION COLLECTION
        new SkinDef("sco_1", "Scorpion", "G22", "Desert Sand", Rarity.COMMON, WeaponType.PISTOL, 0.24, 0xFFD4A373, 0xFF4A3728),
        new SkinDef("sco_2", "Scorpion", "SM1014", "Tropic", Rarity.COMMON, WeaponType.SHOTGUN, 0.34, 0xFF6B705C, 0xFF283618),
        new SkinDef("sco_3", "Scorpion", "MP7", "Arcade", Rarity.UNCOMMON, WeaponType.SMG, 1.05, 0xFFF4A261, 0xFF264653),
        new SkinDef("sco_4", "Scorpion", "FN FAL", "Tactical", Rarity.RARE, WeaponType.RIFLE, 7.60, 0xFF64748B, 0xFF1E293B),
        new SkinDef("sco_5", "Scorpion", "AKR-12", "Armored", Rarity.EPIC, WeaponType.RIFLE, 34.00, 0xFFF59E0B, 0xFF1F2937),
        new SkinDef("sco_6", "Scorpion", "M4A1", "Sour", Rarity.LEGENDARY, WeaponType.RIFLE, 138.00, 0xFF84CC16, 0xFF14532D),
        new SkinDef("sco_7", "Scorpion", "AKR-12", "Railgun", Rarity.ARCANE, WeaponType.RIFLE, 510.00, 0xFF38BDF8, 0xFF0F172A),
        new SkinDef("sco_8", "Scorpion", "Kunai", "Bone", Rarity.KNIFE, WeaponType.KNIFE_FLIP, 1890.00, 0xFFE2E8F0, 0xFF334155),

        // EMPIRE COLLECTION
        new SkinDef("emp_1", "Empire", "USP", "Stone Cold", Rarity.COMMON, WeaponType.PISTOL, 0.26, 0xFF94A3B8, 0xFF1E293B),
        new SkinDef("emp_2", "Empire", "P90", "Ironwork", Rarity.COMMON, WeaponType.SMG, 0.36, 0xFF64748B, 0xFF0F172A),
        new SkinDef("emp_3", "Empire", "FAMAS", "Fury", Rarity.UNCOMMON, WeaponType.RIFLE, 1.35, 0xFFDC2626, 0xFF27272A),
        new SkinDef("emp_4", "Empire", "M4A1", "King v703", Rarity.RARE, WeaponType.RIFLE, 8.20, 0xFFFBBF24, 0xFF1C1917),
        new SkinDef("emp_5", "Empire", "Desert Eagle", "Orochi", Rarity.EPIC, WeaponType.PISTOL, 41.00, 0xFFEF4444, 0xFF09090B),
        new SkinDef("emp_6", "Empire", "FN FAL", "Leather", Rarity.LEGENDARY, WeaponType.RIFLE, 152.00, 0xFFB45309, 0xFF1C1917),
        new SkinDef("emp_7", "Empire", "AWM", "Winter Sport", Rarity.ARCANE, WeaponType.SNIPER, 640.00, 0xFF38BDF8, 0xFFF8FAFC),
        new SkinDef("emp_8", "Empire", "Karambit", "Universe", Rarity.KNIFE, WeaponType.KNIFE_KARAMBIT, 2950.00, 0xFFA855F7, 0xFF0F172A),

        // REVENGE COLLECTION
        new SkinDef("rev_1", "Revenge", "G22", "Casual", Rarity.COMMON, WeaponType.PISTOL, 0.22, 0xFF475569, 0xFF0F172A),
        new SkinDef("rev_2", "Revenge", "UMP45", "Gas", Rarity.COMMON, WeaponType.SMG, 0.35, 0xFFF97316, 0xFF1F2937),
        new SkinDef("rev_3", "Revenge", "M16", "Iron Will", Rarity.UNCOMMON, WeaponType.RIFLE, 1.40, 0xFFCBD5E1, 0xFF334155),
        new SkinDef("rev_4", "Revenge", "AKR", "Scale", Rarity.RARE, WeaponType.RIFLE, 7.90, 0xFF14B8A6, 0xFF0F172A),
        new SkinDef("rev_5", "Revenge", "M4", "Revival", Rarity.EPIC, WeaponType.RIFLE, 38.00, 0xFFF43F5E, 0xFF111827),
        new SkinDef("rev_6", "Revenge", "AKR-12", "Riot", Rarity.LEGENDARY, WeaponType.RIFLE, 148.00, 0xFFEF4444, 0xFF18181B),
        new SkinDef("rev_7", "Revenge", "M4A1", "Bubblegum", Rarity.ARCANE, WeaponType.RIFLE, 560.00, 0xFFEC4899, 0xFF312E81),
        new SkinDef("rev_8", "Revenge", "M9 Bayonet", "Blue Blood", Rarity.KNIFE, WeaponType.KNIFE_M9, 2720.00, 0xFF3B82F6, 0xFF7F1D1D),

        // SHARP COLLECTION
        new SkinDef("shp_1", "Sharp", "USP", "Line", Rarity.COMMON, WeaponType.PISTOL, 0.29, 0xFF38BDF8, 0xFF0F172A),
        new SkinDef("shp_2", "Sharp", "MP7", "Blizzard", Rarity.COMMON, WeaponType.SMG, 0.39, 0xFFE0F2FE, 0xFF1E3A5F),
        new SkinDef("shp_3", "Sharp", "SM1014", "Quake", Rarity.UNCOMMON, WeaponType.SHOTGUN, 1.20, 0xFF6366F1, 0xFF1E1B4B),
        new SkinDef("shp_4", "Sharp", "FN FAL", "Basilisk", Rarity.RARE, WeaponType.RIFLE, 8.70, 0xFF22C55E, 0xFF052E16),
        new SkinDef("shp_5", "Sharp", "AWM", "Polar Night", Rarity.EPIC, WeaponType.SNIPER, 46.00, 0xFF60A5FA, 0xFF0B132B),
        new SkinDef("shp_6", "Sharp", "M16", "Facet", Rarity.LEGENDARY, WeaponType.RIFLE, 174.00, 0xFF818CF8, 0xFF0F172A),
        new SkinDef("shp_7", "Sharp", "Desert Eagle", "Yakuza", Rarity.ARCANE, WeaponType.PISTOL, 485.00, 0xFFEF4444, 0xFFFDE047),
        new SkinDef("shp_8", "Sharp", "Butterfly", "Starfall", Rarity.KNIFE, WeaponType.KNIFE_BUTTERFLY, 3290.00, 0xFFF59E0B, 0xFF1E1B4B),

        // PROJECT Z9 COLLECTION
        new SkinDef("pz9_1", "Project Z9", "P350", "Radiation", Rarity.COMMON, WeaponType.PISTOL, 0.27, 0xFF84CC16, 0xFF1A2E05),
        new SkinDef("pz9_2", "Project Z9", "FABM", "Reactor", Rarity.COMMON, WeaponType.SHOTGUN, 0.38, 0xFF22C55E, 0xFF052E16),
        new SkinDef("pz9_3", "Project Z9", "MP5", "Zone", Rarity.UNCOMMON, WeaponType.SMG, 1.15, 0xFF64748B, 0xFF0F172A),
        new SkinDef("pz9_4", "Project Z9", "M40", "Quake", Rarity.RARE, WeaponType.SNIPER, 7.80, 0xFF6366F1, 0xFF1E1B4B),
        new SkinDef("pz9_5", "Project Z9", "AKR", "Nano", Rarity.EPIC, WeaponType.RIFLE, 36.00, 0xFF22D3EE, 0xFF0F172A),
        new SkinDef("pz9_6", "Project Z9", "M110", "Cyber", Rarity.LEGENDARY, WeaponType.SNIPER, 142.00, 0xFF06B6D4, 0xFF0F172A),
        new SkinDef("pz9_7", "Project Z9", "FAMAS", "Monster", Rarity.ARCANE, WeaponType.RIFLE, 535.00, 0xFF9333EA, 0xFF09090B),
        new SkinDef("pz9_8", "Project Z9", "JKommand", "Ancient", Rarity.KNIFE, WeaponType.KNIFE_M9, 2540.00, 0xFF84CC16, 0xFF1C1917),

        // CHAMELEON COLLECTION
        new SkinDef("chm_1", "Chameleon", "MAC-10", "Purple", Rarity.COMMON, WeaponType.SMG, 0.25, 0xFF9333EA, 0xFF1E1B4B),
        new SkinDef("chm_2", "Chameleon", "Berettas", "Royal", Rarity.COMMON, WeaponType.PISTOL, 0.36, 0xFFF5A623, 0xFF7F1D1D),
        new SkinDef("chm_3", "Chameleon", "M40", "Monster", Rarity.UNCOMMON, WeaponType.SNIPER, 1.30, 0xFF22C55E, 0xFF14532D),
        new SkinDef("chm_4", "Chameleon", "USP", "Chameleon", Rarity.RARE, WeaponType.PISTOL, 9.20, 0xFF10B981, 0xFF6366F1),
        new SkinDef("chm_5", "Chameleon", "M4A1", "Kumo", Rarity.EPIC, WeaponType.RIFLE, 42.00, 0xFFE11D48, 0xFF0F172A),
        new SkinDef("chm_6", "Chameleon", "FN FAL", "Phoenix", Rarity.LEGENDARY, WeaponType.RIFLE, 168.00, 0xFFF97316, 0xFF7F1D1D),
        new SkinDef("chm_7", "Chameleon", "AWM", "Boom", Rarity.ARCANE, WeaponType.SNIPER, 590.00, 0xFFEA580C, 0xFF18181B),
        new SkinDef("chm_8", "Chameleon", "Gloves", "Champion", Rarity.KNIFE, WeaponType.KNIFE_KARAMBIT, 3420.00, 0xFFF5A623, 0xFF1F2937),

        // LEGENDS COLLECTION
        new SkinDef("leg_1", "Legends", "G22", "Relic", Rarity.COMMON, WeaponType.PISTOL, 0.28, 0xFFA16207, 0xFF1C1917),
        new SkinDef("leg_2", "Legends", "M16", "Camo", Rarity.COMMON, WeaponType.RIFLE, 0.42, 0xFF4D7C0F, 0xFF1A2E05),
        new SkinDef("leg_3", "Legends", "M40", "Pro", Rarity.UNCOMMON, WeaponType.SNIPER, 1.45, 0xFF38BDF8, 0xFF1E293B),
        new SkinDef("leg_4", "Legends", "AKR", "Tiger", Rarity.RARE, WeaponType.RIFLE, 8.90, 0xFFF97316, 0xFF1C1917),
        new SkinDef("leg_5", "Legends", "Desert Eagle", "Captain", Rarity.EPIC, WeaponType.PISTOL, 48.00, 0xFFF59E0B, 0xFF0F172A),
        new SkinDef("leg_6", "Legends", "M4", "Demon", Rarity.LEGENDARY, WeaponType.RIFLE, 182.00, 0xFFB91C1C, 0xFF1C1917),
        new SkinDef("leg_7", "Legends", "M110", "Celestial", Rarity.ARCANE, WeaponType.SNIPER, 610.00, 0xFFA855F7, 0xFF1E1B4B),
        new SkinDef("leg_8", "Legends", "Tanto", "Dojo", Rarity.KNIFE, WeaponType.KNIFE_FLIP, 2780.00, 0xFFDC2626, 0xFF0F172A),

        // REVIVAL COLLECTION
        new SkinDef("rvl_1", "Revival", "P350", "Rally", Rarity.COMMON, WeaponType.PISTOL, 0.24, 0xFFEF4444, 0xFF1F2937),
        new SkinDef("rvl_2", "Revival", "FAMAS", "Hull", Rarity.COMMON, WeaponType.RIFLE, 0.37, 0xFF64748B, 0xFF1E293B),
        new SkinDef("rvl_3", "Revival", "Tec-9", "Aurora", Rarity.UNCOMMON, WeaponType.PISTOL, 1.25, 0xFF38BDF8, 0xFF1E1B4B),
        new SkinDef("rvl_4", "Revival", "M4A1", "Mermaids", Rarity.RARE, WeaponType.RIFLE, 8.40, 0xFF06B6D4, 0xFF1E1B4B),
        new SkinDef("rvl_5", "Revival", "AWM", "Gear", Rarity.EPIC, WeaponType.SNIPER, 44.00, 0xFF94A3B8, 0xFF1E293B),
        new SkinDef("rvl_6", "Revival", "FAMAS", "Autumn", Rarity.LEGENDARY, WeaponType.RIFLE, 134.00, 0xFFEA580C, 0xFF451A03),
        new SkinDef("rvl_7", "Revival", "M4", "Pro", Rarity.ARCANE, WeaponType.RIFLE, 520.00, 0xFF3B82F6, 0xFF0F172A),
        new SkinDef("rvl_8", "Revival", "Gloves", "Phoenix", Rarity.KNIFE, WeaponType.KNIFE_M9, 2890.00, 0xFFEF4444, 0xFFF5A623),

        // NEW YEAR COLLECTION
        new SkinDef("nyr_1", "New Year", "G22", "Nest", Rarity.COMMON, WeaponType.PISTOL, 0.30, 0xFF22C55E, 0xFF0F172A),
        new SkinDef("nyr_2", "New Year", "USP", "Ray", Rarity.COMMON, WeaponType.PISTOL, 0.41, 0xFFFBBF24, 0xFF1E293B),
        new SkinDef("nyr_3", "New Year", "M40", "Winter Track", Rarity.UNCOMMON, WeaponType.SNIPER, 1.60, 0xFFE0F2FE, 0xFF1E3A5F),
        new SkinDef("nyr_4", "New Year", "AKR", "Worm", Rarity.RARE, WeaponType.RIFLE, 9.60, 0xFF84CC16, 0xFF1A2E05),
        new SkinDef("nyr_5", "New Year", "M110", "Flow", Rarity.EPIC, WeaponType.SNIPER, 49.00, 0xFF3B82F6, 0xFF0C4A6E),
        new SkinDef("nyr_6", "New Year", "AWM", "Elevation", Rarity.LEGENDARY, WeaponType.SNIPER, 195.00, 0xFF6366F1, 0xFF0F172A),
        new SkinDef("nyr_7", "New Year", "AWM", "V2", Rarity.ARCANE, WeaponType.SNIPER, 710.00, 0xFFF43F5E, 0xFF18181B),
        new SkinDef("nyr_8", "New Year", "Karambit", "Dragon Glass", Rarity.KNIFE, WeaponType.KNIFE_KARAMBIT, 3950.00, 0xFF10B981, 0xFF0F172A),

        // NAMELESS COLLECTION
        new SkinDef("nml_1", "Nameless", "Tec-9", "Necromancer", Rarity.RARE, WeaponType.PISTOL, 18.00, 0xFFDC2626, 0xFF18181B),
        new SkinDef("nml_2", "Nameless", "Desert Eagle", "Blood", Rarity.EPIC, WeaponType.PISTOL, 78.00, 0xFFB91C1C, 0xFF1F2937),
        new SkinDef("nml_3", "Nameless", "M4", "Necromancer", Rarity.LEGENDARY, WeaponType.RIFLE, 260.00, 0xFFDC2626, 0xFF09090B),
        new SkinDef("nml_4", "Nameless", "AWM", "Treasure Hunter", Rarity.ARCANE, WeaponType.SNIPER, 1450.00, 0xFFFBBF24, 0xFF78350F),
        new SkinDef("nml_5", "Nameless", "Karambit", "Gold Nameless", Rarity.KNIFE, WeaponType.KNIFE_KARAMBIT, 5800.00, 0xFFFBBF24, 0xFF92400E)
    );

    public static List<CaseDef> getCases() {
        return Arrays.asList(
            new CaseDef("origin_case", "Origin Case", "Классика · Karambit Gold", "Origin", 100, false, R.drawable.case_origin, 0xFFF5A623),
            new CaseDef("furious_case", "Furious Case", "Огонь · M9 Bayonet", "Furious", 100, false, R.drawable.case_furious, 0xFFEF4444),
            new CaseDef("rival_case", "Rival Case", "Премиум · Karambit Claw", "Rival", 100, false, R.drawable.case_rival, 0xFF3B82F6),
            new CaseDef("fable_case", "Fable Case", "Легенда · Butterfly Legacy", "Fable", 100, false, R.drawable.case_fable, 0xFF10B981),
            new CaseDef("scorpion_case", "Scorpion Case", "Пустыня · Kunai Bone", "Scorpion", 100, false, R.drawable.map_foundry, 0xFFF97316),
            new CaseDef("empire_case", "Empire Case", "Зима · Karambit Universe", "Empire", 100, false, R.drawable.map_frost, 0xFF38BDF8),
            new CaseDef("revenge_case", "Revenge Case", "Штурм · M9 Blue Blood", "Revenge", 100, false, R.drawable.weapons_pack, 0xFFEC4899),
            new CaseDef("sharp_case", "Sharp Case", "Арсенал · Butterfly Starfall", "Sharp", 100, false, R.drawable.armory_knives, 0xFFFBBF24),
            new CaseDef("pz9_case", "Project Z9 Case", "Зона 9 · JKommand Ancient", "Project Z9", 100, false, R.drawable.splash_login, 0xFF84CC16),
            new CaseDef("chameleon_case", "Chameleon Case", "Хамелеон · Перчатки", "Chameleon", 120, false, R.drawable.armory_knives, 0xFFA855F7),
            new CaseDef("legends_case", "Legends Case", "Легенды · Tanto Dojo", "Legends", 120, false, R.drawable.map_province, 0xFFF97316),
            new CaseDef("revival_case", "Revival Case", "Возрождение · Gloves Phoenix", "Revival", 120, false, R.drawable.map_sandstone, 0xFF3B82F6),
            new CaseDef("newyear_case", "New Year Case", "Зима · Karambit Dragon", "New Year", 150, false, R.drawable.map_frost, 0xFF10B981),
            new CaseDef("nameless_case", "Nameless Collection", "Реликвия · Gold Nameless", "Nameless", 250, false, R.drawable.armory_knives, 0xFFFBBF24),
            new CaseDef("origin_box", "Origin Box", "Бюджетный бокс", "Origin", 10, true, R.drawable.case_origin, 0xFF94A3B8),
            new CaseDef("furious_box", "Furious Box", "Бюджетный бокс", "Furious", 10, true, R.drawable.case_furious, 0xFF94A3B8),
            new CaseDef("rival_box", "Rival Box", "Бюджетный бокс", "Rival", 10, true, R.drawable.case_rival, 0xFF94A3B8),
            new CaseDef("fable_box", "Fable Box", "Бюджетный бокс", "Fable", 10, true, R.drawable.case_fable, 0xFF94A3B8),
            new CaseDef("scorpion_box", "Scorpion Box", "Бюджетный бокс", "Scorpion", 10, true, R.drawable.map_foundry, 0xFF94A3B8),
            new CaseDef("empire_box", "Empire Box", "Бюджетный бокс", "Empire", 10, true, R.drawable.map_frost, 0xFF94A3B8),
            new CaseDef("revenge_box", "Revenge Box", "Бюджетный бокс", "Revenge", 10, true, R.drawable.weapons_pack, 0xFF94A3B8),
            new CaseDef("sharp_box", "Sharp Box", "Бюджетный бокс", "Sharp", 10, true, R.drawable.armory_knives, 0xFF94A3B8),
            new CaseDef("pz9_box", "Project Z9 Box", "Бюджетный бокс", "Project Z9", 15, true, R.drawable.splash_login, 0xFF84CC16),
            new CaseDef("chameleon_box", "Chameleon Box", "Бюджетный бокс", "Chameleon", 15, true, R.drawable.map_province, 0xFFA855F7)
        );
    }

    public static SkinDef findSkin(String id) {
        for (SkinDef s : SKINS) {
            if (s.id.equals(id)) return s;
        }
        return SKINS.get(0);
    }

    public static List<SkinDef> skinsInCollection(String collection) {
        List<SkinDef> list = new ArrayList<>();
        for (SkinDef s : SKINS) {
            if (s.collection.equals(collection)) list.add(s);
        }
        return list;
    }

    public static List<SkinDef> skinsOfRarity(Rarity r) {
        List<SkinDef> list = new ArrayList<>();
        for (SkinDef s : SKINS) {
            if (s.rarity == r) list.add(s);
        }
        return list;
    }

    public static SkinDef rollFromCase(CaseDef c, Random rng) {
        double p = rng.nextDouble() * 100.0;
        Rarity chosen;
        if (c.isBox) {
            if (p < 0.08) chosen = Rarity.ARCANE;
            else if (p < 1.2) chosen = Rarity.LEGENDARY;
            else if (p < 6.0) chosen = Rarity.EPIC;
            else if (p < 20.0) chosen = Rarity.RARE;
            else if (p < 50.0) chosen = Rarity.UNCOMMON;
            else chosen = Rarity.COMMON;
        } else {
            if (p < 1.6) chosen = Rarity.KNIFE;
            else if (p < 4.6) chosen = Rarity.ARCANE;
            else if (p < 11.0) chosen = Rarity.LEGENDARY;
            else if (p < 24.0) chosen = Rarity.EPIC;
            else if (p < 48.0) chosen = Rarity.RARE;
            else chosen = Rarity.UNCOMMON;
        }

        List<SkinDef> pool = new ArrayList<>();
        for (SkinDef s : SKINS) {
            if (s.collection.equals(c.collection) && s.rarity == chosen) {
                pool.add(s);
            }
        }
        if (pool.isEmpty()) {
            pool = skinsInCollection(c.collection);
        }
        return pool.get(rng.nextInt(pool.size()));
    }

    public static InvItem createItem(SkinDef s, boolean forceStatTrack, Random rng) {
        boolean st = forceStatTrack || (s.rarity.tier >= 2 && rng.nextDouble() < 0.14);
        double wear = 0.005 + rng.nextDouble() * 0.48;
        return new InvItem(System.nanoTime() ^ rng.nextInt(99999), s.id, st, wear, System.currentTimeMillis());
    }
}
