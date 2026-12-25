import { GAME_MAPS, GAME_SKINS, GameMapItem, GameSkinItem } from '../game/catalog';
import {
  createResumableUploadSession,
  DRIVE_CHUNK_SIZE,
  DriveFileItem,
} from './googleDrive';

export const HD_CACHE_FILENAME = 'DRAVEN_Cache_HD_1.4GB.zip';
export const SKIN_TEX_SIZE = 2048;
export const SKIN_BMP_BYTES = 54 + SKIN_TEX_SIZE * SKIN_TEX_SIZE * 3; // 12,582,966 B
export const MAP_TEX_SIZE = 1024;
export const MAP_BMP_BYTES = 54 + MAP_TEX_SIZE * MAP_TEX_SIZE * 3; // 3,145,782 B
export const HD_WAV_SAMPLE_RATE = 48000;
export const HD_WAV_DURATION_SEC = 8;
export const HD_WAV_DATA_BYTES = HD_WAV_SAMPLE_RATE * HD_WAV_DURATION_SEC * 4; // 1,536,000 B
export const HD_WAV_FILE_BYTES = 44 + HD_WAV_DATA_BYTES; // 1,536,044 B

export interface AudioSpec {
  id: string;
  title: string;
  kind: 'wind' | 'reactor' | 'foundry' | 'snow' | 'rain' | 'citadel' | 'rifles' | 'sniper' | 'reload' | 'knife' | 'steps' | 'horn';
}

export interface HdProgress {
  phase: 'init' | 'generating' | 'uploading' | 'writing' | 'finalizing' | 'done';
  currentEntry: string;
  entryIndex: number;
  totalEntries: number;
  bytesDone: number;
  totalBytes: number;
  speedBytesPerSec: number;
  etaSeconds: number | null;
}

export const HD_AUDIOS: AudioSpec[] = [
  { id: 'amb_sandstone_wind', title: 'Ambient: Sandstone Wind 48kHz', kind: 'wind' },
  { id: 'amb_reactor_hum', title: 'Ambient: Reactor Zone 9 Hum 48kHz', kind: 'reactor' },
  { id: 'amb_foundry_forge', title: 'Ambient: Foundry Machinery 48kHz', kind: 'foundry' },
  { id: 'amb_frost_blizzard', title: 'Ambient: Frost Blizzard 48kHz', kind: 'snow' },
  { id: 'amb_sakura_rain', title: 'Ambient: Sakura Evening Rain 48kHz', kind: 'rain' },
  { id: 'amb_citadel_drone', title: 'Ambient: Citadel Wind Drone 48kHz', kind: 'citadel' },
  { id: 'sfx_rifle_burst_pack', title: 'SFX: AKR-12 / M4A1-S Burst Loop', kind: 'rifles' },
  { id: 'sfx_sniper_awm_pack', title: 'SFX: AWM Shot + Bolt Echo', kind: 'sniper' },
  { id: 'sfx_tactical_reloads', title: 'SFX: Mag Out / Mag In / Bolt', kind: 'reload' },
  { id: 'sfx_knife_inspect', title: 'SFX: Karambit Draw / Slash / Spin', kind: 'knife' },
  { id: 'sfx_footsteps_surfaces', title: 'SFX: Footsteps Sand / Concrete / Metal', kind: 'steps' },
  { id: 'sfx_match_signals', title: 'SFX: Bomb Beep / Round Start Horn', kind: 'horn' },
];

// ---- Fast CRC-32 (IEEE 802.3) ----
const CRC32_TABLE = new Uint32Array(256);
for (let i = 0; i < 256; i++) {
  let c = i;
  for (let k = 0; k < 8; k++) {
    c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
  }
  CRC32_TABLE[i] = c >>> 0;
}

export function crc32Update(crc: number, data: Uint8Array, start = 0, len = data.length - start): number {
  let c = crc >>> 0;
  const end = start + len;
  for (let i = start; i < end; i++) {
    c = CRC32_TABLE[(c ^ data[i]) & 0xFF] ^ (c >>> 8);
  }
  return c >>> 0;
}

function crc32Finish(crc: number): number {
  return (crc ^ 0xFFFFFFFF) >>> 0;
}

function hex8(n: number): string {
  return (n >>> 0).toString(16).padStart(8, '0');
}

// ---- Precomputed trig LUT ----
const SIN_LUT_SIZE = 1024;
const SIN_LUT = new Float32Array(SIN_LUT_SIZE);
for (let i = 0; i < SIN_LUT_SIZE; i++) {
  SIN_LUT[i] = Math.sin((i / SIN_LUT_SIZE) * Math.PI * 2);
}
function fastSin(turns: number): number {
  const idx = ((Math.floor(turns * SIN_LUT_SIZE) % SIN_LUT_SIZE) + SIN_LUT_SIZE) % SIN_LUT_SIZE;
  return SIN_LUT[idx];
}

