export type RarityKey =
  | 'common'
  | 'uncommon'
  | 'rare'
  | 'epic'
  | 'legendary'
  | 'arcane'
  | 'knife';

export interface RarityMeta {
  key: RarityKey;
  enName: string;
  ruName: string;
  color: string;
  tint: string;
  tier: number;
}

export const RARITIES: Record<RarityKey, RarityMeta> = {
  common: { key: 'common', enName: 'Common', ruName: 'Обычный', color: '#94A3B8', tint: '#1E293B', tier: 0 },
  uncommon: { key: 'uncommon', enName: 'Uncommon', ruName: 'Необычный', color: '#60A5FA', tint: '#172554', tier: 1 },
  rare: { key: 'rare', enName: 'Rare', ruName: 'Редкий', color: '#3B82F6', tint: '#1E3A8A', tier: 2 },
  epic: { key: 'epic', enName: 'Epic', ruName: 'Эпический', color: '#A855F7', tint: '#3B0764', tier: 3 },
  legendary: { key: 'legendary', enName: 'Legendary', ruName: 'Легендарный', color: '#EC4899', tint: '#500724', tier: 4 },
  arcane: { key: 'arcane', enName: 'Arcane', ruName: 'Аркана', color: '#EF4444', tint: '#450A0A', tier: 5 },
  knife: { key: 'knife', enName: 'Nameless', ruName: 'Нож', color: '#F5A623', tint: '#451A03', tier: 6 },
};

export const RARITY_BY_TIER: RarityMeta[] = Object.values(RARITIES).sort((a, b) => a.tier - b.tier);

export type WeaponType =
  | 'RIFLE'
  | 'SNIPER'
  | 'PISTOL'
  | 'SMG'
  | 'SHOTGUN'
  | 'KNIFE_KARAMBIT'
  | 'KNIFE_M9'
  | 'KNIFE_BUTTERFLY'
  | 'KNIFE_FLIP';

export type CollectionName = 'Origin' | 'Furious' | 'Rival' | 'Fable';

export interface SkinDef {
  id: string;
  collection: CollectionName;
  weapon: string;
  name: string;
  rarity: RarityKey;
  type: WeaponType;
  price: number;
  accentA: string;
  accentB: string;
}

export interface InvItem {
  uid: string;
  skinId: string;
  statTrack: boolean;
  wear: number;
  obtainedAt: number;
}

export interface CaseDef {
  id: string;
  title: string;
  subtitle: string;
  collection: CollectionName;
  price: number;
  isBox: boolean;
  image: string;
  accent: string;
}

export const ASSETS = {
  avatar: '/src/assets/images/app_avatar_icon_1798102983961.jpg',
  hero: '/src/assets/images/hero_armory_banner_1798102988763.jpg',
  origin: '/src/assets/images/case_origin_1798102986654.jpg',
  furious: '/src/assets/images/case_furious_1798102986319.jpg',
  rival: '/src/assets/images/case_rival_1798102986933.jpg',
  fable: '/src/assets/images/case_fable_1798102986122.jpg',
} as const;

