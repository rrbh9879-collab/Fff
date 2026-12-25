import React, { useState } from 'react';
import { Copy, LogOut, RotateCcw, Volume2, VolumeX } from 'lucide-react';
import { AppSettings, UserProfile } from '../game/store';
import { MEDIA } from '../game/assets';

interface SettingsPanelProps {
  settings: AppSettings;
  profile: UserProfile;
  onChangeSettings: (next: AppSettings) => void;
  onChangeNickname: (nick: string) => void;
  onSignOut: () => void;
  onResetProgress: () => void;
  onToast: (msg: string) => void;
}

type SettingsTab = 'video' | 'controls' | 'audio' | 'account';

const CROSSHAIR_COLORS = ['#4ADE80', '#F5A623', '#EF4444', '#38BDF8', '#FFFFFF', '#E879F9'];

export const SettingsPanel: React.FC<SettingsPanelProps> = ({
  settings,
  profile,
  onChangeSettings,
  onChangeNickname,
  onSignOut,
  onResetProgress,
  onToast,
}) => {
  const [tab, setTab] = useState<SettingsTab>('controls');
  const [nickInput, setNickInput] = useState(profile.nickname);
  const ch = settings.crosshair;

  return (
    <div className="space-y-6">
      <div className="flex items-center gap-1 p-1 rounded-lg bg-[#111722] border border-[#253042] w-fit overflow-x-auto">
        {(
          [
            { id: 'controls', label: 'Управление и прицел' },
            { id: 'video', label: 'Видео' },
            { id: 'audio', label: 'Звук' },
            { id: 'account', label: 'Аккаунт' },
          ] as const
        ).map((t) => (
          <button
            key={t.id}
            onClick={() => setTab(t.id)}
            className={`px-4 py-2 rounded-md text-sm font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
              tab === t.id
                ? 'bg-[#F5A623] text-[#0C1016] font-semibold'
                : 'text-[#94A3B8] hover:text-[#F1F5F9]'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {tab === 'controls' && (
        <div className="grid lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 rounded-xl border border-[#253042] bg-[#111722] p-6 space-y-5">
            <h3 className="text-lg font-semibold text-[#F1F5F9]">Чувствительность и прицел</h3>

            <label className="block space-y-2">
              <div className="flex justify-between text-sm">
                <span className="text-[#CBD5E1]">Чувствительность мыши</span>
                <span className="font-mono tabular-nums text-[#F5A623]">{settings.sensitivity.toFixed(2)}</span>
              </div>
              <input
                type="range"
                min={0.3}
                max={3.0}
                step={0.05}
                value={settings.sensitivity}
                onChange={(e) =>
                  onChangeSettings({ ...settings, sensitivity: parseFloat(e.target.value) })
                }
                className="w-full accent-[#F5A623]"
              />
            </label>

            <label className="flex items-center justify-between py-2 border-y border-[#253042] text-sm">
              <span className="text-[#CBD5E1]">Инверсия оси Y</span>
              <input
                type="checkbox"
                checked={settings.invertY}
                onChange={(e) => onChangeSettings({ ...settings, invertY: e.target.checked })}
                className="w-4 h-4 accent-[#F5A623]"
              />
            </label>

            <div className="space-y-2">
              <span className="text-sm text-[#CBD5E1]">Тип прицела</span>
              <div className="grid grid-cols-3 gap-2">
                {(
                  [
                    { id: 'cross', label: 'Крест' },
                    { id: 'dynamic', label: 'Динамичный' },
                    { id: 'dot', label: 'Точка' },
                  ] as const
                ).map((s) => (
                  <button
                    key={s.id}
                    onClick={() =>
                      onChangeSettings({ ...settings, crosshair: { ...ch, style: s.id } })
                    }
                    className={`py-2 rounded-lg text-xs font-semibold border transition-colors cursor-pointer ${
                      ch.style === s.id
                        ? 'border-[#F5A623] bg-[#262015] text-[#F5A623]'
                        : 'border-[#253042] bg-[#0C1016] text-[#94A3B8]'
                    }`}
                  >
                    {s.label}
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-2">
              <span className="text-sm text-[#CBD5E1]">Цвет прицела</span>
              <div className="flex items-center gap-2.5">
                {CROSSHAIR_COLORS.map((col) => (
                  <button
                    key={col}
                    onClick={() =>
                      onChangeSettings({ ...settings, crosshair: { ...ch, color: col } })
                    }
                    aria-label={col}
                    className={`w-8 h-8 rounded-lg border-2 cursor-pointer ${
                      ch.color === col ? 'border-white scale-105' : 'border-[#253042]'
                    }`}
                    style={{ backgroundColor: col }}
                  />
                ))}
              </div>
            </div>

            <div className="grid sm:grid-cols-3 gap-4">
              <label className="space-y-1">
                <span className="text-xs text-[#94A3B8]">Размер: {ch.size}</span>
                <input
                  type="range"
                  min={4}
                  max={20}
                  value={ch.size}
                  onChange={(e) =>
                    onChangeSettings({
                      ...settings,
                      crosshair: { ...ch, size: Number(e.target.value) },
                    })
                  }
                  className="w-full accent-[#F5A623]"
                />
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[#94A3B8]">Зазор: {ch.gap}</span>
                <input
                  type="range"
                  min={0}
                  max={12}
                  value={ch.gap}
                  onChange={(e) =>
                    onChangeSettings({
                      ...settings,
                      crosshair: { ...ch, gap: Number(e.target.value) },
                    })
                  }
                  className="w-full accent-[#F5A623]"
                />
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[#94A3B8]">Толщина: {ch.thickness}</span>
                <input
                  type="range"
                  min={1}
                  max={5}
                  value={ch.thickness}
                  onChange={(e) =>
                    onChangeSettings({
                      ...settings,
                      crosshair: { ...ch, thickness: Number(e.target.value) },
                    })
                  }
                  className="w-full accent-[#F5A623]"
                />
              </label>
            </div>
          </div>

          {/* Live crosshair preview over Sandstone */}
          <div className="lg:col-span-5 rounded-xl border border-[#253042] bg-[#111722] p-5 space-y-3">
            <h3 className="text-sm font-semibold text-[#F1F5F9]">Превью прицела (применяется в 3D-бою)</h3>
            <div className="relative h-64 rounded-xl overflow-hidden border border-[#253042]">
              <img
                src={MEDIA.mapSandstone}
                alt="Фон Sandstone"
                className="w-full h-full object-cover"
              />
              <div className="absolute inset-0 flex items-center justify-center">
                {ch.style === 'dot' ? (
                  <div
                    className="rounded-full"
                    style={{
                      width: ch.thickness + 4,
                      height: ch.thickness + 4,
                      backgroundColor: ch.color,
                    }}
                  />
                ) : (
                  <div className="relative">
                    <div
                      style={{
                        position: 'absolute',
                        left: -ch.thickness / 2,
                        bottom: ch.gap,
                        width: ch.thickness,
                        height: ch.size,
                        backgroundColor: ch.color,
                      }}
                    />
                    <div
                      style={{
                        position: 'absolute',
                        left: -ch.thickness / 2,
                        top: ch.gap,
                        width: ch.thickness,
                        height: ch.size,
                        backgroundColor: ch.color,
                      }}
                    />
                    <div
                      style={{
                        position: 'absolute',
                        top: -ch.thickness / 2,
                        right: ch.gap,
                        height: ch.thickness,
                        width: ch.size,
                        backgroundColor: ch.color,
                      }}
                    />
                    <div
                      style={{
                        position: 'absolute',
                        top: -ch.thickness / 2,
                        left: ch.gap,
                        height: ch.thickness,
                        width: ch.size,
                        backgroundColor: ch.color,
                      }}
                    />
                  </div>
                )}
              </div>
            </div>
            <p className="text-xs text-[#94A3B8]">
              Клавиши в 3D-арене: WASD — бег, мышь — обзор, ЛКМ — огонь, R — перезарядка, Space — прыжок, 1–4 — оружие.
            </p>
          </div>
        </div>
      )}

      {tab === 'video' && (
        <div className="rounded-xl border border-[#253042] bg-[#111722] p-6 max-w-2xl space-y-5">
          <h3 className="text-lg font-semibold text-[#F1F5F9]">Графика и отображение</h3>
          <div className="space-y-2">
            <span className="text-sm text-[#CBD5E1]">Целевой лимит FPS</span>
            <div className="grid grid-cols-3 gap-2">
              {([30, 60, 120] as const).map((fps) => (
                <button
                  key={fps}
                  onClick={() => onChangeSettings({ ...settings, fpsCap: fps })}
                  className={`py-2.5 rounded-lg text-sm font-mono border cursor-pointer ${
                    settings.fpsCap === fps
                      ? 'border-[#F5A623] bg-[#262015] text-[#F5A623]'
                      : 'border-[#253042] bg-[#0C1016] text-[#94A3B8]'
                  }`}
                >
                  {fps} FPS
                </button>
              ))}
            </div>
          </div>

          <label className="block space-y-2">
            <div className="flex justify-between text-sm">
              <span className="text-[#CBD5E1]">Угол обзора (FOV)</span>
              <span className="font-mono tabular-nums text-[#F5A623]">{settings.fov}°</span>
            </div>
            <input
              type="range"
              min={60}
              max={105}
              value={settings.fov}
              onChange={(e) => onChangeSettings({ ...settings, fov: Number(e.target.value) })}
              className="w-full accent-[#F5A623]"
            />
          </label>

          <label className="flex items-center justify-between py-2 border-t border-[#253042] text-sm">
            <span className="text-[#CBD5E1]">Динамические тени на 3D-арене</span>
            <input
              type="checkbox"
              checked={settings.shadows}
              onChange={(e) => onChangeSettings({ ...settings, shadows: e.target.checked })}
              className="w-4 h-4 accent-[#F5A623]"
            />
          </label>
        </div>
      )}

      {tab === 'audio' && (
        <div className="rounded-xl border border-[#253042] bg-[#111722] p-6 max-w-2xl space-y-5">
          <div className="flex items-center justify-between">
            <h3 className="text-lg font-semibold text-[#F1F5F9]">Звук</h3>
            <button
              onClick={() => onChangeSettings({ ...settings, muted: !settings.muted })}
              className="px-3.5 py-2 rounded-lg border border-[#253042] bg-[#0C1016] text-xs font-semibold text-[#F1F5F9] inline-flex items-center gap-2 cursor-pointer"
            >
              {settings.muted ? <VolumeX className="w-4 h-4 text-[#EF4444]" /> : <Volume2 className="w-4 h-4 text-[#4ADE80]" />}
              {settings.muted ? 'Звук выкл.' : 'Звук вкл.'}
            </button>
          </div>
          <label className="block space-y-2">
            <div className="flex justify-between text-sm">
              <span className="text-[#CBD5E1]">Общая громкость</span>
              <span className="font-mono tabular-nums text-[#F5A623]">
                {Math.round(settings.masterVolume * 100)}%
              </span>
            </div>
            <input
              type="range"
              min={0}
              max={1}
              step={0.05}
              value={settings.masterVolume}
              onChange={(e) =>
                onChangeSettings({ ...settings, masterVolume: parseFloat(e.target.value) })
              }
              className="w-full accent-[#F5A623]"
            />
          </label>
          <label className="block space-y-2">
            <div className="flex justify-between text-sm">
              <span className="text-[#CBD5E1]">Громкость эффектов и выстрелов</span>
              <span className="font-mono tabular-nums text-[#F5A623]">
                {Math.round(settings.sfxVolume * 100)}%
              </span>
            </div>
            <input
              type="range"
              min={0}
              max={1}
              step={0.05}
              value={settings.sfxVolume}
              onChange={(e) =>
                onChangeSettings({ ...settings, sfxVolume: parseFloat(e.target.value) })
              }
              className="w-full accent-[#F5A623]"
            />
          </label>
        </div>
      )}

      {tab === 'account' && (
        <div className="rounded-xl border border-[#253042] bg-[#111722] p-6 max-w-2xl space-y-5">
          <h3 className="text-lg font-semibold text-[#F1F5F9]">Профиль игрока</h3>
          <div className="flex items-center gap-4">
            <img
              src={profile.avatar}
              alt={profile.nickname}
              className="w-16 h-16 rounded-xl border border-[#F5A623]/40 object-cover"
            />
            <div className="space-y-1">
              <p className="font-semibold text-[#F1F5F9]">{profile.nickname}</p>
              <p className="text-xs text-[#94A3B8]">
                {profile.provider === 'google' ? `Google: ${profile.email}` : 'Гостевой вход'} · {profile.rank}
              </p>
              <button
                onClick={() => {
                  navigator.clipboard?.writeText(profile.id).catch(() => {});
                  onToast(`ID ${profile.id} скопирован`);
                }}
                className="text-xs font-mono text-[#F5A623] inline-flex items-center gap-1.5 cursor-pointer"
              >
                ID: {profile.id}
                <Copy className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>

          <div className="flex gap-2">
            <input
              value={nickInput}
              onChange={(e) => setNickInput(e.target.value)}
              maxLength={20}
              className="flex-1 px-3 py-2.5 rounded-lg border border-[#253042] bg-[#0C1016] text-sm text-[#F1F5F9] focus:outline-none focus:border-[#F5A623]"
            />
            <button
              onClick={() => {
                if (nickInput.trim()) {
                  onChangeNickname(nickInput.trim());
                  onToast('Никнейм обновлён');
                }
              }}
              className="px-4 py-2.5 rounded-lg bg-[#F5A623] text-[#0C1016] text-sm font-semibold cursor-pointer"
            >
              Сохранить
            </button>
          </div>

          <div className="flex flex-wrap gap-3 pt-2 border-t border-[#253042]">
            <button
              onClick={onSignOut}
              className="px-4 py-2.5 rounded-lg border border-[#253042] bg-[#0C1016] hover:border-[#F5A623] text-sm font-medium text-[#F1F5F9] inline-flex items-center gap-2 cursor-pointer"
            >
              <LogOut className="w-4 h-4" />
              Выйти на экран входа
            </button>
            <button
              onClick={onResetProgress}
              className="px-4 py-2.5 rounded-lg border border-[#EF4444]/50 bg-[#2B1A1D] hover:bg-[#3A2025] text-sm font-medium text-[#FCA5A5] inline-flex items-center gap-2 cursor-pointer"
            >
              <RotateCcw className="w-4 h-4" />
              Сбросить прогресс
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