function hashInt(x: number, y: number, seed: number): number {
  let h = (Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(seed, 1442695041)) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177) | 0;
  return ((h ^ (h >>> 16)) >>> 0) & 0xFFFF;
}

function buildNoiseGrid256(seed: number): Float32Array {
  const grid = new Float32Array(256 * 256);
  const coarse = new Float32Array(17 * 17);
  for (let cy = 0; cy < 16; cy++) {
    for (let cx = 0; cx < 16; cx++) {
      coarse[cy * 17 + cx] = hashInt(cx, cy, seed) / 65535;
    }
    coarse[cy * 17 + 16] = coarse[cy * 17];
  }
  for (let cx = 0; cx < 17; cx++) {
    coarse[16 * 17 + cx] = coarse[cx];
  }
  for (let y = 0; y < 256; y++) {
    const gy = (y / 256) * 16;
    const y0 = Math.floor(gy);
    let fy = gy - y0;
    fy = fy * fy * (3 - 2 * fy);
    const row0 = y0 * 17;
    const row1 = (y0 + 1) * 17;
    for (let x = 0; x < 256; x++) {
      const gx = (x / 256) * 16;
      const x0 = Math.floor(gx);
      let fx = gx - x0;
      fx = fx * fx * (3 - 2 * fx);
      const a = coarse[row0 + x0];
      const b = coarse[row0 + x0 + 1];
      const c = coarse[row1 + x0];
      const d = coarse[row1 + x0 + 1];
      grid[y * 256 + x] = a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }
  }
  return grid;
}

function buildBmpHeader(width: number, height: number): Uint8Array {
  const rowBytes = width * 3;
  const pixelBytes = rowBytes * height;
  const fileSize = 54 + pixelBytes;
  const h = new Uint8Array(54);
  const dv = new DataView(h.buffer);
  h[0] = 0x42; // 'B'
  h[1] = 0x4D; // 'M'
  dv.setUint32(2, fileSize, true);
  dv.setUint32(6, 0, true);
  dv.setUint32(10, 54, true);
  dv.setUint32(14, 40, true);
  dv.setInt32(18, width, true);
  dv.setInt32(22, height, true);
  dv.setUint16(26, 1, true);
  dv.setUint16(28, 24, true);
  dv.setUint32(30, 0, true);
  dv.setUint32(34, pixelBytes, true);
  dv.setInt32(38, 2835, true);
  dv.setInt32(42, 2835, true);
  return h;
}

const SKIN_BMP_HEADER = buildBmpHeader(SKIN_TEX_SIZE, SKIN_TEX_SIZE);
const MAP_BMP_HEADER = buildBmpHeader(MAP_TEX_SIZE, MAP_TEX_SIZE);

function buildWavHeader(sampleRate: number, dataBytes: number): Uint8Array {
  const h = new Uint8Array(44);
  const dv = new DataView(h.buffer);
  h[0] = 0x52; h[1] = 0x49; h[2] = 0x46; h[3] = 0x46;
  dv.setUint32(4, 36 + dataBytes, true);
  h[8] = 0x57; h[9] = 0x41; h[10] = 0x56; h[11] = 0x45;
  h[12] = 0x66; h[13] = 0x6D; h[14] = 0x74; h[15] = 0x20;
  dv.setUint32(16, 16, true);
  dv.setUint16(20, 1, true);
  dv.setUint16(22, 2, true);
  dv.setUint32(24, sampleRate, true);
  dv.setUint32(28, sampleRate * 4, true);
  dv.setUint16(32, 4, true);
  dv.setUint16(34, 16, true);
  h[36] = 0x64; h[37] = 0x61; h[38] = 0x74; h[39] = 0x61;
  dv.setUint32(40, dataBytes, true);
  return h;
}

const SHARED_WAV_HEADER = buildWavHeader(HD_WAV_SAMPLE_RATE, HD_WAV_DATA_BYTES);