export const SKINS: SkinDef[] = [
  // ORIGIN
  { id: 'orig_1', collection: 'Origin', weapon: 'P350', name: 'Savannah', rarity: 'common', type: 'PISTOL', price: 0.25, accentA: '#D9B382', accentB: '#6B5335' },
  { id: 'orig_2', collection: 'Origin', weapon: 'SM1014', name: 'Pathfinder', rarity: 'common', type: 'SHOTGUN', price: 0.30, accentA: '#8D99AE', accentB: '#4A5759' },
  { id: 'orig_3', collection: 'Origin', weapon: 'UMP45', name: 'Iron', rarity: 'uncommon', type: 'SMG', price: 0.85, accentA: '#CBD5E1', accentB: '#334155' },
  { id: 'orig_4', collection: 'Origin', weapon: 'M4', name: 'Grand Prix', rarity: 'rare', type: 'RIFLE', price: 6.50, accentA: '#F59E0B', accentB: '#1F2937' },
  { id: 'orig_5', collection: 'Origin', weapon: 'AKR', name: 'Carbon', rarity: 'epic', type: 'RIFLE', price: 24.00, accentA: '#475569', accentB: '#0F172A' },
  { id: 'orig_6', collection: 'Origin', weapon: 'Desert Eagle', name: 'Red Dragon', rarity: 'legendary', type: 'PISTOL', price: 92.00, accentA: '#EF4444', accentB: '#F59E0B' },
  { id: 'orig_7', collection: 'Origin', weapon: 'AWM', name: 'Sport', rarity: 'arcane', type: 'SNIPER', price: 420.00, accentA: '#EF4444', accentB: '#F8FAFC' },
  { id: 'orig_8', collection: 'Origin', weapon: 'Karambit', name: 'Gold', rarity: 'knife', type: 'KNIFE_KARAMBIT', price: 2850.00, accentA: '#FBBF24', accentB: '#92400E' },

  // FURIOUS
  { id: 'fur_1', collection: 'Furious', weapon: 'G22', name: 'Frost Wyrm', rarity: 'common', type: 'PISTOL', price: 0.22, accentA: '#93C5FD', accentB: '#1E293B' },
  { id: 'fur_2', collection: 'Furious', weapon: 'MP7', name: 'Offroad', rarity: 'common', type: 'SMG', price: 0.35, accentA: '#F97316', accentB: '#27272A' },
  { id: 'fur_3', collection: 'Furious', weapon: 'P90', name: 'Radiation', rarity: 'uncommon', type: 'SMG', price: 1.10, accentA: '#84CC16', accentB: '#1A2E05' },
  { id: 'fur_4', collection: 'Furious', weapon: 'FAMAS', name: 'Beagle', rarity: 'rare', type: 'RIFLE', price: 5.80, accentA: '#FB7185', accentB: '#3F3F46' },
  { id: 'fur_5', collection: 'Furious', weapon: 'M4', name: 'Night Wolf', rarity: 'epic', type: 'RIFLE', price: 32.00, accentA: '#A855F7', accentB: '#09090B' },
  { id: 'fur_6', collection: 'Furious', weapon: 'AKR', name: 'Necromancer', rarity: 'legendary', type: 'RIFLE', price: 118.00, accentA: '#DC2626', accentB: '#18181B' },
  { id: 'fur_7', collection: 'Furious', weapon: 'AWM', name: 'Genesis', rarity: 'arcane', type: 'SNIPER', price: 495.00, accentA: '#EC4899', accentB: '#1E1B4B' },
  { id: 'fur_8', collection: 'Furious', weapon: 'M9 Bayonet', name: 'Scratch', rarity: 'knife', type: 'KNIFE_M9', price: 2350.00, accentA: '#E11D48', accentB: '#1F2937' },

  // RIVAL
  { id: 'riv_1', collection: 'Rival', weapon: 'USP', name: 'Geometric', rarity: 'common', type: 'PISTOL', price: 0.28, accentA: '#38BDF8', accentB: '#1E293B' },
  { id: 'riv_2', collection: 'Rival', weapon: 'MP5', name: 'Zone', rarity: 'common', type: 'SMG', price: 0.32, accentA: '#64748B', accentB: '#0F172A' },
  { id: 'riv_3', collection: 'Rival', weapon: 'P350', name: 'Forest Spirit', rarity: 'uncommon', type: 'PISTOL', price: 1.25, accentA: '#10B981', accentB: '#064E3B' },
  { id: 'riv_4', collection: 'Rival', weapon: 'M16', name: 'Winged', rarity: 'rare', type: 'RIFLE', price: 8.90, accentA: '#60A5FA', accentB: '#172554' },
  { id: 'riv_5', collection: 'Rival', weapon: 'AWM', name: 'Scratch', rarity: 'epic', type: 'SNIPER', price: 39.50, accentA: '#2563EB', accentB: '#E2E8F0' },
  { id: 'riv_6', collection: 'Rival', weapon: 'M4', name: 'Samurai', rarity: 'legendary', type: 'RIFLE', price: 145.00, accentA: '#F43F5E', accentB: '#0F172A' },
  { id: 'riv_7', collection: 'Rival', weapon: 'AKR', name: 'Treasure Hunter', rarity: 'arcane', type: 'RIFLE', price: 620.00, accentA: '#F59E0B', accentB: '#1E3A8A' },
  { id: 'riv_8', collection: 'Rival', weapon: 'Karambit', name: 'Claw', rarity: 'knife', type: 'KNIFE_KARAMBIT', price: 2600.00, accentA: '#3B82F6', accentB: '#111827' },

  // FABLE
  { id: 'fab_1', collection: 'Fable', weapon: 'Tec-9', name: 'Fable', rarity: 'common', type: 'PISTOL', price: 0.30, accentA: '#D97706', accentB: '#292524' },
  { id: 'fab_2', collection: 'Fable', weapon: 'SM1014', name: 'Blaster', rarity: 'common', type: 'SHOTGUN', price: 0.40, accentA: '#F59E0B', accentB: '#1C1917' },
  { id: 'fab_3', collection: 'Fable', weapon: 'UMP45', name: 'Cerberus', rarity: 'uncommon', type: 'SMG', price: 1.45, accentA: '#10B981', accentB: '#1F2937' },
  { id: 'fab_4', collection: 'Fable', weapon: 'P90', name: 'Samurai', rarity: 'rare', type: 'SMG', price: 9.80, accentA: '#D946EF', accentB: '#1E1B4B' },
  { id: 'fab_5', collection: 'Fable', weapon: 'Desert Eagle', name: 'Morgan', rarity: 'epic', type: 'PISTOL', price: 44.00, accentA: '#22C55E', accentB: '#78350F' },
  { id: 'fab_6', collection: 'Fable', weapon: 'M4', name: 'Lizard', rarity: 'legendary', type: 'RIFLE', price: 165.00, accentA: '#14B8A6', accentB: '#134E4A' },
  { id: 'fab_7', collection: 'Fable', weapon: 'M16', name: 'Triumphant', rarity: 'arcane', type: 'RIFLE', price: 580.00, accentA: '#FBBF24', accentB: '#065F46' },
  { id: 'fab_8', collection: 'Fable', weapon: 'Butterfly', name: 'Legacy', rarity: 'knife', type: 'KNIFE_BUTTERFLY', price: 3150.00, accentA: '#F5A623', accentB: '#14532D' },
  { id: 'fab_9', collection: 'Fable', weapon: 'Flip Knife', name: 'Dragon Glass', rarity: 'knife', type: 'KNIFE_FLIP', price: 1950.00, accentA: '#10B981', accentB: '#0F172A' },
];

