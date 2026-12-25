import React, { useEffect, useRef } from 'react';
import { GameSkinItem } from '../game/catalog';

function hashInt(x: number, y: number, seed: number): number {
  let h = (Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(seed, 1442695041)) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177) | 0;
  return ((h ^ (h >>> 16)) >>> 0) & 0xFFFF;
}

function smoothNoise(x: number, y: number, seed: number): number {
  const ix = Math.floor(x);
  const iy = Math.floor(y);
  let fx = x - ix;
  let fy = y - iy;
  fx = fx * fx * (3 - 2 * fx);
  fy = fy * fy * (3 - 2 * fy);
  const a = hashInt(ix, iy, seed) / 65535;
  const b = hashInt(ix + 1, iy, seed) / 65535;
  const c = hashInt(ix, iy + 1, seed) / 65535;
  const d = hashInt(ix + 1, iy + 1, seed) / 65535;
  return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
}

/**
 * Renders the exact same 8 procedural PBR patterns from C++ skins_native.cpp
 * using the real colorA/colorB pair from Models.java.
 */
export function SkinSwatchCanvas({
  skin,
  seed,
  className = '',
}: {
  skin: GameSkinItem;
  seed: number;
  className?: string;
}) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const w = canvas.width;
    const h = canvas.height;
    const img = ctx.createImageData(w, h);
    const data = img.data;

    const rA = (skin.colorA >>> 16) & 0xFF;
    const gA = (skin.colorA >>> 8) & 0xFF;
    const bA = skin.colorA & 0xFF;
    const rB = (skin.colorB >>> 16) & 0xFF;
    const gB = (skin.colorB >>> 8) & 0xFF;
    const bB = skin.colorB & 0xFF;
    const p = ((skin.pattern % 8) + 8) % 8;

    for (let y = 0; y < h; y++) {
      const v = y / h;
      const wear = 1 - 0.16 * Math.pow(Math.abs(v - 0.5) * 2, 3);
      for (let x = 0; x < w; x++) {
        const u = x / w;
        let t = 0.5;
        let gloss = 1;

        if (p === 0) {
          const n = smoothNoise(u * 8, v * 8, seed) * 2.2;
          const wave = Math.sin((u * 18 + v * 9 + n * 3.8) * Math.PI);
          t = 0.5 + 0.5 * wave;
          gloss = 0.92 + 0.22 * Math.abs(wave);
        } else if (p === 1) {
          const diag = ((x >> 2) + (y >> 2)) & 1;
          t = diag ? (0.2 + 0.65 * Math.sin(((x & 3) / 4) * Math.PI)) : (0.1 + 0.45 * Math.sin(((y & 3) / 4) * Math.PI));
          gloss = diag ? 1.15 : 0.84;
        } else if (p === 2) {
          const n = smoothNoise(u * 6, v * 8, seed);
          const s = Math.sin((u * 11 + n * 4.2 - v * 5) * Math.PI);
          t = s > 0.15 ? 0.94 : (s > -0.1 ? 0.52 : 0.08);
          gloss = s > 0.15 ? 1.12 : 0.92;
        } else if (p === 3) {
          const diag = u * 0.65 + v * 0.55;
          t = 0.5 + 0.5 * Math.sin((diag * 2.1 + (seed % 7) * 0.3) * Math.PI);
          gloss = 1 + Math.pow(Math.max(0, Math.sin((u - v) * Math.PI)), 4) * 0.28;
        } else if (p === 4) {
          const q1 = hashInt(Math.floor(u * 10), Math.floor(v * 6), seed) / 65535;
          const q2 = hashInt(Math.floor(u * 20), Math.floor(v * 12), seed + 91) / 65535;
          t = (q1 * 0.65 + q2 * 0.35) > 0.52 ? 0.85 : (q1 > 0.3 ? 0.45 : 0.1);
        } else if (p === 5) {
          const gx = x & 15;
          const gy = y & 15;
          const trace = gx === 3 || gy === 8 || (gx > 8 && Math.abs(gx - gy) <= 1);
          const node = Math.abs(gx - 3) <= 1 && Math.abs(gy - 8) <= 1;
          t = node ? 1 : (trace ? 0.8 : 0.08 + 0.14 * smoothNoise(u * 8, v * 8, seed));
          gloss = trace || node ? 1.28 : 0.88;
        } else if (p === 6) {
          const n1 = smoothNoise(u * 5, v * 5, seed);
          const vein = 1 - Math.abs(Math.sin((u * 6 + n1 * 4) * Math.PI));
          t = vein > 0.88 ? 1 : (0.12 + 0.35 * n1);
          gloss = vein > 0.88 ? 1.32 : 0.94;
        } else {
          const sy = v * 9;
          const row = Math.floor(sy);
          const sx = u * 16 + ((row & 1) ? 0.5 : 0);
          const fx = sx - Math.floor(sx) - 0.5;
          const fy = sy - row - 0.5;
          const d = Math.max(Math.abs(fx), Math.abs(fx) * 0.5 + Math.abs(fy) * 0.866);
          t = d > 0.42 ? 0.92 : (0.2 + 0.4 * smoothNoise(u * 8, v * 8, seed));
          gloss = d > 0.42 ? 1.2 : 0.92;
        }

        const idx = (y * w + x) * 4;
        const gW = gloss * wear;
        data[idx] = Math.min(255, Math.max(0, (rB + (rA - rB) * t) * gW));
        data[idx + 1] = Math.min(255, Math.max(0, (gB + (gA - gB) * t) * gW));
        data[idx + 2] = Math.min(255, Math.max(0, (bB + (bA - bB) * t) * gW));
        data[idx + 3] = 255;
      }
    }

    ctx.putImageData(img, 0, 0);
  }, [skin.colorA, skin.colorB, skin.pattern, seed]);

  return (
    <canvas
      ref={canvasRef}
      width={160}
      height={84}
      className={className}
      aria-label={`${skin.weapon} ${skin.name}`}
    />
  );
}