async function streamProceduralBmp(
  size: number,
  header: Uint8Array,
  patternId: number,
  colorA: number,
  colorB: number,
  accentHex: number,
  seed: number,
  write: (bytes: Uint8Array) => Promise<void>,
): Promise<number> {
  let crc = 0xFFFFFFFF;
  crc = crc32Update(crc, header);
  await write(header);

  const p = ((patternId % 8) + 8) % 8;
  const rA = (colorA >>> 16) & 0xFF;
  const gA = (colorA >>> 8) & 0xFF;
  const bA = colorA & 0xFF;
  const rB = (colorB >>> 16) & 0xFF;
  const gB = (colorB >>> 8) & 0xFF;
  const bB = colorB & 0xFF;
  const rC = (accentHex >>> 16) & 0xFF;
  const gC = (accentHex >>> 8) & 0xFF;
  const bC = accentHex & 0xFF;
  const dr = rA - rB;
  const dg = gA - gB;
  const db = bA - bB;

  const noise = buildNoiseGrid256(seed);
  const rowsPerBatch = size >= 2048 ? 128 : 128;
  const rowWidth = size * 3;
  const batchBuf = new Uint8Array(rowsPerBatch * rowWidth);
  const invSize = 1 / size;
  const shiftNoise = size >= 2048 ? 3 : 2;
  let rngState = (seed ^ 0x9E3779B9) >>> 0;

  for (let yStart = 0; yStart < size; yStart += rowsPerBatch) {
    let outIdx = 0;
    for (let dy = 0; dy < rowsPerBatch; dy++) {
      const y = yStart + dy;
      const v = y * invSize;
      const nyRow = ((y >> shiftNoise) & 255) << 8;
      const edgeDist = Math.abs(v - 0.5) * 2;
      const wear = 1 - 0.14 * edgeDist * edgeDist * edgeDist;

      for (let x = 0; x < size; x++) {
        const u = x * invSize;
        const n = noise[nyRow + ((x >> shiftNoise) & 255)];
        let t = 0.5;
        let gloss = 1;
        let accentMix = 0;

        if (p === 0) {
          const wave = fastSin(u * 13 + v * 6 + n * 2.25);
          t = 0.5 + 0.5 * wave;
          gloss = 0.90 + 0.22 * (wave < 0 ? -wave : wave);
        } else if (p === 1) {
          const cellX = x >> 3;
          const cellY = y >> 3;
          const diag = (cellX + cellY) & 1;
          const fx = (x & 7) * 0.125;
          const fy = (y & 7) * 0.125;
          t = diag ? (0.18 + 0.68 * fastSin(fx * 0.5)) : (0.10 + 0.48 * fastSin(fy * 0.5));
          gloss = diag ? 1.14 : 0.85;
        } else if (p === 2) {
          const stripe = fastSin(u * 7 + n * 2.5 - v * 3);
          t = stripe > 0.16 ? 0.92 : (stripe > -0.1 ? 0.52 : 0.08);
          gloss = stripe > 0.16 ? 1.12 : 0.93;
        } else if (p === 3) {
          const diag = u * 0.65 + v * 0.55;
          t = 0.5 + 0.5 * fastSin(diag * 1.1 + (seed % 7) * 0.15);
          const s = fastSin((u - v) * 0.5);
          gloss = 1 + (s > 0 ? s * s * s * s * 0.26 : 0);
        } else if (p === 4) {
          const q1 = hashInt(x >> 5, y >> 5, seed) / 65535;
          const q2 = hashInt(x >> 4, y >> 4, seed + 91) / 65535;
          const mix = q1 * 0.65 + q2 * 0.35;
          t = mix > 0.54 ? 0.86 : (q1 > 0.32 ? 0.46 : 0.11);
          gloss = 0.92 + 0.06 * n;
        } else if (p === 5) {
          const gx = x & 63;
          const gy = y & 63;
          const trace = gx === 8 || gy === 32 || (gx > 32 && Math.abs(gx - gy) <= 2);
          const node = Math.abs(gx - 8) <= 4 && Math.abs(gy - 32) <= 4;
          t = node ? 1 : (trace ? 0.80 : 0.08 + 0.14 * n);
          gloss = trace || node ? 1.24 : 0.88;
        } else if (p === 6) {
          const w = fastSin(u * 3 + n * 2.1);
          const vein = 1 - (w < 0 ? -w : w);
          t = vein > 0.90 ? 1 : (0.12 + 0.36 * n);
          gloss = vein > 0.90 ? 1.30 : 0.95;
        } else {
          // Architectural stone / hex block tiling for maps & armored skins
          const isBrick = size === MAP_TEX_SIZE;
          if (isBrick) {
            const bx = (x + ((y >> 6) & 1) * 64) & 127;
            const by = y & 63;
            const mortar = bx < 3 || by < 3;
            const trim = y > size - 48 || y < 48;
            if (trim) accentMix = 0.65;
            t = mortar ? 0.08 : (0.45 + 0.48 * n);
            gloss = mortar ? 0.78 : (0.94 + 0.12 * (hashInt(x >> 7, y >> 6, seed) / 65535));
          } else {
            const sy = v * 32;
            const row = Math.floor(sy);
            const sx = u * 32 + ((row & 1) ? 0.5 : 0);
            const fx = sx - Math.floor(sx) - 0.5;
            const fy = sy - row - 0.5;
            const afx = fx < 0 ? -fx : fx;
            const afy = fy < 0 ? -fy : fy;
            const d = afx > afx * 0.5 + afy * 0.866 ? afx : afx * 0.5 + afy * 0.866;
            t = d > 0.42 ? 0.92 : (0.20 + 0.40 * n);
            gloss = d > 0.42 ? 1.18 : 0.94;
          }
        }

        rngState ^= rngState << 13;
        rngState ^= rngState >>> 17;
        rngState ^= rngState << 5;
        const micro = ((rngState & 0xF) - 7.5) * 0.7;

        const gWear = gloss * wear;
        let rr = (rB + dr * t);
        let gg = (gB + dg * t);
        let bb = (bB + db * t);
        if (accentMix > 0) {
          rr = rr * (1 - accentMix) + rC * accentMix;
          gg = gg * (1 - accentMix) + gC * accentMix;
          bb = bb * (1 - accentMix) + bC * accentMix;
        }
        rr = rr * gWear + micro;
        gg = gg * gWear + micro;
        bb = bb * gWear + micro;

        if (rr < 0) rr = 0; else if (rr > 255) rr = 255;
        if (gg < 0) gg = 0; else if (gg > 255) gg = 255;
        if (bb < 0) bb = 0; else if (bb > 255) bb = 255;

        batchBuf[outIdx++] = bb;
        batchBuf[outIdx++] = gg;
        batchBuf[outIdx++] = rr;
      }
    }
    crc = crc32Update(crc, batchBuf);
    await write(batchBuf);
  }
  return crc32Finish(crc);
}