export const CASES: CaseDef[] = [
  { id: 'origin_case', title: 'Origin Case', subtitle: 'Классическая коллекция · Karambit Gold', collection: 'Origin', price: 100, isBox: false, image: ASSETS.origin, accent: '#F5A623' },
  { id: 'furious_case', title: 'Furious Case', subtitle: 'Огненная серия · M9 Bayonet Scratch', collection: 'Furious', price: 100, isBox: false, image: ASSETS.furious, accent: '#EF4444' },
  { id: 'rival_case', title: 'Rival Case', subtitle: 'Премиум арсенал · Karambit Claw', collection: 'Rival', price: 100, isBox: false, image: ASSETS.rival, accent: '#3B82F6' },
  { id: 'fable_case', title: 'Fable Case', subtitle: 'Легендарный сундук · Butterfly Legacy', collection: 'Fable', price: 100, isBox: false, image: ASSETS.fable, accent: '#10B981' },
  { id: 'origin_box', title: 'Origin Box', subtitle: 'Бюджетный бокс · Origin', collection: 'Origin', price: 10, isBox: true, image: ASSETS.origin, accent: '#94A3B8' },
  { id: 'furious_box', title: 'Furious Box', subtitle: 'Бюджетный бокс · Furious', collection: 'Furious', price: 10, isBox: true, image: ASSETS.furious, accent: '#94A3B8' },
  { id: 'rival_box', title: 'Rival Box', subtitle: 'Бюджетный бокс · Rival', collection: 'Rival', price: 10, isBox: true, image: ASSETS.rival, accent: '#94A3B8' },
  { id: 'fable_box', title: 'Fable Box', subtitle: 'Бюджетный бокс · Fable', collection: 'Fable', price: 10, isBox: true, image: ASSETS.fable, accent: '#94A3B8' },
];

export function findSkin(id: string): SkinDef {
  return SKINS.find((s) => s.id === id) ?? SKINS[0];
}

export function getItemPrice(item: InvItem): number {
  const s = findSkin(item.skinId);
  const stMult = item.statTrack ? 1.85 : 1;
  const wearMult = item.wear < 0.07 ? 1.18 : item.wear < 0.15 ? 1.06 : 1;
  return Math.round(s.price * stMult * wearMult * 100) / 100;
}

export function rollSkin(caseDef: CaseDef): SkinDef {
  const p = Math.random() * 100;
  let rarity: RarityKey;
  if (caseDef.isBox) {
    if (p < 0.08) rarity = 'arcane';
    else if (p < 1.2) rarity = 'legendary';
    else if (p < 6) rarity = 'epic';
    else if (p < 20) rarity = 'rare';
    else if (p < 50) rarity = 'uncommon';
    else rarity = 'common';
  } else {
    if (p < 1.6) rarity = 'knife';
    else if (p < 4.6) rarity = 'arcane';
    else if (p < 11) rarity = 'legendary';
    else if (p < 24) rarity = 'epic';
    else if (p < 48) rarity = 'rare';
    else rarity = 'uncommon';
  }

  let pool = SKINS.filter((s) => s.collection === caseDef.collection && s.rarity === rarity);
  if (pool.length === 0) {
    pool = SKINS.filter((s) => s.collection === caseDef.collection);
  }
  return pool[Math.floor(Math.random() * pool.length)];
}

export function createInvItem(skin: SkinDef): InvItem {
  const meta = RARITIES[skin.rarity];
  return {
    uid: `${Date.now()}_${Math.random().toString(36).slice(2, 9)}`,
    skinId: skin.id,
    statTrack: meta.tier >= 2 && Math.random() < 0.14,
    wear: Math.round((0.005 + Math.random() * 0.48) * 10000) / 10000,
    obtainedAt: Date.now(),
  };
}

export function fmtGold(val: number): string {
  return `${val.toFixed(2)} G`;
}
