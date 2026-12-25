import { InvItem } from './data';
import { GameModeId } from './maps';
import { MEDIA } from './assets';

export interface UserProfile {
  signedIn: boolean;
  provider: 'google' | 'guest';
  id: string;
  nickname: string;
  email: string;
  avatar: string;
  rank: string;
  level: number;
  kd: number;
  wins: number;
  kills: number;
  headshots: number;
}

export interface CrosshairSettings {
  style: 'cross' | 'dot' | 'dynamic';
  color: string;
  size: number;
  gap: number;
  thickness: number;
}

export interface AppSettings {
  fpsCap: 30 | 60 | 120;
  fov: number;
  shadows: boolean;
  sensitivity: number;
  invertY: boolean;
  masterVolume: number;
  sfxVolume: number;
  muted: boolean;
  crosshair: CrosshairSettings;
}

export interface FriendItem {
  id: string;
  nickname: string;
  rank: string;
  status: 'online' | 'lobby' | 'offline';
  avatar: string;
}

export interface LobbyConfig {
  id: string;
  code: string;
  name: string;
  hostName: string;
  modeId: GameModeId;
  mapId: string;
  maxPlayers: number;
  privateRoom: boolean;
  friendlyFire: boolean;
  roundTime: number;
  startMoney: number;
  members: { id: string; nickname: string; team: 'CT' | 'T'; ready: boolean; isBot?: boolean }[];
}

export interface AppState {
  profile: UserProfile;
  gold: number;
  silver: number;
  opened: number;
  arcaneDrops: number;
  bestDropName: string;
  bestDropValue: number;
  inventory: InvItem[];
  settings: AppSettings;
  friends: FriendItem[];
  lobby: LobbyConfig;
}

const KEY = 'so2_portal_full_v2';

export function randomPlayerId(): string {
  return String(10000000 + Math.floor(Math.random() * 89999999));
}

export function randomCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < 6; i++) out += chars[Math.floor(Math.random() * chars.length)];
  return out;
}

export const DEFAULT_APP_STATE: AppState = {
  profile: {
    signedIn: false,
    provider: 'guest',
    id: '48291045',
    nickname: 'Player_SO2',
    email: '',
    avatar: MEDIA.avatar,
    rank: 'Gold IV',
    level: 28,
    kd: 1.42,
    wins: 64,
    kills: 0,
    headshots: 0,
  },
  gold: 650,
  silver: 1240,
  opened: 0,
  arcaneDrops: 0,
  bestDropName: '—',
  bestDropValue: 0,
  inventory: [],
  settings: {
    fpsCap: 60,
    fov: 75,
    shadows: true,
    sensitivity: 1.0,
    invertY: false,
    masterVolume: 0.7,
    sfxVolume: 0.85,
    muted: false,
    crosshair: {
      style: 'cross',
      color: '#4ADE80',
      size: 10,
      gap: 4,
      thickness: 2,
    },
  },
  friends: [
    { id: '71940211', nickname: 'Kiro_AWM', rank: 'Master', status: 'online', avatar: MEDIA.operatorCT },
    { id: '55103982', nickname: 'VortexRU', rank: 'Diamond II', status: 'lobby', avatar: MEDIA.operatorT },
    { id: '88342107', nickname: 'SandiX', rank: 'Gold III', status: 'offline', avatar: MEDIA.caseRival },
  ],
  lobby: {
    id: 'lobby_main',
    code: 'SO2WIN',
    name: 'Кастомный микс Sandstone',
    hostName: 'Player_SO2',
    modeId: 'tdm',
    mapId: 'sandstone',
    maxPlayers: 10,
    privateRoom: false,
    friendlyFire: false,
    roundTime: 120,
    startMoney: 800,
    members: [
      { id: '48291045', nickname: 'Player_SO2', team: 'CT', ready: true },
      { id: 'bot_1', nickname: 'Ghost_Bot', team: 'T', ready: true, isBot: true },
      { id: 'bot_2', nickname: 'Sniper_Bot', team: 'T', ready: true, isBot: true },
    ],
  },
};

export function loadAppState(): AppState {
  try {
    const raw = localStorage.getItem(KEY);
    if (!raw) return DEFAULT_APP_STATE;
    const p = JSON.parse(raw) as Partial<AppState>;
    return {
      ...DEFAULT_APP_STATE,
      ...p,
      profile: { ...DEFAULT_APP_STATE.profile, ...(p.profile || {}) },
      settings: {
        ...DEFAULT_APP_STATE.settings,
        ...(p.settings || {}),
        crosshair: {
          ...DEFAULT_APP_STATE.settings.crosshair,
          ...(p.settings?.crosshair || {}),
        },
      },
      friends: Array.isArray(p.friends) ? p.friends : DEFAULT_APP_STATE.friends,
      lobby: p.lobby ? { ...DEFAULT_APP_STATE.lobby, ...p.lobby } : DEFAULT_APP_STATE.lobby,
      inventory: Array.isArray(p.inventory) ? p.inventory : [],
    };
  } catch {
    return DEFAULT_APP_STATE;
  }
}

export function saveAppState(state: AppState) {
  try {
    localStorage.setItem(KEY, JSON.stringify(state));
  } catch {
    // ignore storage limits
  }
}