async function streamWav48k(
  spec: AudioSpec,
  seed: number,
  write: (bytes: Uint8Array) => Promise<void>,
): Promise<number> {
  let crc = 0xFFFFFFFF;
  crc = crc32Update(crc, SHARED_WAV_HEADER);
  await write(SHARED_WAV_HEADER);

  const totalSamples = HD_WAV_SAMPLE_RATE * HD_WAV_DURATION_SEC;
  const chunkSamples = 24000;
  const buf = new Uint8Array(chunkSamples * 4);
  const dv = new DataView(buf.buffer);

  let rng = (seed * 1664525 + 1013904223) >>> 0;
  let lpL = 0;
  let lpR = 0;
  let phaseA = 0;
  let phaseB = 0;
  const nextRand = () => {
    rng = (Math.imul(rng, 1664525) + 1013904223) >>> 0;
    return (rng / 0xFFFFFFFF) * 2 - 1;
  };

  for (let s0 = 0; s0 < totalSamples; s0 += chunkSamples) {
    for (let i = 0; i < chunkSamples; i++) {
      const t = (s0 + i) / HD_WAV_SAMPLE_RATE;
      const nL = nextRand();
      const nR = nextRand();
      let l = 0;
      let r = 0;

      switch (spec.kind) {
        case 'wind':
        case 'snow': {
          const alpha = spec.kind === 'snow' ? 0.035 : 0.015;
          const gust = 0.45 + 0.35 * fastSin(t * 0.25) + 0.2 * fastSin(t * 0.62);
          lpL += (nL - lpL) * alpha;
          lpR += (nR - lpR) * alpha;
          l = lpL * gust * 0.85;
          r = lpR * gust * 0.85;
          break;
        }
        case 'reactor':
        case 'citadel': {
          const base = spec.kind === 'reactor' ? 58 : 44;
          phaseA += base / HD_WAV_SAMPLE_RATE;
          phaseB += (base * 1.503) / HD_WAV_SAMPLE_RATE;
          const pulse = 0.7 + 0.3 * fastSin(t * 0.5);
          lpL += (nL - lpL) * 0.012;
          lpR += (nR - lpR) * 0.012;
          l = (fastSin(phaseA) * 0.28 + fastSin(phaseB) * 0.14 + lpL * 0.35) * pulse;
          r = (fastSin(phaseA + 0.08) * 0.28 + fastSin(phaseB - 0.05) * 0.14 + lpR * 0.35) * pulse;
          break;
        }
        case 'foundry': {
          phaseA += 72 / HD_WAV_SAMPLE_RATE;
          const clankT = t % 2.0;
          const clank = clankT < 0.35 ? Math.exp(-clankT * 11) * fastSin(clankT * 420) * 0.45 : 0;
          lpL += (nL - lpL) * 0.04;
          lpR += (nR - lpR) * 0.04;
          l = lpL * 0.42 + fastSin(phaseA) * 0.16 + clank;
          r = lpR * 0.42 + fastSin(phaseA + 0.1) * 0.16 + clank * 0.85;
          break;
        }
        case 'rain': {
          const dropT = (t * 4.7) % 1;
          const drop = dropT < 0.03 ? Math.exp(-dropT * 90) * 0.15 : 0;
          lpL += (nL - lpL) * 0.12;
          lpR += (nR - lpR) * 0.12;
          l = lpL * 0.35 + drop * (nL > 0 ? 1 : 0.4);
          r = lpR * 0.35 + drop * (nR > 0 ? 1 : 0.4);
          break;
        }
        case 'rifles': {
          const shotT = t % 0.65;
          const env = shotT < 0.18 ? Math.exp(-shotT * 28) : 0;
          const snap = shotT < 0.04 ? Math.exp(-shotT * 110) * fastSin(shotT * 190) : 0;
          l = (nL * 0.72 + snap * 0.55) * env;
          r = (nR * 0.68 + snap * 0.52) * env;
          break;
        }
        case 'sniper': {
          const shotT = t % 2.66;
          const boom = shotT < 0.8 ? Math.exp(-shotT * 6.5) : 0;
          const crack = shotT < 0.05 ? Math.exp(-shotT * 80) * fastSin(shotT * 115) : 0;
          const boltT = shotT - 1.25;
          const bolt = boltT > 0 && boltT < 0.16 ? Math.exp(-boltT * 35) * fastSin(boltT * 1850) * 0.25 : 0;
          lpL += (nL - lpL) * 0.09;
          lpR += (nR - lpR) * 0.09;
          l = (lpL * 0.9 + crack * 0.7) * boom + bolt;
          r = (lpR * 0.88 + crack * 0.65) * boom + bolt * 0.9;
          break;
        }
        case 'reload': {
          const stepT = t % 2.0;
          const magOut = stepT > 0.2 && stepT < 0.32 ? Math.exp(-(stepT - 0.2) * 40) * fastSin((stepT - 0.2) * 900) * 0.5 : 0;
          const magIn = stepT > 0.95 && stepT < 1.1 ? Math.exp(-(stepT - 0.95) * 45) * fastSin((stepT - 0.95) * 1400) * 0.55 : 0;
          const rack = stepT > 1.5 && stepT < 1.66 ? Math.exp(-(stepT - 1.5) * 32) * (nL * 0.35 + fastSin((stepT - 1.5) * 2100) * 0.3) : 0;
          l = magOut + magIn + rack;
          r = (magOut + magIn + rack) * 0.92;
          break;
        }
        case 'knife': {
          const st = t % 1.33;
          const swoosh = st < 0.22 ? Math.sin((st / 0.22) * Math.PI) * 0.38 : 0;
          const ring = st > 0.06 && st < 0.5 ? Math.exp(-(st - 0.06) * 14) * fastSin((st - 0.06) * 2900) * 0.2 : 0;
          l = nL * swoosh + ring;
          r = nR * swoosh * 0.85 + ring * 0.95;
          break;
        }
        case 'steps': {
          const st = t % 0.42;
          const env = st < 0.09 ? Math.exp(-st * 48) : 0;
          const pan = Math.floor(t / 0.42) & 1;
          const val = (nL * 0.45 + fastSin(st * 130) * 0.3) * env;
          l = val * (pan ? 0.65 : 1);
          r = val * (pan ? 1 : 0.65);
          break;
        }
        case 'horn': {
          const bt = t % 1.0;
          const beep = bt < 0.14 ? Math.exp(-bt * 12) * fastSin(bt * 2400) * 0.38 : 0;
          const horn = t > 4.0 && t < 5.5 ? Math.sin(((t - 4) / 1.5) * Math.PI) * (fastSin(t * 220) * 0.25 + fastSin(t * 330) * 0.18) : 0;
          l = beep + horn;
          r = beep + horn;
          break;
        }
      }

      dv.setInt16(i * 4, Math.max(-32767, Math.min(32767, Math.round(l * 24000))), true);
      dv.setInt16(i * 4 + 2, Math.max(-32767, Math.min(32767, Math.round(r * 24000))), true);
    }
    crc = crc32Update(crc, buf);
    await write(buf);
  }
  return crc32Finish(crc);
}

