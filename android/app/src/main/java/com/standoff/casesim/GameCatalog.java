package com.standoff.casesim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * DRAVEN v2.5.0 catalog: 16 game modes (classic Standoff 2 + custom DRAVEN modes)
 * paired with 48 large custom 3D maps across 16 biomes.
 */
public final class GameCatalog {
    public static final class ModeDef {
        public final String id, title, shortName, format, desc;
        public final List<String> mapIds;
        ModeDef(String id, String title, String shortName, String format, String desc, String... mapIds) {
            this.id = id; this.title = title; this.shortName = shortName;
            this.format = format; this.desc = desc; this.mapIds = Arrays.asList(mapIds);
        }
    }

    public static final class MapDef {
        public final String id, name, biome, sizeLabel, desc;
        public final int bgRes, skyHex, floorHex, wallHex, crateHex;
        MapDef(String id, String name, String biome, String sizeLabel, String desc,
               int bgRes, int skyHex, int floorHex, int wallHex, int crateHex) {
            this.id = id; this.name = name; this.biome = biome; this.sizeLabel = sizeLabel; this.desc = desc;
            this.bgRes = bgRes; this.skyHex = skyHex; this.floorHex = floorHex; this.wallHex = wallHex; this.crateHex = crateHex;
        }
        public String objPath() { return "models/map_" + id + ".obj"; }
    }

    public static final List<ModeDef> MODES = Arrays.asList(
        new ModeDef("defuse", "Закладка бомбы", "Бомба", "5v5", "Классика 5v5: точки A и B, мид, фланги и балконы.",
            "sandstone","province","rust","zone9","sakura","breeze","dune","hanami",
            "dune_gate","old_quarter","foundry_7","harbor_dock","solar_yard","frost_station",
            "mirage_outpost","cedar_mill","obsidian_citadel","eclipse_sector","iron_bastion","canyon_outpost"),
        new ModeDef("competitive", "Соревновательный", "ММ", "5v5", "Рейтинговый матч с MMR, сезонной лигой и наградой голдой.",
            "sandstone","province","rust","zone9","sakura","breeze","dune",
            "dune_gate","old_quarter","foundry_7","frost_station","obsidian_citadel","eclipse_sector","glacier_dam","red_monastery"),
        new ModeDef("allies", "Союзники", "2v2", "2v2", "Напряжённые парные раунды 2v2 на тактических картах.",
            "stone_alley","roofline","courtyard","vault_2v2","ashen_depot","glass_atrium","crimson_bridge","phantom_yard"),
        new ModeDef("duel_2v2", "Дуэль 2/2", "2/2", "2v2", "Симметричная дуэль пара на пару без лишних укрытий.",
            "crimson_bridge","ashen_depot","glass_atrium","phantom_yard","courtyard","stone_alley"),
        new ModeDef("tdm", "Командный бой", "КБ", "5v5", "Большие арены с мгновенным возрождением и любым оружием.",
            "arena","yard","cargo_pit","metro_hub","market_bazaar","container_row",
            "neon_overpass","titan_hangar","iron_bastion","foundry_7","canyon_outpost"),
        new ModeDef("duel", "Дуэль", "1v1", "1v1", "Чистая дуэль 1 на 1 на реакцию и контроль отдачи.",
            "bridge","long_bridge","twin_towers","ridge_sniper","canal_line","phantom_yard","yard"),
        new ModeDef("arms_race", "Гонка вооружений", "Гонка", "FFA", "Смена ствола за каждое убийство до финального золотого ножа.",
            "arena","yard","cargo_pit","metro_hub","neon_overpass","titan_hangar","hanami"),
        new ModeDef("sniper", "Снайперы", "AWM", "5v5", "Только снайперские винтовки, дальние прострелы и нож.",
            "bridge","long_bridge","twin_towers","ridge_sniper","eagle_peak","glacier_dam","frost_station"),
        new ModeDef("arcade", "Аркада", "Аркада", "5v5", "Динамичные раунды с быстрой закупкой и плотным боем.",
            "container_row","market_bazaar","metro_hub","courtyard","arena","neon_overpass","glass_atrium"),
        new ModeDef("escalation", "Эскалация", "Эск.", "5v5", "Командная прокачка арсенала от пистолетов до тяжёлых винтовок.",
            "reactor_core","obsidian_citadel","zone9","rust","foundry_7","harbor_dock","iron_bastion"),
        new ModeDef("training", "Полигон", "Полигон", "1v0", "Открытый полигон, киллхаус и дальнее стрельбище 150 м.",
            "training_outside","killhouse_alpha","ballistics_range","canal_line"),
        new ModeDef("capture_flag", "Захват флага", "Флаг", "5v5", "Укради флаг на базе врага и удержи свою точку до конца.",
            "obsidian_citadel","canyon_outpost","glacier_dam","harbor_dock","reactor_core"),
        new ModeDef("control_point", "Контроль точек", "Точки", "5v5", "Удерживай три сектора одновременно и копи очки победы.",
            "eclipse_sector","iron_bastion","red_monastery","breeze","mirage_outpost"),
        new ModeDef("intercept", "Перехват", "Пхвт", "5v5", "Командный штурм груза в крупных многоуровневых комплексах.",
            "titan_hangar","foundry_7","harbor_dock","cedar_mill","neon_overpass"),
        new ModeDef("knife_arena", "Только ножи", "Ножи", "4v4", "Ближний бой на любимых ножах без огнестрельного оружия.",
            "phantom_yard","crimson_bridge","red_monastery","glass_atrium"),
        new ModeDef("headshot_pro", "Только хэдшоты", "HS Pro", "5v5", "Свой кибер-режим: урон засчитывается только точным попаданием в голову.",
            "eagle_peak","eclipse_sector","old_quarter","dune_gate","sandstone")
    );

