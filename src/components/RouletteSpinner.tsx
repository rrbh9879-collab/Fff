import React, { useEffect, useRef, useState } from 'react';
import { CaseDef, RARITIES, SkinDef, SKINS, rollSkin } from '../game/data';
import { playTick } from '../game/sound';
import { WeaponSvg } from './WeaponSvg';

interface RouletteSpinnerProps {
  selectedCase: CaseDef;
  spinRequestId: number;
  winner: SkinDef | null;
  onSpinComplete: (winner: SkinDef) => void;
}

const CARD_W = 148;
const CARD_GAP = 10;
const STRIDE = CARD_W + CARD_GAP;
const WIN_INDEX = 36;

export const RouletteSpinner: React.FC<RouletteSpinnerProps> = ({
  selectedCase,
  spinRequestId,
  winner,
  onSpinComplete,
}) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const trackRef = useRef<HTMLDivElement>(null);
  const [strip, setStrip] = useState<SkinDef[]>(() =>
    SKINS.filter((s) => s.collection === selectedCase.collection).concat(
      SKINS.filter((s) => s.collection === selectedCase.collection),
      SKINS.filter((s) => s.collection === selectedCase.collection)
    )
  );
  const [offsetX, setOffsetX] = useState(0);
  const [transitionActive, setTransitionActive] = useState(false);

  // Preview update when switching cases
  useEffect(() => {
    if (spinRequestId === 0 || !winner) {
      const col = SKINS.filter((s) => s.collection === selectedCase.collection);
      setTransitionActive(false);
      setOffsetX(0);
      setStrip([...col, ...col, ...col]);
    }
  }, [selectedCase.id, selectedCase.collection]);

  useEffect(() => {
    if (spinRequestId === 0 || !winner) return;

    const nextStrip: SkinDef[] = [];
    for (let i = 0; i < 48; i++) {
      nextStrip.push(i === WIN_INDEX ? winner : rollSkin(selectedCase));
    }

    setTransitionActive(false);
    setOffsetX(0);
    setStrip(nextStrip);

    let rafId = 0;
    let tickRaf = 0;
    let lastIdx = -1;
    const duration = 4500;
    const width = containerRef.current?.clientWidth || 720;
    const jitter = (Math.random() - 0.5) * (CARD_W * 0.55);
    const targetX = WIN_INDEX * STRIDE + CARD_W / 2 - width / 2 + jitter;

    const startTimer = window.setTimeout(() => {
      setTransitionActive(true);
      setOffsetX(targetX);

      const started = performance.now();
      const pollTick = (now: number) => {
        const el = trackRef.current;
        if (el) {
          const mat = getComputedStyle(el).transform;
          const match = mat.match(/matrix\([^,]+,[^,]+,[^,]+,[^,]+,\s*([^,]+),/);
          if (match) {
            const tx = -parseFloat(match[1]);
            const idx = Math.floor((tx + width / 2) / STRIDE);
            if (idx !== lastIdx && idx >= 0 && idx < nextStrip.length) {
              lastIdx = idx;
              playTick();
            }
          }
        }
        if (now - started < duration) {
          tickRaf = requestAnimationFrame(pollTick);
        }
      };
      tickRaf = requestAnimationFrame(pollTick);
    }, 35);

    const endTimer = window.setTimeout(() => {
      cancelAnimationFrame(tickRaf);
      onSpinComplete(winner);
    }, duration + 90);

    return () => {
      window.clearTimeout(startTimer);
      window.clearTimeout(endTimer);
      cancelAnimationFrame(rafId);
      cancelAnimationFrame(tickRaf);
    };
  }, [spinRequestId]);

  return (
    <div
      ref={containerRef}
      className="relative w-full h-[176px] overflow-hidden rounded-xl border border-[#253042] bg-[#0A0E14]"
    >
      <div
        ref={trackRef}
        className="flex items-center h-full py-4"
        style={{
          gap: `${CARD_GAP}px`,
          transform: `translate3d(${-offsetX}px, 0, 0)`,
          transition: transitionActive
            ? 'transform 4500ms cubic-bezier(0.12, 0.90, 0.18, 1.0)'
            : 'none',
          willChange: 'transform',
        }}
      >
        {strip.map((skin, i) => {
          const rarity = RARITIES[skin.rarity];
          return (
            <div
              key={`${skin.id}_${i}`}
              className="shrink-0 h-full rounded-lg border border-[#253042] flex flex-col justify-between p-2.5 overflow-hidden"
              style={{
                width: `${CARD_W}px`,
                background: `linear-gradient(180deg, #141B25 0%, ${rarity.tint} 100%)`,
                borderBottomWidth: '4px',
                borderBottomColor: rarity.color,
              }}
            >
              <div className="flex-1 flex items-center justify-center">
                <WeaponSvg skin={skin} className="w-full h-16" />
              </div>
              <div className="pt-1">
                <p className="text-[13px] font-semibold text-[#F1F5F9] truncate leading-tight">
                  {skin.name}
                </p>
                <p className="text-[11px] truncate leading-tight" style={{ color: rarity.color }}>
                  {skin.weapon} · {rarity.ruName}
                </p>
              </div>
            </div>
          );
        })}
      </div>

      {/* Edge scrims */}
      <div className="pointer-events-none absolute inset-y-0 left-0 w-16 bg-gradient-to-r from-[#0A0E14] to-transparent" />
      <div className="pointer-events-none absolute inset-y-0 right-0 w-16 bg-gradient-to-l from-[#0A0E14] to-transparent" />

      {/* Center amber needle */}
      <div className="pointer-events-none absolute inset-y-0 left-1/2 -translate-x-1/2 w-[3px] bg-[#F5A623]" />
    </div>
  );
};