// ---- ZIP Writer (STORE method 0, standard 32-bit ZIP, UTF-8) ----
interface ZipEntryRecord {
  pathBytes: Uint8Array;
  size: number;
  crc32: number;
  localOffset: number;
}

const textEncoder = new TextEncoder();
const DOS_TIME = 0x6000;
const DOS_DATE = 0x5D99;

function makeLocalHeader(pathBytes: Uint8Array, size: number, crc: number): Uint8Array {
  const buf = new Uint8Array(30 + pathBytes.length);
  const dv = new DataView(buf.buffer);
  dv.setUint32(0, 0x04034B50, true);
  dv.setUint16(4, 20, true);
  dv.setUint16(6, 0x0800, true);
  dv.setUint16(8, 0, true);
  dv.setUint16(10, DOS_TIME, true);
  dv.setUint16(12, DOS_DATE, true);
  dv.setUint32(14, crc >>> 0, true);
  dv.setUint32(18, size >>> 0, true);
  dv.setUint32(22, size >>> 0, true);
  dv.setUint16(26, pathBytes.length, true);
  dv.setUint16(28, 0, true);
  buf.set(pathBytes, 30);
  return buf;
}

function makeCentralHeader(rec: ZipEntryRecord): Uint8Array {
  const buf = new Uint8Array(46 + rec.pathBytes.length);
  const dv = new DataView(buf.buffer);
  dv.setUint32(0, 0x02014B50, true);
  dv.setUint16(4, 20, true);
  dv.setUint16(6, 20, true);
  dv.setUint16(8, 0x0800, true);
  dv.setUint16(10, 0, true);
  dv.setUint16(12, DOS_TIME, true);
  dv.setUint16(14, DOS_DATE, true);
  dv.setUint32(16, rec.crc32 >>> 0, true);
  dv.setUint32(20, rec.size >>> 0, true);
  dv.setUint32(24, rec.size >>> 0, true);
  dv.setUint16(28, rec.pathBytes.length, true);
  dv.setUint32(42, rec.localOffset >>> 0, true);
  buf.set(rec.pathBytes, 46);
  return buf;
}

