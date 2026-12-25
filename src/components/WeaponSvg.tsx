import React from 'react';
import { SkinDef } from '../game/data';

interface WeaponSvgProps {
  skin: SkinDef;
  className?: string;
}

export const WeaponSvg: React.FC<WeaponSvgProps> = ({ skin, className = 'w-full h-14' }) => {
  const gradId = `wg_${skin.id}`;
  return (
    <svg viewBox="0 0 140 64" className={className} aria-label={`${skin.weapon} ${skin.name}`}>
      <defs>
        <linearGradient id={gradId} x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stopColor={skin.accentA} />
          <stop offset="100%" stopColor={skin.accentB} />
        </linearGradient>
      </defs>
      <g transform="translate(70, 32)">
        {skin.type === 'RIFLE' && (
          <>
            <path d="M-4 5 L8 5 L13 25 L1 25 Z" fill="#1A222E" />
            <rect x="-18" y="6" width="8" height="15" rx="1" fill="#1A222E" />
            <path
              d="M-58 -4 L-34 -8 L-34 -10 L24 -10 L24 -6 L58 -6 L58 -1 L24 -1 L24 6 L-34 6 L-34 8 L-56 16 Z"
              fill={`url(#${gradId})`}
              stroke="rgba(241,245,249,0.7)"
              strokeWidth="1.4"
              strokeLinejoin="round"
            />
            <rect x="2" y="-11" width="28" height="16" rx="1" fill={`url(#${gradId})`} stroke="rgba(241,245,249,0.55)" strokeWidth="1" />
          </>
        )}
        {skin.type === 'SNIPER' && (
          <>
            <rect x="-16" y="-21" width="30" height="8" rx="2" fill="#1A222E" stroke="rgba(241,245,249,0.35)" strokeWidth="1" />
            <rect x="-10" y="-13" width="5" height="6" fill="#1A222E" />
            <rect x="5" y="-13" width="5" height="6" fill="#1A222E" />
            <rect x="-6" y="7" width="10" height="12" rx="1" fill="#1A222E" />
            <path
              d="M-62 -2 L-38 -7 L26 -7 L26 -4 L64 -4 L64 0 L26 0 L26 7 L-38 7 L-62 13 Z"
              fill={`url(#${gradId})`}
              stroke="rgba(241,245,249,0.72)"
              strokeWidth="1.4"
              strokeLinejoin="round"
            />
          </>
        )}
        {skin.type === 'PISTOL' && (
          <>
            <path
              d="M-28 -14 L30 -14 L30 0 L-4 0 L-10 22 L-27 22 L-22 0 L-28 0 Z"
              fill={`url(#${gradId})`}
              stroke="rgba(241,245,249,0.72)"
              strokeWidth="1.5"
              strokeLinejoin="round"
            />
            <rect x="-18" y="-10" width="40" height="6" rx="1" fill="rgba(12,16,22,0.55)" />
          </>
        )}
        {skin.type === 'SMG' && (
          <>
            <rect x="-4" y="8" width="10" height="16" rx="1" fill="#1A222E" />
            <path
              d="M-36 -12 L24 -12 L24 -6 L44 -6 L44 0 L24 0 L24 8 L-20 8 L-26 20 L-36 20 Z"
              fill={`url(#${gradId})`}
              stroke="rgba(241,245,249,0.72)"
              strokeWidth="1.4"
              strokeLinejoin="round"
            />
          </>
        )}
        {skin.type === 'SHOTGUN' && (
          <>
            <rect x="8" y="2" width="20" height="6" rx="1" fill="#1A222E" />
            <path
              d="M-58 0 L-30 -9 L54 -9 L54 0 L34 0 L34 5 L-30 5 L-56 15 Z"
              fill={`url(#${gradId})`}
              stroke="rgba(241,245,249,0.72)"
              strokeWidth="1.4"
              strokeLinejoin="round"
            />
          </>
        )}
        {skin.type === 'KNIFE_KARAMBIT' && (
          <>
            <circle cx="-32" cy="6" r="10" fill="none" stroke="#1E293B" strokeWidth="6.5" />
            <line x1="-23" y1="6" x2="2" y2="8" stroke="#1E293B" strokeWidth="7" strokeLinecap="round" />
            <path
              d="M-8 6 Q12 -26 48 -10 Q22 -10 8 12 Z"
              fill={`url(#${gradId})`}
              stroke="rgba(255,255,255,0.82)"
              strokeWidth="1.6"
              strokeLinejoin="round"
            />
          </>
        )}
        {skin.type === 'KNIFE_BUTTERFLY' && (
          <>
            <rect x="-46" y="-12" width="44" height="9" rx="3" fill="#1E293B" stroke="rgba(241,245,249,0.3)" strokeWidth="1" />
            <rect x="-46" y="3" width="44" height="9" rx="3" fill="#1E293B" stroke="rgba(241,245,249,0.3)" strokeWidth="1" />
            <path
              d="M0 -5 L52 -2 L42 7 L0 5 Z"
              fill={`url(#${gradId})`}
              stroke="rgba(255,255,255,0.82)"
              strokeWidth="1.6"
              strokeLinejoin="round"
            />
          </>
        )}
        {(skin.type === 'KNIFE_M9' || skin.type === 'KNIFE_FLIP') && (
          <>
            <rect x="-46" y="-6" width="42" height="12" rx="3" fill="#1E293B" />
            <rect x="-6" y="-12" width="5" height="22" rx="1" fill={`url(#${gradId})`} />
            <path
              d="M-2 -9 L44 -9 L58 -1 L42 7 L-2 7 Z"
              fill={`url(#${gradId})`}
              stroke="rgba(255,255,255,0.82)"
              strokeWidth="1.6"
              strokeLinejoin="round"
            />
          </>
        )}
      </g>
    </svg>
  );
};
