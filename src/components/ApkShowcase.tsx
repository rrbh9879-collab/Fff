import React from 'react';
import { Check, Download, Image as ImageIcon, ShieldCheck, Smartphone } from 'lucide-react';
import { MEDIA } from '../game/assets';
import { SKINS } from '../game/data';
import { WeaponSvg } from './WeaponSvg';

export const ApkShowcase: React.FC = () => {
  const sampleSkins = SKINS.filter((s) => ['orig_8', 'fur_7', 'riv_7', 'fab_8'].includes(s.id));

  return (
    <div className="space-y-10">
      {/* Main download hero */}
      <div className="rounded-2xl border border-[#253042] bg-[#111722] overflow-hidden grid lg:grid-cols-12">
        <div className="lg:col-span-7 p-6 sm:p-8 flex flex-col justify-between gap-6">
          <div className="space-y-3">
            <p className="text-xs text-[#F5A623] font-medium">
              Официальная страница проекта · Android APK · Версия 1.0.0
            </p>
            <h2
              className="text-4xl sm:text-5xl font-bold text-[#F1F5F9] leading-tight"
              style={{ fontFamily: 'var(--font-display)' }}
            >
              Скачать симулятор кейсов Standoff 2 (Java APK)
            </h2>
            <p className="text-sm sm:text-base text-[#CBD5E1] leading-relaxed">
              Настоящее нативное Android-приложение, собранное и подписанное (v2/v3) с помощью Android SDK 34. Внутри: кастомная иконка, кейсы и боксы Origin, Furious, Rival и Fable, анимированная рулетка со звуком, инвентарь с фильтрами, контракты обмена 10→1, рынок, кликер голды и сохранение прогресса.
            </p>
          </div>

          <div className="grid sm:grid-cols-3 gap-3 text-xs text-[#CBD5E1]">
            <div className="rounded-lg border border-[#253042] bg-[#0C1016] p-3 flex items-center gap-2.5">
              <Smartphone className="w-4 h-4 text-[#F5A623] shrink-0" />
              <span>Android 7.0 – 15</span>
            </div>
            <div className="rounded-lg border border-[#253042] bg-[#0C1016] p-3 flex items-center gap-2.5">
              <ShieldCheck className="w-4 h-4 text-[#4ADE80] shrink-0" />
              <span>Подпись v2 / v3</span>
            </div>
            <div className="rounded-lg border border-[#253042] bg-[#0C1016] p-3 flex items-center gap-2.5">
              <Check className="w-4 h-4 text-[#60A5FA] shrink-0" />
              <span>Без рекламы · 906 KB</span>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <a
              href="/downloads/StandoffCaseSim.apk"
              download="StandoffCaseSim.apk"
              className="px-5 py-3 rounded-lg bg-[#F5A623] hover:bg-[#FFB840] text-[#0C1016] font-semibold text-sm inline-flex items-center gap-2 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="w-4 h-4" />
              Скачать StandoffCaseSim.apk
            </a>
            <a
              href="/downloads/standoff_avatar_512.png"
              download="standoff_avatar_512.png"
              className="px-4 py-3 rounded-lg border border-[#324056] bg-[#161D2A] hover:border-[#F5A623] text-sm font-medium text-[#F1F5F9] inline-flex items-center gap-2 transition-colors whitespace-nowrap shrink-0"
            >
              <ImageIcon className="w-4 h-4" />
              Аватарка 512×512
            </a>
          </div>
        </div>

        <div className="lg:col-span-5 relative bg-[#0A0E14] border-t lg:border-t-0 lg:border-l border-[#253042] flex items-center justify-center p-8">
          <div className="text-center space-y-4">
            <img
              src={MEDIA.avatar}
              alt="Иконка приложения DRAVEN"
              referrerPolicy="no-referrer"
              className="w-52 h-52 mx-auto rounded-[22%] border border-[#F5A623]/40 shadow-2xl object-cover"
            />
            <div>
              <p className="font-mono text-xs text-[#94A3B8]">com.standoff.casesim</p>
              <p className="text-sm font-semibold text-[#F1F5F9] mt-0.5">DRAVEN · Native Java</p>
            </div>
          </div>
        </div>
      </div>

      {/* Screenshots of the user's exact Android simulator */}
      <div className="space-y-4">
        <div>
          <h3 className="text-xl font-semibold text-[#F1F5F9]">Фото и экраны твоего симулятора</h3>
          <p className="text-sm text-[#94A3B8]">
            Реальный интерфейс Android-приложения StandoffCaseSim.apk с твоей аватаркой, кейсами и скинами.
          </p>
        </div>

        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {/* Screen 1: Cases & Roulette */}
          <div className="rounded-2xl border-2 border-[#2A3649] bg-[#0C1016] p-3 space-y-2.5">
            <div className="flex items-center justify-between text-[11px] border-b border-[#253042] pb-2">
              <div className="flex items-center gap-1.5">
                <img src={MEDIA.avatar} alt="" className="w-5 h-5 rounded object-cover" />
                <span className="font-bold text-[#F1F5F9]">DRAVEN</span>
              </div>
              <span className="font-mono text-[#F5A623]">500.00 G</span>
            </div>
            <div className="rounded-lg border border-[#253042] bg-[#131923] p-2 flex items-center gap-2">
              <img src={MEDIA.caseOrigin} alt="Origin Case" className="w-12 h-12 rounded object-cover" />
              <div>
                <p className="text-xs font-semibold text-[#F1F5F9]">Origin Case</p>
                <p className="text-[10px] text-[#94A3B8]">100.00 G · Нож</p>
              </div>
            </div>
            <div className="relative h-16 rounded-lg border border-[#253042] bg-[#080B10] flex items-center gap-1 px-1 overflow-hidden">
              <div className="w-1/3 h-12 rounded bg-[#1A222E] border-b-2 border-[#3B82F6] flex items-center justify-center p-1">
                <WeaponSvg skin={sampleSkins[0]} className="w-full h-8" />
              </div>
              <div className="w-1/3 h-12 rounded bg-[#2B1F0A] border-b-2 border-[#F5A623] flex items-center justify-center p-1">
                <WeaponSvg skin={sampleSkins[3]} className="w-full h-8" />
              </div>
              <div className="w-1/3 h-12 rounded bg-[#2C1215] border-b-2 border-[#EF4444] flex items-center justify-center p-1">
                <WeaponSvg skin={sampleSkins[1]} className="w-full h-8" />
              </div>
              <div className="absolute inset-y-0 left-1/2 w-[2px] bg-[#F5A623]" />
            </div>
            <div className="py-1.5 rounded bg-[#F5A623] text-[#0C1016] text-center text-[11px] font-bold">
              Открыть за 100.00 G
            </div>
            <p className="text-[11px] text-[#94A3B8] text-center">Экран 1 · Рулетка кейсов</p>
          </div>

          {/* Screen 2: Collections */}
          <div className="rounded-2xl border-2 border-[#2A3649] bg-[#0C1016] p-3 space-y-2.5">
            <p className="text-[11px] font-semibold text-[#F1F5F9] border-b border-[#253042] pb-2">
              Все кейсы и боксы
            </p>
            <div className="grid grid-cols-2 gap-1.5">
              {[
                { name: 'Origin', img: MEDIA.caseOrigin },
                { name: 'Furious', img: MEDIA.caseFurious },
                { name: 'Rival', img: MEDIA.caseRival },
                { name: 'Fable', img: MEDIA.caseFable },
              ].map((c) => (
                <div key={c.name} className="rounded-md border border-[#253042] bg-[#131923] p-1">
                  <img src={c.img} alt={c.name} className="w-full aspect-square rounded object-cover" />
                  <p className="text-[10px] font-semibold text-[#F1F5F9] mt-1">{c.name} Case</p>
                </div>
              ))}
            </div>
            <p className="text-[11px] text-[#94A3B8] text-center">Экран 2 · 4 коллекции + боксы</p>
          </div>

          {/* Screen 3: Inventory & Arcane drops */}
          <div className="rounded-2xl border-2 border-[#2A3649] bg-[#0C1016] p-3 space-y-2.5">
            <div className="flex items-center justify-between text-[11px] border-b border-[#253042] pb-2">
              <span className="font-semibold text-[#F1F5F9]">Инвентарь</span>
              <span className="text-[#F5A623] font-mono">9 470 G</span>
            </div>
            <div className="grid grid-cols-2 gap-1.5">
              {sampleSkins.map((s) => (
                <div
                  key={s.id}
                  className="rounded-md border border-[#253042] bg-[#131923] p-1.5"
                  style={{ borderBottomColor: s.rarity === 'knife' ? '#F5A623' : '#EF4444', borderBottomWidth: 2 }}
                >
                  <WeaponSvg skin={s} className="w-full h-9" />
                  <p className="text-[9px] font-semibold text-[#F1F5F9] truncate">{s.name}</p>
                  <p className="text-[9px] text-[#F5A623] font-mono">{s.price} G</p>
                </div>
              ))}
            </div>
            <p className="text-[11px] text-[#94A3B8] text-center">Экран 3 · Инвентарь и продажа</p>
          </div>

          {/* Screen 4: Models & Maps */}
          <div className="rounded-2xl border-2 border-[#2A3649] bg-[#0C1016] p-3 space-y-2.5">
            <p className="text-[11px] font-semibold text-[#F1F5F9] border-b border-[#253042] pb-2">
              Оружие и карты
            </p>
            <img
              src={MEDIA.weaponsPack}
              alt="Оружие из симулятора"
              className="w-full h-24 rounded-lg object-cover border border-[#253042]"
            />
            <img
              src={MEDIA.mapSandstone}
              alt="Карта Sandstone"
              className="w-full h-24 rounded-lg object-cover border border-[#253042]"
            />
            <p className="text-[11px] text-[#94A3B8] text-center">Экран 4 · Арсенал и арены</p>
          </div>
        </div>
      </div>

      {/* Feature breakdown & install guide */}
      <div className="grid md:grid-cols-2 gap-6">
        <div className="rounded-xl border border-[#253042] bg-[#111722] p-6 space-y-3">
          <h3 className="text-lg font-semibold text-[#F1F5F9]">Как установить APK на Android</h3>
          <ol className="space-y-2 text-sm text-[#CBD5E1] list-decimal list-inside">
            <li>Нажми кнопку «Скачать StandoffCaseSim.apk» сверху.</li>
            <li>Открой скачанный файл в загрузках телефона.</li>
            <li>Разреши установку из неизвестных источников для браузера.</li>
            <li>Нажми «Установить» — появится иконка DRAVEN на рабочем столе.</li>
          </ol>
        </div>

        <div className="rounded-xl border border-[#253042] bg-[#111722] p-6 space-y-3">
          <h3 className="text-lg font-semibold text-[#F1F5F9]">Что внутри Java-проекта</h3>
          <ul className="space-y-2 text-sm text-[#CBD5E1]">
            <li>• <span className="font-mono text-[#F5A623]">MainActivity.java</span> — меню, вкладки, инвентарь, контракты и рынок</li>
            <li>• <span className="font-mono text-[#F5A623]">RouletteView.java</span> — аппаратная Canvas-рулетка с плавным торможением</li>
            <li>• <span className="font-mono text-[#F5A623]">Models.java</span> — коллекции Origin, Furious, Rival, Fable и шансы дропа</li>
            <li>• <span className="font-mono text-[#F5A623]">SoundFx.java</span> — синтез звуков тиков и выпадения через AudioTrack</li>
          </ul>
        </div>
      </div>
    </div>
  );
};