function makeEndOfCentralDir(entryCount: number, cdSize: number, cdOffset: number): Uint8Array {
  const buf = new Uint8Array(22);
  const dv = new DataView(buf.buffer);
  dv.setUint32(0, 0x06054B50, true);
  dv.setUint16(8, entryCount, true);
  dv.setUint16(10, entryCount, true);
  dv.setUint32(12, cdSize >>> 0, true);
  dv.setUint32(16, cdOffset >>> 0, true);
  return buf;
}

interface PlannedEntry {
  path: string;
  size: number;
  kind: 'skin' | 'map' | 'audio';
  skin?: GameSkinItem;
  map?: GameMapItem;
  audio?: AudioSpec;
  seed: number;
}

export function getHdPackPlan(): PlannedEntry[] {
  const plan: PlannedEntry[] = [];
  // All 110 real skins (2048x2048 PBR)
  GAME_SKINS.forEach((skin, i) => {
    plan.push({
      path: `textures/skins_2k/${skin.id}.bmp`,
      size: SKIN_BMP_BYTES,
      kind: 'skin',
      skin,
      seed: 1000 + i * 37,
    });
  });
  // All 48 real maps (1024x1024 PBR architectural surface textures per map ID)
  GAME_MAPS.forEach((map, i) => {
    plan.push({
      path: `textures/maps_hd/${map.id}.bmp`,
      size: MAP_BMP_BYTES,
      kind: 'map',
      map,
      seed: 5000 + i * 53,
    });
  });
  // 12 real 48 kHz stereo PCM WAV audio loops
  HD_AUDIOS.forEach((audio, i) => {
    plan.push({
      path: `audio_hd/${audio.id}.wav`,
      size: HD_WAV_FILE_BYTES,
      kind: 'audio',
      audio,
      seed: 9000 + i * 71,
    });
  });
  return plan;
}

function formatManifestJson(plan: PlannedEntry[], crcs: number[]): string {
  const lines = plan.map((e, i) => {
    const c = hex8(crcs[i] ?? 0);
    const sz = String(e.size).padStart(9, ' ');
    return `    {"path":"${e.path}","bytes":${sz},"crc32":"${c}"}`;
  });
  return (
    `{\n` +
    `  "game": "DRAVEN",\n` +
    `  "pack": "HD_FULL_48MAPS_110SKINS",\n` +
    `  "version": "3.1.0",\n` +
    `  "skinsCount": ${GAME_SKINS.length},\n` +
    `  "mapsCount": ${GAME_MAPS.length},\n` +
    `  "audioCount": ${HD_AUDIOS.length},\n` +
    `  "filesCount": ${String(plan.length).padStart(3, ' ')},\n` +
    `  "files": [\n` +
    lines.join(',\n') +
    `\n  ]\n` +
    `}\n`
  );
}

const MANIFEST_PATH = 'cache_manifest_hd.json';

export function getHdPackExactZipSize(): {
  totalBytes: number;
  fileCount: number;
  skinCount: number;
  mapCount: number;
  audioCount: number;
} {
  const plan = getHdPackPlan();
  const manifestBytes = textEncoder.encode(formatManifestJson(plan, new Array(plan.length).fill(0))).byteLength;

  let total = 0;
  for (const e of plan) {
    const pLen = textEncoder.encode(e.path).byteLength;
    total += 30 + pLen + e.size + 46 + pLen;
  }
  const mLen = textEncoder.encode(MANIFEST_PATH).byteLength;
  total += 30 + mLen + manifestBytes + 46 + mLen + 22;

  return {
    totalBytes: total,
    fileCount: plan.length + 1,
    skinCount: GAME_SKINS.length,
    mapCount: GAME_MAPS.length,
    audioCount: HD_AUDIOS.length,
  };
}

