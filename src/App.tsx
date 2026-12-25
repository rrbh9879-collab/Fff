import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Check,
  Download,
  Image as ImageIcon,
  Loader2,
  LogOut,
  Smartphone,
  X,
} from 'lucide-react';
import type { User } from 'firebase/auth';
import { MEDIA } from './game/assets';
import {
  GAME_MAPS,
  GAME_MODES,
  GAME_SKINS,
  GameMapItem,
  hexCss,
  RARITY_COLOR,
  RARITY_LABEL,
  SKIN_COLLECTIONS,
} from './game/catalog';
import { clearAccessToken, googleSignIn, initAuth, logout } from './lib/firebaseAuth';
import { DriveCacheUploader } from './components/DriveCacheUploader';
import { SkinSwatchCanvas } from './components/SkinSwatchCanvas';

const CASES_PREVIEW: { name: string; image: string; meta: string }[] = [
  { name: 'Origin Case', image: MEDIA.caseOrigin, meta: 'Кейс · Нож Karambit' },
  { name: 'Furious Case', image: MEDIA.caseFurious, meta: 'Кейс · АКР и AWM' },
  { name: 'Rival Case', image: MEDIA.caseRival, meta: 'Кейс · M4 и Desert Eagle' },
  { name: 'Fable Case', image: MEDIA.caseFable, meta: 'Кейс · Перчатки и M9' },
];

