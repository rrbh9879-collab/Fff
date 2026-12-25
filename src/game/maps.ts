import { MEDIA } from './assets';

export type GameModeId = 'defuse' | 'tdm' | 'arms_race' | 'duel' | 'training';

export interface GameModeDef {
  id: GameModeId;
  title: string;
  enTitle: string;
  desc: string;
  maxPlayers: number;
  durationSec: number;
  targetKills: number;
  rewardGold: number;
}

export interface MapDef {
  id: string;
  name: string;
  theme: 'desert' | 'village' | 'industrial' | 'lab';
  size: string;
  image: string;
  skyColor: number;
  fogColor: number;
  groundColor: string;
  wallColor: string;
  accentColor: string;
  modes: GameModeId[];
  desc: string;
}

export const GAME_MODES: GameModeDef[] = [
  {
    id: 'defuse',
    title: 'Закладка бомбы',
    enTitle: 'Defuse',
    desc: 'Тактические раунды 5×5 с точками A и B и экономикой.',
    maxPlayers: 10,
    durationSec: 120,
    targetKills: 12,
    rewardGold: 45,
  },
  {
    id: 'tdm',
    title: 'Командный бой',
    enTitle: 'Team Deathmatch',
    desc: 'Быстрые перестрелки с возрождением до лимита фрагов.',
    maxPlayers: 10,
    durationSec: 90,
    targetKills: 15,
    rewardGold: 35,
  },
  {
    id: 'arms_race',
    title: 'Гонка вооружений',
    enTitle: 'Arms Race',
    desc: 'Каждые 2 фрага оружие меняется — финал на ноже.',
    maxPlayers: 8,
    durationSec: 120,
    targetKills: 12,
    rewardGold: 40,
  },
  {
    id: 'duel',
    title: 'Дуэль 1 на 1',
    enTitle: 'Duel',
    desc: 'Чистая проверка стрельбы на ближней и средней дистанции.',
    maxPlayers: 2,
    durationSec: 75,
    targetKills: 8,
    rewardGold: 30,
  },
  {
    id: 'training',
    title: 'Полигон',
    enTitle: 'Training',
    desc: 'Бесконечная разминка аима и проверка прицела.',
    maxPlayers: 1,
    durationSec: 180,
    targetKills: 25,
    rewardGold: 20,
  },
];

export const MAPS: MapDef[] = [
  {
    id: 'sandstone',
    name: 'Sandstone',
    theme: 'desert',
    size: 'Средняя',
    image: MEDIA.mapSandstone,
    skyColor: 0x7fb4df,
    fogColor: 0xdcc7a4,
    groundColor: '#C5A477',
    wallColor: '#B89263',
    accentColor: '#7A5434',
    modes: ['defuse', 'tdm', 'arms_race', 'duel', 'training'],
    desc: 'Классический пустынный двор с арками, ящиками и открытым мидом.',
  },
  {
    id: 'province',
    name: 'Province',
    theme: 'village',
    size: 'Большая',
    image: MEDIA.mapProvince,
    skyColor: 0x8fc0e6,
    fogColor: 0xcfc4b4,
    groundColor: '#8D867B',
    wallColor: '#A99C88',
    accentColor: '#7E4A35',
    modes: ['defuse', 'tdm', 'duel', 'training'],
    desc: 'Средиземноморская деревня с узкими улочками, камнем и балконами.',
  },
  {
    id: 'rust',
    name: 'Rust',
    theme: 'industrial',
    size: 'Средняя',
    image: MEDIA.heroArmory,
    skyColor: 0x5c7388,
    fogColor: 0x6f6861,
    groundColor: '#5B5956',
    wallColor: '#6E513F',
    accentColor: '#C2592B',
    modes: ['defuse', 'tdm', 'arms_race', 'duel'],
    desc: 'Индустриальный завод с ржавыми контейнерами и длинными прострелами.',
  },
  {
    id: 'zone9',
    name: 'Zone 9',
    theme: 'lab',
    size: 'Компактная',
    image: MEDIA.splashLogin,
    skyColor: 0x3b4d5e,
    fogColor: 0x454f58,
    groundColor: '#485058',
    wallColor: '#5C6670',
    accentColor: '#E59A24',
    modes: ['tdm', 'arms_race', 'duel', 'training'],
    desc: 'Закрытый тактический сектор для динамичных ближних дуэлей.',
  },
];