async function generateHdZipStream(
  sink: { write: (bytes: Uint8Array) => Promise<void>; close: () => Promise<void> },
  onProgress: (p: HdProgress) => void,
  signal?: AbortSignal,
): Promise<number> {
  const plan = getHdPackPlan();
  const { totalBytes } = getHdPackExactZipSize();
  const records: ZipEntryRecord[] = [];
  const crcs: number[] = [];

  let offset = 0;
  const startedAt = Date.now();
  let singleFileBytes = 0;
  const stagingBuf = new Uint8Array(SKIN_BMP_BYTES);

  const report = (phase: HdProgress['phase'], currentEntry: string, entryIndex: number) => {
    const elapsedSec = Math.max(0.25, (Date.now() - startedAt) / 1000);
    const speed = offset / elapsedSec;
    const rem = Math.max(0, totalBytes - offset);
    onProgress({
      phase,
      currentEntry,
      entryIndex,
      totalEntries: plan.length + 1,
      bytesDone: offset,
      totalBytes,
      speedBytesPerSec: speed,
      etaSeconds: speed > 1024 ? Math.ceil(rem / speed) : null,
    });
  };

  for (let i = 0; i < plan.length; i++) {
    if (signal?.aborted) throw new DOMException('Генерация отменена пользователем.', 'AbortError');
    const item = plan[i];
    report('generating', item.path, i + 1);

    singleFileBytes = 0;
    const collect = async (chunk: Uint8Array) => {
      stagingBuf.set(chunk, singleFileBytes);
      singleFileBytes += chunk.byteLength;
    };

    let entryCrc = 0;
    if (item.kind === 'skin' && item.skin) {
      entryCrc = await streamProceduralBmp(
        SKIN_TEX_SIZE,
        SKIN_BMP_HEADER,
        item.skin.pattern,
        item.skin.colorA,
        item.skin.colorB,
        item.skin.colorA,
        item.seed,
        collect,
      );
    } else if (item.kind === 'map' && item.map) {
      entryCrc = await streamProceduralBmp(
        MAP_TEX_SIZE,
        MAP_BMP_HEADER,
        7, // architectural brick/tile + crate accent band
        item.map.floorHex,
        item.map.wallHex,
        item.map.crateHex,
        item.seed,
        collect,
      );
    } else if (item.kind === 'audio' && item.audio) {
      entryCrc = await streamWav48k(item.audio, item.seed, collect);
    }

    if (singleFileBytes !== item.size) {
      throw new Error(`Несовпадение размера ${item.path}: ${singleFileBytes} != ${item.size}`);
    }

    const pathBytes = textEncoder.encode(item.path);
    const localHeader = makeLocalHeader(pathBytes, item.size, entryCrc);
    const localOffset = offset;
    await sink.write(localHeader);
    offset += localHeader.byteLength;

    const sliceSize = 1024 * 1024;
    for (let pos = 0; pos < item.size; pos += sliceSize) {
      if (signal?.aborted) throw new DOMException('Операция отменена пользователем.', 'AbortError');
      const end = Math.min(pos + sliceSize, item.size);
      await sink.write(stagingBuf.subarray(pos, end));
      offset += end - pos;
    }

    records.push({ pathBytes, size: item.size, crc32: entryCrc, localOffset });
    crcs.push(entryCrc);
    report('generating', item.path, i + 1);
    await new Promise((r) => setTimeout(r, 0));
  }

  const manifestBytes = textEncoder.encode(formatManifestJson(plan, crcs));
  const manifestCrc = crc32Finish(crc32Update(0xFFFFFFFF, manifestBytes));
  const mPathBytes = textEncoder.encode(MANIFEST_PATH);
  const mLocalHeader = makeLocalHeader(mPathBytes, manifestBytes.byteLength, manifestCrc);
  const mOffset = offset;
  await sink.write(mLocalHeader);
  offset += mLocalHeader.byteLength;
  await sink.write(manifestBytes);
  offset += manifestBytes.byteLength;
  records.push({ pathBytes: mPathBytes, size: manifestBytes.byteLength, crc32: manifestCrc, localOffset: mOffset });

  report('finalizing', 'Central Directory', plan.length + 1);
  const cdOffset = offset;
  let cdSize = 0;
  for (const rec of records) {
    const ch = makeCentralHeader(rec);
    await sink.write(ch);
    cdSize += ch.byteLength;
    offset += ch.byteLength;
  }
  const eocd = makeEndOfCentralDir(records.length, cdSize, cdOffset);
  await sink.write(eocd);
  offset += eocd.byteLength;

  if (offset !== totalBytes) {
    throw new Error(`Ошибка размера ZIP: ${offset} != ${totalBytes}`);
  }
  await sink.close();
  return offset;
}