    public static final List<MapDef> MAPS = Arrays.asList(
        new MapDef("sandstone","Sandstone","Пустыня","5v5","Светлые песчаные ворота, широкий мид и точки A/B.",R.drawable.map_sandstone,0xFFE6C896,0xFFD4B68A,0xFFC29F6E,0xFF8C6239),
        new MapDef("province","Province","Камень","5v5","Старинные каменные улочки, арки и верхние балконы.",R.drawable.map_province,0xFFBAC6D4,0xFFAFA79A,0xFF8E8577,0xFF6B533C),
        new MapDef("rust","Rust","Завод","5v5","Ржавые трубы, верхняя эстакада и индустриальный центр.",R.drawable.map_foundry,0xFFBDA288,0xFF7A5640,0xFF8A5C44,0xFF475569),
        new MapDef("zone9","Zone 9","Сектор","5v5","Закрытая зона хранения, длинные коридоры и рампа.",R.drawable.splash_login,0xFF64748B,0xFF4B5563,0xFF374151,0xFFF5A623),
        new MapDef("sakura","Sakura","Япония","5v5","Весенние дворики, мосты, ворота и пагоды.",R.drawable.map_province,0xFFE6C2CE,0xFFB6A8AE,0xFF7E6D75,0xFF5D464E),
        new MapDef("breeze","Breeze","Побережье","5v5","Большой приморский курорт с широкими террасами.",R.drawable.map_sandstone,0xFF9AC4E0,0xFFCDBEA0,0xFFB0A284,0xFF5E8296),
        new MapDef("dune","Dune","Дюна","5v5","Жаркий восточный город с рынком и проходами.",R.drawable.map_sandstone,0xFFF0C88D,0xFFD8AE78,0xFFB88856,0xFF7A5230),
        new MapDef("hanami","Hanami","Храм","5v5","Сады у храма, короткие фланги и каменный двор.",R.drawable.map_province,0xFFD6B4C4,0xFF9C8E98,0xFF6E5E6A,0xFF8C4E5E),
        new MapDef("arena","Arena","Арена","TDM","Симметричная большая арена для быстрых фрагов.",R.drawable.map_foundry,0xFF9FA8B2,0xFF6A6E74,0xFF525A64,0xFFD97706),
        new MapDef("yard","Yard","Двор","TDM","Индустриальный двор с ящиками и балконами.",R.drawable.map_foundry,0xFFA6B2C0,0xFF747D88,0xFF545E6A,0xFFB45309),
        new MapDef("bridge","Bridge","Мост","1v1","Классический длинный мост для дуэлей.",R.drawable.map_sandstone,0xFFD4C2A2,0xFF9A8B76,0xFF6E6254,0xFF4E4337),
        new MapDef("training_outside","Training Outside","Полигон","1v0","Открытый полигон с мишенями, ящиками и стендами.",R.drawable.armory_knives,0xFF8EB0CE,0xFF76828E,0xFF56606A,0xFFD97706),
        new MapDef("dune_gate","Dune Gate","Пустыня","5v5","Песчаные ворота, центральный мост и балконы.",R.drawable.map_sandstone,0xFFE6C896,0xFFD4B68A,0xFFC29F6E,0xFF8C6239),
        new MapDef("old_quarter","Old Quarter","Камень","5v5","Каменные кварталы с просторными точками A и B.",R.drawable.map_province,0xFFBAC6D4,0xFFAFA79A,0xFF8E8577,0xFF6B533C),
        new MapDef("foundry_7","Foundry 7","Завод","5v5","Сталелитейный цех с металлическими переходами.",R.drawable.map_foundry,0xFFBDA288,0xFF6D5A4E,0xFF8A5C44,0xFF475569),
        new MapDef("harbor_dock","Harbor Dock","Порт","5v5","Грузовой пирс, контейнеры и складские ангары.",R.drawable.splash_login,0xFF8FA8C2,0xFF667684,0xFF4B5D6E,0xFF9A5B2F),
        new MapDef("solar_yard","Solar Yard","Песчаник","5v5","Солнечный двор с длинными прострелами.",R.drawable.map_sandstone,0xFFF0C48D,0xFFD69E70,0xFFB87F54,0xFF754C2E),
        new MapDef("frost_station","Frost Station","Снег","5v5","Зимнее депо, стальные ангары и вагоны.",R.drawable.map_frost,0xFFCBD9E6,0xFFC4D4E0,0xFF7C90A6,0xFF3E4C5E),
        new MapDef("mirage_outpost","Mirage Outpost","Оазис","5v5","Большой форпост с двухуровневым мидом.",R.drawable.map_sandstone,0xFFDFBE8A,0xFFC9A675,0xFFAA8454,0xFF6F4D2A),
        new MapDef("cedar_mill","Cedar Mill","Лесопилка","5v5","Старый комбинат с деревянными штабелями.",R.drawable.map_foundry,0xFF9EB0C0,0xFF6F6354,0xFF5D5346,0xFF8C5A34),
        new MapDef("stone_alley","Stone Alley","Двор","2v2","Каменная аллея с быстрым выходом для союзников.",R.drawable.map_province,0xFFB6C2CE,0xFFA89F92,0xFF7E7568,0xFF5D4B3B),
        new MapDef("roofline","Roofline","Крыши","2v2","Высотные террасы и открытые позиции 2v2.",R.drawable.map_foundry,0xFFA8B9CE,0xFF747E8C,0xFF545E6B,0xFFB45309),
        new MapDef("courtyard","Courtyard","Дворик","2v2","Симметричный двор с колоннами и арками.",R.drawable.map_sandstone,0xFFDCC19A,0xFFC7AD88,0xFFA48A68,0xFF7C5A38),
        new MapDef("vault_2v2","Vault 2v2","Хранилище","2v2","Укреплённый зал банка для напарников.",R.drawable.splash_login,0xFF475569,0xFF3E4856,0xFF334155,0xFFF59E0B),
        new MapDef("cargo_pit","Cargo Pit","Контейнеры","TDM","Ящики и грузовые контейнеры в большом доке.",R.drawable.map_foundry,0xFF9FA8B2,0xFF6A6E74,0xFF8C5A3C,0xFF2B6CB0),
        new MapDef("metro_hub","Metro Hub","Метро","TDM","Подземная станция с колоннами и путями.",R.drawable.splash_login,0xFF334155,0xFF475569,0xFF334155,0xFF64748B),
        new MapDef("market_bazaar","Market Bazaar","Рынок","TDM","Базарная площадь с быстрыми флангами.",R.drawable.map_province,0xFFE2BE8E,0xFFA48060,0xFF8F6B4B,0xFF5C4028),
        new MapDef("container_row","Container Row","Доки","TDM","Узкие линии между морскими контейнерами.",R.drawable.map_frost,0xFF8B9BAE,0xFF596573,0xFF445261,0xFFC2410C),
        new MapDef("long_bridge","Long Bridge","Мост","1v1","Длинный прямой мост под AWM и дуэли.",R.drawable.map_sandstone,0xFFD4C2A2,0xFF9A8B76,0xFF6E6254,0xFF4E4337),
        new MapDef("twin_towers","Twin Towers","Башни","1v1","Две симметричные позиции напротив.",R.drawable.map_province,0xFFB5C4D4,0xFF7F8A96,0xFF5C6672,0xFF9C6635),
        new MapDef("ridge_sniper","Ridge Sniper","Хребет","AWM","Снежный хребет с дальним обзором.",R.drawable.map_frost,0xFFC4D4E4,0xFFBAC8D6,0xFF7E90A4,0xFF4A5868),
        new MapDef("canal_line","Canal Line","Канал","1v1","Прямой бетонный канал с укрытиями.",R.drawable.map_foundry,0xFF94A3B8,0xFF64748B,0xFF475569,0xFFD97706),
        new MapDef("obsidian_citadel","Obsidian Citadel","Цитадель","5v5","Огромная тёмная крепость с бастионами, мостами и двумя плентами.",R.drawable.splash_login,0xFF334155,0xFF283242,0xFF1F2937,0xFFF5A623),
        new MapDef("eclipse_sector","Eclipse Sector","Эклипс","5v5","Ночной научный комплекс с реакторным залом и стеклянными галереями.",R.drawable.map_frost,0xFF1E293B,0xFF334155,0xFF475569,0xFF38BDF8),
        new MapDef("iron_bastion","Iron Bastion","Бастион","5v5","Гигантский портовый укрепрайон с кранами, рампами и туннелями.",R.drawable.map_foundry,0xFF7C8A98,0xFF525E6B,0xFF3F4B58,0xFFD97706),
        new MapDef("canyon_outpost","Canyon Outpost","Каньон","5v5","Большая пустынная база в расщелине с двумя длинными флангами.",R.drawable.map_sandstone,0xFFDCA978,0xFFB97C4E,0xFF965E36,0xFF663D22),
        new MapDef("glacier_dam","Glacier Dam","Плотина","5v5","Заснеженная ГЭС с гигантским прострелом и обходными шахтами.",R.drawable.map_frost,0xFFB8CCE0,0xFFA6BCCC,0xFF6F8499,0xFF3B4958),
        new MapDef("red_monastery","Red Monastery","Монастырь","5v5","Высокогорный храм с красными колоннами, дворами и террасами.",R.drawable.map_province,0xFFD9B2A8,0xFF8C564A,0xFF6B3F36,0xFFC29B6B),
        new MapDef("neon_overpass","Neon Overpass","Эстакада","TDM","Многоуровневая транспортная развязка для динамичного командного боя.",R.drawable.splash_login,0xFF283044,0xFF3D455C,0xFF2A3248,0xFFEC4899),
        new MapDef("titan_hangar","Titan Hangar","Ангар","TDM","Огромный сборочный ангар с мостовыми балками и грузовыми отсеками.",R.drawable.map_foundry,0xFF6E7A88,0xFF4C5562,0xFF3C4450,0xFFF59E0B),
        new MapDef("ashen_depot","Ashen Depot","Депо","2v2","Железнодорожный узел с вагонами для Союзников и Дуэли 2/2.",R.drawable.map_foundry,0xFF8C8682,0xFF5D5752,0xFF4A443F,0xFF9E4B2E),
        new MapDef("glass_atrium","Glass Atrium","Атриум","2v2","Светлый симметричный атриум с колоннадой и вторым ярусом.",R.drawable.map_province,0xFFC2D4E4,0xFFB4BDC6,0xFF7B8794,0xFF3B82F6),
        new MapDef("crimson_bridge","Crimson Bridge","Мост+","2v2","Широкий двухуровневый мост, созданный под Дуэль 2/2 и ножи.",R.drawable.map_sandstone,0xFFD8A89A,0xFF7C4E46,0xFF5E3A34,0xFFD4A373),
        new MapDef("phantom_yard","Phantom Yard","Фантом","1v1","Идеально симметричный тактический двор под 1v1, 2/2 и дуэли на ножах.",R.drawable.splash_login,0xFF4A5568,0xFF384152,0xFF2D3748,0xFFF5A623),
        new MapDef("eagle_peak","Eagle Peak","Пик","AWM","Высокогорный хребет со скальными позициями на сверхдальней дистанции.",R.drawable.map_frost,0xFFAAC4DE,0xFF90A6BA,0xFF627588,0xFF455566),
        new MapDef("reactor_core","Reactor Core","Реактор","Эск.","Большая круглая арена с центральным ядром для Эскалации и Захвата флага.",R.drawable.map_foundry,0xFF4B5563,0xFF394150,0xFF29303C,0xFF22D3EE),
        new MapDef("killhouse_alpha","Killhouse Alpha","Киллхаус","Полигон","Тактический тренировочный комплекс с комнатами, дверьми и мишенями.",R.drawable.armory_knives,0xFF92A8BC,0xFF6E7782,0xFF545D68,0xFFD97706),
        new MapDef("ballistics_range","Ballistics Range","Стрельбище","Полигон","Открытый 150-метровый тир с дистанциями 25/50/100/150 м и укрытиями.",R.drawable.armory_knives,0xFF9EC2DE,0xFF8C8474,0xFF686054,0xFFEF4444)
    );

    public static ModeDef findMode(String id) { for (ModeDef m : MODES) if (m.id.equals(id)) return m; return MODES.get(0); }
    public static MapDef findMap(String id) { for (MapDef m : MAPS) if (m.id.equals(id)) return m; return MAPS.get(0); }
    public static List<MapDef> mapsForMode(String modeId) {
        ModeDef mode = findMode(modeId); List<MapDef> out = new ArrayList<>();
        for (String mid : mode.mapIds) out.add(findMap(mid)); return out;
    }
}
