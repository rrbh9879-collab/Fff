import React, { useEffect, useState } from 'react';
import { Download, LogIn, User } from 'lucide-react';
import { MEDIA } from '../game/assets';

interface SplashLoginProps {
  defaultNickname: string;
  onLogin: (provider: 'google' | 'guest', nickname: string, email: string) => void;
}

export const SplashLogin: React.FC<SplashLoginProps> = ({ defaultNickname, onLogin }) => {
  const [progress, setProgress] = useState(0);
  const [stageLabel, setStageLabel] = useState('Инициализация ресурсов...');
  const [ready, setReady] = useState(false);
  const [showGoogleModal, setShowGoogleModal] = useState(false);
  const [nick, setNick] = useState(defaultNickname || 'Player_SO2');
  const [email, setEmail] = useState('player.so2@gmail.com');

  useEffect(() => {
    const stages = [
      { at: 20, label: 'Загрузка карт Sandstone и Province...' },
      { at: 48, label: 'Подготовка моделей персонажей и оружия...' },
      { at: 74, label: 'Подключение коллекций кейсов и боксов...' },
      { at: 92, label: 'Синхронизация инвентаря и настроек...' },
      { at: 100, label: 'Готово к входу' },
    ];
    let current = 0;
    const id = window.setInterval(() => {
      current = Math.min(100, current + Math.floor(Math.random() * 14) + 7);
      setProgress(current);
      for (const s of stages) {
        if (current >= s.at) setStageLabel(s.label);
      }
      if (current >= 100) {
        window.clearInterval(id);
        setReady(true);
      }
    }, 95);
    return () => window.clearInterval(id);
  }, []);

  return (
    <div className="fixed inset-0 z-50 flex flex-col justify-between bg-[#090C11] overflow-hidden select-none">
      {/* Fullscreen Standoff-style key art */}
      <img
        src={MEDIA.splashLogin}
        alt="Экран входа SO2"
        referrerPolicy="no-referrer"
        className="absolute inset-0 w-full h-full object-cover"
      />
      <div className="absolute inset-0 bg-gradient-to-t from-[#090C11] via-[#090C11]/45 to-[#090C11]/55" />

      {/* Top row */}
      <div className="relative z-10 flex items-center justify-between px-6 sm:px-10 py-5">
        <div className="flex items-center gap-3">
          <img
            src={MEDIA.avatar}
            alt="DRAVEN"
            referrerPolicy="no-referrer"
            className="w-10 h-10 rounded-xl border border-[#F5A623]/50 object-cover"
          />
          <span
            className="text-2xl font-bold tracking-wider text-[#F1F5F9]"
            style={{ fontFamily: 'var(--font-display)' }}
          >
            STANDOFF CASE PORTAL
          </span>
        </div>

        <a
          href="/downloads/StandoffCaseSim.apk"
          download="StandoffCaseSim.apk"
          className="px-4 py-2 rounded-lg border border-[#F5A623]/60 bg-[#0C1016]/80 hover:bg-[#F5A623] text-[#F1F5F9] hover:text-[#0C1016] text-xs font-semibold inline-flex items-center gap-2 transition-colors whitespace-nowrap shrink-0"
        >
          <Download className="w-4 h-4" />
          Скачать APK (906 KB)
        </a>
      </div>

      {/* Bottom Auth / Loading Zone */}
      <div className="relative z-10 w-full max-w-xl mx-auto px-6 pb-10 sm:pb-12 text-center space-y-5">
        {!ready ? (
          <div className="space-y-3">
            <div className="flex items-center justify-between text-xs text-[#E2E8F0]">
              <span>{stageLabel}</span>
              <span className="font-mono tabular-nums text-[#F5A623]">{progress}%</span>
            </div>
            <div className="h-2 w-full rounded-full bg-white/15 overflow-hidden border border-white/10">
              <div
                className="h-full bg-[#F5A623] transition-[width] duration-150"
                style={{ width: `${progress}%` }}
              />
            </div>
          </div>
        ) : !showGoogleModal ? (
          <div className="space-y-4">
            <p className="text-sm text-[#CBD5E1]">
              Выбери способ входа в лобби, инвентарь и симулятор кейсов
            </p>
            <div className="flex flex-col sm:flex-row items-center justify-center gap-3">
              <button
                onClick={() => setShowGoogleModal(true)}
                className="w-full sm:w-auto px-6 py-3.5 rounded-lg bg-white hover:bg-[#F1F5F9] text-[#0F172A] font-semibold text-sm inline-flex items-center justify-center gap-3 transition-colors cursor-pointer min-w-[230px]"
              >
                <span className="w-5 h-5 rounded-full bg-[#0F172A] text-white text-xs font-bold flex items-center justify-center">
                  G
                </span>
                Войти через Google
              </button>
              <button
                onClick={() => onLogin('guest', nick.trim() || 'Player_SO2', '')}
                className="w-full sm:w-auto px-6 py-3.5 rounded-lg bg-[#F5A623] hover:bg-[#FFB840] text-[#0C1016] font-semibold text-sm inline-flex items-center justify-center gap-2 transition-colors cursor-pointer min-w-[190px]"
              >
                <User className="w-4 h-4" />
                Играть гостем
              </button>
            </div>
            <p className="text-xs text-[#94A3B8]">
              Локальный профиль с сохранением в браузере (подключение облачного OAuth через Firebase временно недоступно)
            </p>
          </div>
        ) : (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              onLogin('google', nick.trim() || 'Player_SO2', email.trim() || 'player.so2@gmail.com');
            }}
            className="rounded-xl border border-[#2D394D] bg-[#0F141D]/95 p-5 text-left space-y-4"
          >
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-[#F1F5F9]">Вход в аккаунт Google</h2>
              <button
                type="button"
                onClick={() => setShowGoogleModal(false)}
                className="text-xs text-[#94A3B8] hover:text-[#F1F5F9] cursor-pointer"
              >
                Назад
              </button>
            </div>
            <div className="grid sm:grid-cols-2 gap-3">
              <label className="space-y-1">
                <span className="text-xs text-[#94A3B8]">Игровой ник</span>
                <input
                  value={nick}
                  onChange={(e) => setNick(e.target.value)}
                  maxLength={20}
                  className="w-full px-3 py-2.5 rounded-lg border border-[#2D394D] bg-[#090C11] text-sm text-[#F1F5F9] focus:outline-none focus:border-[#F5A623]"
                  placeholder="Player_SO2"
                />
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[#94A3B8]">Email аккаунта</span>
                <input
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className="w-full px-3 py-2.5 rounded-lg border border-[#2D394D] bg-[#090C11] text-sm text-[#F1F5F9] focus:outline-none focus:border-[#F5A623]"
                  placeholder="you@gmail.com"
                />
              </label>
            </div>
            <button
              type="submit"
              className="w-full py-3 rounded-lg bg-[#F5A623] hover:bg-[#FFB840] text-[#0C1016] text-sm font-semibold inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
            >
              <LogIn className="w-4 h-4" />
              Продолжить в главное меню
            </button>
          </form>
        )}
      </div>
    </div>
  );
};