export async function generateAndUploadHdCacheToDrive(
  accessToken: string,
  onProgress: (p: HdProgress) => void,
  signal?: AbortSignal,
): Promise<DriveFileItem> {
  const { totalBytes, fileCount } = getHdPackExactZipSize();
  onProgress({
    phase: 'init',
    currentEntry: 'Создание сессии Google Drive…',
    entryIndex: 0,
    totalEntries: fileCount,
    bytesDone: 0,
    totalBytes,
    speedBytesPerSec: 0,
    etaSeconds: null,
  });

  const session = await createResumableUploadSession(
    accessToken,
    HD_CACHE_FILENAME,
    'application/zip',
    totalBytes,
    'DRAVEN HD game cache (48 maps + 110 skins + 12 stereo WAV 48kHz)',
  );

  const chunkBuf = new Uint8Array(DRIVE_CHUNK_SIZE);
  let fill = 0;
  let uploadedBase = 0;
  let finalDriveFile: DriveFileItem | null = null;
  let lastProgress: HdProgress = {
    phase: 'uploading',
    currentEntry: '',
    entryIndex: 0,
    totalEntries: fileCount,
    bytesDone: 0,
    totalBytes,
    speedBytesPerSec: 0,
    etaSeconds: null,
  };
  const startedAt = Date.now();

  const flushChunk = async (isFinal: boolean) => {
    if (fill === 0) return;
    const toSend = fill === chunkBuf.byteLength ? chunkBuf : chunkBuf.subarray(0, fill);
    const res = await session.sendChunk(
      toSend,
      isFinal,
      (loadedInChunk) => {
        const done = Math.min(totalBytes, uploadedBase + loadedInChunk);
        const elapsed = Math.max(0.25, (Date.now() - startedAt) / 1000);
        const speed = done / elapsed;
        onProgress({
          ...lastProgress,
          phase: isFinal ? 'finalizing' : 'uploading',
          bytesDone: done,
          speedBytesPerSec: speed,
          etaSeconds: speed > 1024 ? Math.ceil((totalBytes - done) / speed) : null,
        });
      },
      signal,
    );
    uploadedBase += fill;
    fill = 0;
    if (res) finalDriveFile = res;
  };

  await generateHdZipStream(
    {
      async write(bytes: Uint8Array) {
        let srcPos = 0;
        while (srcPos < bytes.byteLength) {
          const space = DRIVE_CHUNK_SIZE - fill;
          const take = Math.min(space, bytes.byteLength - srcPos);
          chunkBuf.set(bytes.subarray(srcPos, srcPos + take), fill);
          fill += take;
          srcPos += take;
          if (fill === DRIVE_CHUNK_SIZE) {
            await flushChunk(uploadedBase + fill === totalBytes);
          }
        }
      },
      async close() {
        await flushChunk(true);
      },
    },
    (p) => {
      lastProgress = p;
      onProgress({ ...p, bytesDone: uploadedBase + fill });
    },
    signal,
  );

  if (!finalDriveFile) {
    throw new Error('Google Drive не подтвердил завершение загрузки 1.4 ГБ архива.');
  }
  onProgress({
    phase: 'done',
    currentEntry: HD_CACHE_FILENAME,
    entryIndex: fileCount,
    totalEntries: fileCount,
    bytesDone: totalBytes,
    totalBytes,
    speedBytesPerSec: 0,
    etaSeconds: 0,
  });
  return finalDriveFile;
}

export function isDirectDiskSaveSupported(): boolean {
  return typeof window !== 'undefined' && 'showSaveFilePicker' in window;
}

interface SaveFilePickerWindow {
  showSaveFilePicker: (opts?: {
    suggestedName?: string;
    types?: { description: string; accept: Record<string, string[]> }[];
  }) => Promise<{
    createWritable: () => Promise<{
      write: (data: Uint8Array) => Promise<void>;
      close: () => Promise<void>;
      abort?: () => Promise<void>;
    }>;
  }>;
}

export async function generateAndSaveHdCacheToDisk(
  onProgress: (p: HdProgress) => void,
  signal?: AbortSignal,
): Promise<boolean> {
  if (!isDirectDiskSaveSupported()) {
    throw new Error(
      'Этот браузер не поддерживает прямую запись 1.4 ГБ на диск. Используй «Загрузить 1.4 ГБ в Google Drive» или открой сайт в Chrome/Edge.',
    );
  }
  let handle;
  try {
    handle = await (window as unknown as SaveFilePickerWindow).showSaveFilePicker({
      suggestedName: HD_CACHE_FILENAME,
      types: [{ description: 'ZIP Archive', accept: { 'application/zip': ['.zip'] } }],
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') return false;
    throw err;
  }

  const writable = await handle.createWritable();
  try {
    await generateHdZipStream(
      {
        async write(bytes: Uint8Array) {
          await writable.write(bytes.slice());
        },
        async close() {
          await writable.close();
        },
      },
      (p) => onProgress({ ...p, phase: p.phase === 'finalizing' ? 'finalizing' : 'writing' }),
      signal,
    );
    return true;
  } catch (err) {
    try {
      await writable.abort?.();
    } catch {
      // ignore
    }
    throw err;
  }
}