export default function App() {
  const [user, setUser] = useState<User | null>(null);
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [isCheckingAuth, setIsCheckingAuth] = useState(true);
  const [isSigningIn, setIsSigningIn] = useState(false);
  const [authNotice, setAuthNotice] = useState<string | null>(null);
  const [selectedModeId, setSelectedModeId] = useState<string>('all');
  const [selectedCollection, setSelectedCollection] = useState<string>('all');
  const [lightboxMap, setLightboxMap] = useState<GameMapItem | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  useEffect(() => {
    const unsubscribe = initAuth(
      (signedInUser, token) => {
        setUser(signedInUser);
        setAccessToken(token);
        setAuthNotice(null);
        setIsCheckingAuth(false);
      },
      (maybeUser) => {
        setUser(maybeUser);
        setAccessToken(null);
        setIsCheckingAuth(false);
      },
    );
    return unsubscribe;
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = window.setTimeout(() => setToast(null), 2800);
    return () => window.clearTimeout(t);
  }, [toast]);

  const handleGoogleSignIn = useCallback(async () => {
    setIsSigningIn(true);
    setAuthNotice(null);
    try {
      const result = await googleSignIn();
      setUser(result.user);
      setAccessToken(result.accessToken);
      setToast(`Вход выполнен: ${result.user.displayName || result.user.email || 'Google'}`);
    } catch (err) {
      console.error('Google Sign-In failed:', err);
      setAuthNotice('Вход был отменён или заблокирован. Разреши всплывающие окна и попробуй снова.');
    } finally {
      setIsSigningIn(false);
    }
  }, []);

  const handleAuthExpired = useCallback(() => {
    clearAccessToken();
    setAccessToken(null);
    setAuthNotice('Сессия Google Drive истекла — войди через Google заново, чтобы продолжить.');
    setToast('Требуется повторный вход в Google');
  }, []);

  const handleSignOut = useCallback(async () => {
    try {
      await logout();
      setUser(null);
      setAccessToken(null);
      setAuthNotice(null);
      setToast('Вы вышли из аккаунта Google');
    } catch {
      setToast('Не удалось выйти из аккаунта');
    }
  }, []);

  const activeMode = useMemo(
    () => GAME_MODES.find((m) => m.id === selectedModeId) ?? null,
    [selectedModeId],
  );

  const visibleMaps = useMemo(() => {
    if (!activeMode) return GAME_MAPS;
    const idSet = new Set(activeMode.mapIds);
    return GAME_MAPS.filter((m) => idSet.has(m.id));
  }, [activeMode]);

  const visibleSkins = useMemo(() => {
    if (selectedCollection === 'all') return GAME_SKINS;
    return GAME_SKINS.filter((s) => s.collection === selectedCollection);
  }, [selectedCollection]);

  const displayName = user?.displayName || user?.email?.split('@')[0] || 'Google';

  return (
    <div className="min-h-screen bg-[#0C1016] text-[#F1F5F9] flex flex-col">
      {/* Header — clean 3-zone Top Bar Contract */}
      <header className="sticky top-0 z-30 h-16 border-b border-[#222C3C] bg-[#0C1016]/90 backdrop-blur-md">
        <div className="max-w-6xl mx-auto h-full px-4 sm:px-6 flex items-center justify-between gap-8">
          <a
            href="#top"
            className="text-xl font-bold tracking-wide text-[#F1F5F9] whitespace-nowrap shrink-0"
            style={{ fontFamily: 'var(--font-display)' }}
          >
            DRAVEN
          </a>

          <nav className="hidden md:flex items-center gap-7 text-sm text-[#94A3B8]">
            <a href="#cache-upload" className="text-[#F5A623] hover:text-[#FFB840] transition-colors whitespace-nowrap shrink-0 font-medium">
              Кэш Drive
            </a>
            <a href="#maps" className="hover:text-[#F1F5F9] transition-colors whitespace-nowrap shrink-0">
              Карты
            </a>
            <a href="#skins" className="hover:text-[#F1F5F9] transition-colors whitespace-nowrap shrink-0">
              Скины
            </a>
            <a href="#cases" className="hover:text-[#F1F5F9] transition-colors whitespace-nowrap shrink-0">
              Кейсы
            </a>
            <a href="#about" className="hover:text-[#F1F5F9] transition-colors whitespace-nowrap shrink-0">
              Оперативники
            </a>
          </nav>

          <div className="flex items-center gap-2.5 shrink-0">
            {isCheckingAuth ? (
              <div className="px-3 py-2 rounded-lg bg-[#141B26] border border-[#263244] inline-flex items-center gap-2 text-xs text-[#94A3B8]">
                <Loader2 className="w-3.5 h-3.5 animate-spin" />
              </div>
            ) : user && accessToken ? (
              <div className="flex items-center gap-2 pl-2 pr-1.5 py-1 rounded-lg bg-[#141B26] border border-[#263244]">
                {user.photoURL && (
                  <img
                    src={user.photoURL}
                    alt={displayName}
                    referrerPolicy="no-referrer"
                    className="w-6 h-6 rounded-full object-cover shrink-0"
                  />
                )}
                <span className="hidden sm:inline text-xs font-medium text-[#F1F5F9] max-w-[120px] truncate">
                  {displayName}
                </span>
                <button
                  onClick={() => void handleSignOut()}
                  title="Выйти"
                  className="p-1.5 rounded text-[#94A3B8] hover:text-[#F1F5F9] hover:bg-[#1E2736] cursor-pointer"
                >
                  <LogOut className="w-3.5 h-3.5" />
                </button>
              </div>
            ) : (
              <button
                onClick={() => void handleGoogleSignIn()}
                disabled={isSigningIn}
                className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-[#FFFFFF] hover:bg-[#F3F4F6] text-[#1F1F1F] text-xs font-semibold border border-[#DADCE0] transition-colors whitespace-nowrap shrink-0 cursor-pointer disabled:opacity-60"
              >
                {isSigningIn ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <GoogleMark />}
                Войти через Google
              </button>
            )}
          </div>
        </div>
      </header>

      {authNotice && (
        <div className="bg-amber-950/40 border-b border-amber-500/30">
          <div className="max-w-6xl mx-auto px-4 sm:px-6 py-2.5 flex items-center justify-between gap-4 text-xs text-amber-200">
            <span>{authNotice}</span>
            <button
              onClick={() => setAuthNotice(null)}
              className="p-1 text-amber-200/80 hover:text-amber-100 cursor-pointer"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      )}

      <main id="top" className="flex-1">
        {/* Hero — horizontal game artwork + new DRAVEN raven icon + download CTAs */}
        <section className="relative overflow-hidden border-b border-[#1E2736]">
          <img
            src={MEDIA.mapCitadel}
            alt="DRAVEN — Obsidian Citadel"
            referrerPolicy="no-referrer"
            className="absolute inset-0 w-full h-full object-cover opacity-40"
          />
          <div className="absolute inset-0 bg-gradient-to-r from-[#0C1016] via-[#0C1016]/85 to-[#0C1016]/40" />
          <div className="absolute inset-0 bg-gradient-to-t from-[#0C1016] via-transparent to-[#0C1016]/30" />

          <div className="relative max-w-6xl mx-auto px-4 sm:px-6 py-16 sm:py-24 grid lg:grid-cols-12 gap-10 items-center">
            <div className="lg:col-span-7 space-y-6">
              <div className="flex items-center gap-4">
                <img
                  src={MEDIA.avatar}
                  alt="Новая иконка DRAVEN"
                  referrerPolicy="no-referrer"
                  className="w-16 h-16 sm:w-20 sm:h-20 rounded-2xl object-cover border border-[#F5A623]/60 shadow-2xl shrink-0"
                />
                <div className="space-y-1">
                  <p className="text-xs text-[#F5A623] font-medium tabular-nums">
                    Android APK · 16 режимов · 48 карт · 110 скинов
                  </p>
                  <h1
                    className="text-4xl sm:text-6xl font-bold leading-[0.95] text-[#F1F5F9]"
                    style={{ fontFamily: 'var(--font-display)' }}
                  >
                    DRAVEN
                  </h1>
                </div>
              </div>

              <p className="text-base sm:text-lg text-[#CBD5E1] max-w-xl leading-relaxed">
                Мобильный горизонтальный шутер для Android: 16 режимов, 48 игровых локаций,
                110 скинов в 14 коллекциях, выбор команды CT / T внутри матча, детализированное
                оружие и кейсы.
              </p>

              <div className="flex flex-wrap items-center gap-3 pt-1">
                <a
                  href="/downloads/StandoffCaseSim.apk"
                  download="StandoffCaseSim.apk"
                  className="inline-flex items-center gap-2.5 px-6 py-3.5 rounded-xl bg-[#F5A623] hover:bg-[#FFB840] text-[#0C1016] text-sm font-bold transition-colors whitespace-nowrap"
                >
                  <Download className="w-4 h-4" />
                  Скачать APK (2.7 МБ)
                </a>

                <a
                  href="/downloads/standoff_avatar_512.png"
                  download="draven_icon_512.png"
                  className="inline-flex items-center gap-2 px-4 py-3.5 rounded-xl bg-[#141B26]/80 hover:bg-[#1B2432] border border-[#263244] text-[#CBD5E1] text-sm font-medium transition-colors whitespace-nowrap"
                >
                  <ImageIcon className="w-4 h-4" />
                  Иконка 512px
                </a>
              </div>

              <p className="text-xs text-[#94A3B8] tabular-nums">
                Android 7.0 – 15 · Signed v2 / v3 · Альбомная ориентация · Онлайн-проверка сервера
              </p>
            </div>

            <div className="lg:col-span-5">
              <div className="relative rounded-2xl overflow-hidden border border-[#2C3A4E] bg-[#111722] shadow-2xl">
                <img
                  src={MEDIA.mapSakura}
                  alt="Карта Sakura в DRAVEN"
                  referrerPolicy="no-referrer"
                  className="w-full aspect-video object-cover"
                />
                <div className="px-4 py-3 bg-[#101620] border-t border-[#1E2736] flex items-center justify-between text-xs text-[#94A3B8]">
                  <span className="inline-flex items-center gap-1.5 text-[#F1F5F9] font-medium">
                    <Smartphone className="w-3.5 h-3.5 text-[#F5A623]" />
                    Экран матча · 48 карт
                  </span>
                  <span className="text-[#CBD5E1]">Sakura · 5v5</span>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Temporary Google Drive 1.45 GB streaming cache uploader */}
        <DriveCacheUploader
          accessToken={accessToken}
          userEmail={user?.email ?? null}
          isSigningIn={isSigningIn}
          onSignIn={() => void handleGoogleSignIn()}
          onAuthExpired={handleAuthExpired}
          onToast={setToast}
        />

        {/* ALL 48 REAL MAPS across ALL 16 MODES */}
        <section id="maps" className="max-w-6xl mx-auto px-4 sm:px-6 py-16 border-b border-[#1E2736]">
          <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-6">
            <div>
              <h2
                className="text-3xl sm:text-4xl font-bold text-[#F1F5F9]"
                style={{ fontFamily: 'var(--font-display)' }}
              >
                ВСЕ КАРТЫ И РЕЖИМЫ
              </h2>
              <p className="text-sm text-[#94A3B8] mt-1 tabular-nums">
                {GAME_MODES.length} режимов · {GAME_MAPS.length} уникальных карт из игры · показано {visibleMaps.length}
              </p>
            </div>
          </div>

          {/* Interactive mode filter bar */}
          <div className="flex flex-wrap gap-1.5 mb-6">
            <button
              onClick={() => setSelectedModeId('all')}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                selectedModeId === 'all'
                  ? 'bg-[#F5A623] text-[#0C1016] font-bold'
                  : 'bg-[#141B26] text-[#CBD5E1] hover:bg-[#1E2736] border border-[#222C3C]'
              }`}
            >
              Все ({GAME_MAPS.length})
            </button>
            {GAME_MODES.map((mode) => (
              <button
                key={mode.id}
                onClick={() => setSelectedModeId(mode.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                  selectedModeId === mode.id
                    ? 'bg-[#F5A623] text-[#0C1016] font-bold'
                    : 'bg-[#141B26] text-[#CBD5E1] hover:bg-[#1E2736] border border-[#222C3C]'
                }`}
              >
                {mode.title} ({mode.mapIds.length})
              </button>
            ))}
          </div>

          {activeMode && (
            <div className="mb-6 pb-4 border-b border-[#1E2736] flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-sm">
              <div>
                <span className="font-semibold text-[#F1F5F9]">{activeMode.title}</span>
                <span className="text-[#64748B] mx-2">·</span>
                <span className="text-[#F5A623] font-medium tabular-nums">{activeMode.format}</span>
              </div>
              <p className="text-xs text-[#94A3B8]">{activeMode.desc}</p>
            </div>
          )}

          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
            {visibleMaps.map((map) => (
              <button
                key={map.id}
                onClick={() => setLightboxMap(map)}
                className="group text-left rounded-xl overflow-hidden border border-[#222C3C] hover:border-[#F5A623]/70 bg-[#111722] transition-colors cursor-pointer"
              >
                <div className="relative overflow-hidden aspect-video bg-[#0A0E14]">
                  <img
                    src={MEDIA[map.imageKey]}
                    alt={`${map.name} — ${map.biome}`}
                    referrerPolicy="no-referrer"
                    loading="lazy"
                    className="w-full h-full object-cover group-hover:scale-[1.03] transition-transform duration-300"
                  />
                  <div className="absolute inset-0 bg-gradient-to-t from-[#0C1016]/85 via-transparent to-transparent" />
                  <div className="absolute bottom-2.5 left-3 right-3 flex items-end justify-between gap-2">
                    <span className="text-base font-bold text-[#F1F5F9]">{map.name}</span>
                    <span className="text-xs text-[#CBD5E1] tabular-nums">
                      {map.biome} · {map.sizeLabel}
                    </span>
                  </div>
                </div>
                <div className="p-3.5 space-y-2.5">
                  <p className="text-xs text-[#94A3B8] leading-relaxed line-clamp-2">{map.desc}</p>
                  <div className="flex items-center justify-between text-[11px] text-[#64748B]">
                    <span className="font-mono">{map.id}</span>
                    <span className="flex items-center gap-1" aria-label="Палитра карты">
                      {[map.skyHex, map.floorHex, map.wallHex, map.crateHex].map((c, idx) => (
                        <span
                          key={idx}
                          className="w-3 h-3 rounded-sm border border-white/10"
                          style={{ backgroundColor: hexCss(c) }}
                        />
                      ))}
                    </span>
                  </div>
                </div>
              </button>
            ))}
          </div>
        </section>

        {/* ALL 110 REAL SKINS across ALL 14 COLLECTIONS */}
        <section id="skins" className="max-w-6xl mx-auto px-4 sm:px-6 py-16 border-b border-[#1E2736]">
          <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-6">
            <div>
              <h2
                className="text-3xl sm:text-4xl font-bold text-[#F1F5F9]"
                style={{ fontFamily: 'var(--font-display)' }}
              >
                СКИНЫ И ОРУЖИЕ
              </h2>
              <p className="text-sm text-[#94A3B8] mt-1 tabular-nums">
                {GAME_SKINS.length} скинов из {SKIN_COLLECTIONS.length} коллекций · текстуры рисуются по тем же паттернам, что и в игре
              </p>
            </div>
          </div>

          {/* Two real armory showcase visuals */}
          <div className="grid sm:grid-cols-2 gap-4 mb-8">
            <div className="rounded-xl overflow-hidden border border-[#222C3C] bg-[#111722]">
              <img
                src={MEDIA.weaponsKnives}
                alt="Ножи и винтовки в арсенале DRAVEN"
                referrerPolicy="no-referrer"
                className="w-full aspect-video object-cover"
              />
              <div className="px-4 py-3 text-xs text-[#CBD5E1]">
                3D-осмотр ножей, винтовок, снайперок и пистолетов
              </div>
            </div>
            <div className="rounded-xl overflow-hidden border border-[#222C3C] bg-[#111722]">
              <img
                src={MEDIA.weaponsPack}
                alt="Набор оружия DRAVEN"
                referrerPolicy="no-referrer"
                className="w-full aspect-video object-cover"
              />
              <div className="px-4 py-3 text-xs text-[#CBD5E1]">
                Применение скинов прямо на 3D-модели в матче
              </div>
            </div>
          </div>

          {/* Collection filter bar */}
          <div className="flex flex-wrap gap-1.5 mb-6">
            <button
              onClick={() => setSelectedCollection('all')}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                selectedCollection === 'all'
                  ? 'bg-[#F5A623] text-[#0C1016] font-bold'
                  : 'bg-[#141B26] text-[#CBD5E1] hover:bg-[#1E2736] border border-[#222C3C]'
              }`}
            >
              Все ({GAME_SKINS.length})
            </button>
            {SKIN_COLLECTIONS.map((col) => {
              const count = GAME_SKINS.filter((s) => s.collection === col).length;
              return (
                <button
                  key={col}
                  onClick={() => setSelectedCollection(col)}
                  className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                    selectedCollection === col
                      ? 'bg-[#F5A623] text-[#0C1016] font-bold'
                      : 'bg-[#141B26] text-[#CBD5E1] hover:bg-[#1E2736] border border-[#222C3C]'
                  }`}
                >
                  {col} ({count})
                </button>
              );
            })}
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3.5">
            {visibleSkins.map((skin, idx) => (
              <div
                key={skin.id}
                className="rounded-xl overflow-hidden border border-[#222C3C] bg-[#111722] flex flex-col"
              >
                <div className="relative aspect-[16/9] bg-[#0A0E14] overflow-hidden">
                  <SkinSwatchCanvas
                    skin={skin}
                    seed={1000 + idx * 37}
                    className="w-full h-full object-cover"
                  />
                  <div
                    className="h-0.5 absolute bottom-0 left-0 right-0"
                    style={{ backgroundColor: RARITY_COLOR[skin.rarity] }}
                  />
                </div>
                <div className="p-3 space-y-1 flex-1 flex flex-col justify-between">
                  <div>
                    <p className="text-xs font-semibold text-[#F1F5F9] leading-snug truncate">
                      {skin.weapon} · {skin.name}
                    </p>
                    <p className="text-[11px] text-[#94A3B8]">
                      {skin.collection} · {RARITY_LABEL[skin.rarity]}
                    </p>
                  </div>
                  <p className="text-xs font-mono text-[#F5A623] tabular-nums pt-1">
                    {skin.price.toFixed(2)} G
                  </p>
                </div>
              </div>
            ))}
          </div>
        </section>

        {/* Operators & Core gameplay */}
        <section id="about" className="max-w-6xl mx-auto px-4 sm:px-6 py-16 border-b border-[#1E2736]">
          <div className="grid lg:grid-cols-12 gap-10 items-start">
            <div className="lg:col-span-5 space-y-4">
              <h2
                className="text-3xl sm:text-4xl font-bold text-[#F1F5F9]"
                style={{ fontFamily: 'var(--font-display)' }}
              >
                ОПЕРАТИВНИКИ И ГЕЙМПЛЕЙ
              </h2>
              <p className="text-[#CBD5E1] leading-relaxed">
                Сторона CT или T выбирается прямо внутри матча после подключения к серверу и
                загрузки карты — со своим фракционным оружием, прицелами и управлением под смартфон.
              </p>
              <ul className="space-y-2.5 pt-2 text-sm text-[#CBD5E1]">
                {[
                  '48 разных карт в 16 режимах: Закладка бомбы, Соревновательный, Союзники, Дуэль 2/2, КБ, Эскалация, Полигон и другие',
                  'Выбор команды CT / T внутри матча с портретами бойцов и авто-балансом',
                  'Полный набор мобильных кнопок (джойстик, тихий шаг, огонь, прицел, прыжок, присед, перезарядка, осмотр, граната, настройки чувствительности в матче)',
                  'Честный прогресс: голда копится за матчи, уровни, медали и повышение ранга',
                ].map((line) => (
                  <li key={line} className="flex items-start gap-2.5">
                    <Check className="w-4 h-4 text-[#F5A623] shrink-0 mt-0.5" />
                    <span>{line}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="lg:col-span-7 grid grid-cols-2 gap-4">
              <div className="rounded-xl overflow-hidden border border-[#222C3C] bg-[#111722]">
                <img
                  src={MEDIA.operatorCT}
                  alt="Оперативник спецназа CT"
                  referrerPolicy="no-referrer"
                  className="w-full aspect-[3/4] object-cover object-top"
                />
                <div className="px-4 py-3 text-sm font-medium text-[#F1F5F9]">Боец CT</div>
              </div>
              <div className="rounded-xl overflow-hidden border border-[#222C3C] bg-[#111722]">
                <img
                  src={MEDIA.operatorT}
                  alt="Оперативник T"
                  referrerPolicy="no-referrer"
                  className="w-full aspect-[3/4] object-cover object-top"
                />
                <div className="px-4 py-3 text-sm font-medium text-[#F1F5F9]">Боец T</div>
              </div>
            </div>
          </div>
        </section>

        {/* Cases preview */}
        <section id="cases" className="max-w-6xl mx-auto px-4 sm:px-6 py-16">
          <div className="mb-8">
            <h2
              className="text-3xl sm:text-4xl font-bold text-[#F1F5F9]"
              style={{ fontFamily: 'var(--font-display)' }}
            >
              КЕЙСЫ ВНУТРИ APK
            </h2>
            <p className="text-sm text-[#94A3B8] mt-1">
              Открытие всех кейсов и боксов работает прямо в Android-приложении без рекламы.
            </p>
          </div>
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            {CASES_PREVIEW.map((item) => (
              <div
                key={item.name}
                className="rounded-xl overflow-hidden border border-[#222C3C] bg-[#111722]"
              >
                <img
                  src={item.image}
                  alt={item.name}
                  referrerPolicy="no-referrer"
                  className="w-full aspect-square object-cover"
                />
                <div className="p-3.5">
                  <p className="text-sm font-semibold text-[#F1F5F9]">{item.name}</p>
                  <p className="text-xs text-[#94A3B8] mt-0.5">{item.meta}</p>
                </div>
              </div>
            ))}
          </div>
        </section>
      </main>

      {/* Quiet footer */}
      <footer className="border-t border-[#1E2736] bg-[#090C11]">
        <div className="max-w-6xl mx-auto px-4 sm:px-6 py-6 flex flex-col sm:flex-row items-center justify-between gap-4 text-xs text-[#94A3B8]">
          <span>DRAVEN · 16 режимов · 48 карт · 110 скинов</span>
          <div className="flex items-center gap-5">
            <a
              href="/downloads/StandoffCaseSim.apk"
              download="StandoffCaseSim.apk"
              className="hover:text-[#F5A623] transition-colors"
            >
              Скачать APK
            </a>
            <a
              href="/downloads/standoff_avatar_512.png"
              download="draven_icon_512.png"
              className="hover:text-[#F5A623] transition-colors"
            >
              Иконка 512px
            </a>
            <a
              href="#cache-upload"
              className="hover:text-[#F5A623] transition-colors"
            >
              Кэш 1.4 ГБ
            </a>
          </div>
        </div>
      </footer>

      {/* Map Lightbox */}
      {lightboxMap && (
        <div
          className="fixed inset-0 z-50 bg-black/85 backdrop-blur-sm flex items-center justify-center p-4"
          onClick={() => setLightboxMap(null)}
        >
          <div
            className="max-w-4xl w-full rounded-2xl overflow-hidden border border-[#2C3A4E] bg-[#111722]"
            onClick={(e) => e.stopPropagation()}
          >
            <img
              src={MEDIA[lightboxMap.imageKey]}
              alt={lightboxMap.name}
              referrerPolicy="no-referrer"
              className="w-full max-h-[75vh] object-contain bg-[#090C11]"
            />
            <div className="p-4 flex items-start justify-between gap-4">
              <div>
                <p className="text-base font-semibold text-[#F1F5F9]">
                  {lightboxMap.name}{' '}
                  <span className="text-xs font-normal text-[#F5A623] ml-1">
                    {lightboxMap.biome} · {lightboxMap.sizeLabel}
                  </span>
                </p>
                <p className="text-xs text-[#94A3B8] mt-1">{lightboxMap.desc}</p>
              </div>
              <button
                onClick={() => setLightboxMap(null)}
                className="p-1.5 rounded-lg text-[#94A3B8] hover:text-[#F1F5F9] hover:bg-[#1E2736] cursor-pointer"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
          </div>
        </div>
      )}

      {toast && (
        <div className="fixed bottom-5 right-5 z-50 px-4 py-2.5 rounded-lg border border-[#3E3320] bg-[#151B24] text-sm font-medium text-[#F1F5F9] shadow-xl">
          {toast}
        </div>
      )}
    </div>
  );
}

function GoogleMark() {
  return (
    <svg width="14" height="14" viewBox="0 0 48 48" aria-hidden="true">
      <path
        fill="#EA4335"
        d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"
      />
      <path
        fill="#4285F4"
        d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"
      />
      <path
        fill="#FBBC05"
        d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"
      />
      <path
        fill="#34A853"
        d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"
      />
    </svg>
  );
}
