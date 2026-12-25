import React, { useMemo, useState } from 'react';
import { Layers, PackageOpen, Plus, ShoppingBag, Sparkles, Trash2, X } from 'lucide-react';
import {
  CASES,
  CaseDef,
  InvItem,
  RARITIES,
  SKINS,
  SkinDef,
  createInvItem,
  findSkin,
  fmtGold,
  getItemPrice,
  rollSkin,
} from '../game/data';
import { playCoin, playWin } from '../game/sound';
import { AppState } from '../game/store';
import { RouletteSpinner } from './RouletteSpinner';
import { WeaponSvg } from './WeaponSvg';

interface CaseSimulatorPanelProps {
  state: AppState;
  onUpdateState: (updater: (prev: AppState) => AppState) => void;
  onToast: (msg: string) => void;
  initialSubTab?: 'cases' | 'inventory' | 'contract' | 'market';
}

export const CaseSimulatorPanel: React.FC<CaseSimulatorPanelProps> = ({
  state,
  onUpdateState,
  onToast,
  initialSubTab = 'cases',
}) => {
  const [subTab, setSubTab] = useState<'cases' | 'inventory' | 'contract' | 'market'>(initialSubTab);
  const [selectedCase, setSelectedCase] = useState<CaseDef>(CASES[0]);
  const [spinning, setSpinning] = useState(false);
  const [spinRequestId, setSpinRequestId] = useState(0);
  const [pendingWinner, setPendingWinner] = useState<SkinDef | null>(null);
  const [revealModal, setRevealModal] = useState<{ item: InvItem; skin: SkinDef } | null>(null);
  const [invFilter, setInvFilter] = useState(-1);
  const [contractSelected, setContractSelected] = useState<string[]>([]);

  const invValue = useMemo(
    () => state.inventory.reduce((sum, it) => sum + getItemPrice(it), 0),
    [state.inventory]
  );

  const collectionSkins = useMemo(
    () => SKINS.filter((s) => s.collection === selectedCase.collection).slice().reverse(),
    [selectedCase.collection]
  );

  const filteredInv = useMemo(() => {
    const base =
      invFilter === -1
        ? state.inventory
        : state.inventory.filter((it) => RARITIES[findSkin(it.skinId).rarity].tier === invFilter);
    return [...base].sort((a, b) => getItemPrice(b) - getItemPrice(a));
  }, [state.inventory, invFilter]);

  const contractTier = useMemo(() => {
    if (contractSelected.length === 0) return -1;
    const f = state.inventory.find((it) => it.uid === contractSelected[0]);
    return f ? RARITIES[findSkin(f.skinId).rarity].tier : -1;
  }, [contractSelected, state.inventory]);

  const contractPool = useMemo(
    () =>
      state.inventory.filter((it) => {
        const tier = RARITIES[findSkin(it.skinId).rarity].tier;
        return tier <= 5 && (contractTier === -1 || tier === contractTier);
      }),
    [state.inventory, contractTier]
  );

  const marketSkins = useMemo(
    () => [...SKINS].filter((s) => RARITIES[s.rarity].tier >= 3).sort((a, b) => b.price - a.price),
    []
  );

  function addDrop(skin: SkinDef, deduct: number, countOpen: boolean): InvItem {
    const item = createInvItem(skin);
    const val = getItemPrice(item);
    onUpdateState((prev) => ({
      ...prev,
      gold: Math.round((prev.gold - deduct) * 100) / 100,
      opened: countOpen ? prev.opened + 1 : prev.opened,
      arcaneDrops: RARITIES[skin.rarity].tier >= 5 ? prev.arcaneDrops + 1 : prev.arcaneDrops,
      bestDropName:
        val > prev.bestDropValue ? `${item.statTrack ? 'ST ' : ''}${skin.weapon} | ${skin.name}` : prev.bestDropName,
      bestDropValue: val > prev.bestDropValue ? val : prev.bestDropValue,
      inventory: [item, ...prev.inventory],
    }));
    return item;
  }

  function openWithRoulette() {
    if (spinning) return;
    if (state.gold < selectedCase.price) {
      onToast('Недостаточно голды — нажми +100 G');
      return;
    }
    const winner = rollSkin(selectedCase);
    onUpdateState((prev) => ({
      ...prev,
      gold: Math.round((prev.gold - selectedCase.price) * 100) / 100,
    }));
    setSpinning(true);
    setPendingWinner(winner);
    setSpinRequestId((n) => n + 1);
  }

  function onSpinDone(winner: SkinDef) {
    setSpinning(false);
    const item = addDrop(winner, 0, true);
    playWin(RARITIES[winner.rarity].tier);
    setRevealModal({ item, skin: winner });
  }

  function openFast() {
    if (spinning) return;
    if (state.gold < selectedCase.price) {
      onToast('Недостаточно голды — нажми +100 G');
      return;
    }
    const winner = rollSkin(selectedCase);
    const item = addDrop(winner, selectedCase.price, true);
    playWin(RARITIES[winner.rarity].tier);
    setRevealModal({ item, skin: winner });
  }

  function sellItem(item: InvItem) {
    const val = getItemPrice(item);
    onUpdateState((prev) => ({
      ...prev,
      gold: Math.round((prev.gold + val) * 100) / 100,
      inventory: prev.inventory.filter((x) => x.uid !== item.uid),
    }));
    setContractSelected((prev) => prev.filter((id) => id !== item.uid));
    playCoin();
    setRevealModal(null);
    onToast(`Продано за ${fmtGold(val)}`);
  }

  function sellCheap() {
    const cheap = state.inventory.filter((it) => RARITIES[findSkin(it.skinId).rarity].tier <= 2);
    if (cheap.length === 0) {
      onToast('Нет обычных или редких скинов');
      return;
    }
    const sum = cheap.reduce((s, it) => s + getItemPrice(it), 0);
    const ids = new Set(cheap.map((it) => it.uid));
    onUpdateState((prev) => ({
      ...prev,
      gold: Math.round((prev.gold + sum) * 100) / 100,
      inventory: prev.inventory.filter((x) => !ids.has(x.uid)),
    }));
    setContractSelected((prev) => prev.filter((id) => !ids.has(id)));
    playCoin();
    onToast(`Продано ${cheap.length} шт. за ${fmtGold(sum)}`);
  }

  function craftContract() {
    if (contractSelected.length !== 10 || contractTier < 0) return;
    const nextTier = Math.min(6, contractTier + 1);
    const pool = SKINS.filter((s) => RARITIES[s.rarity].tier === nextTier);
    const reward = pool[Math.floor(Math.random() * pool.length)];
    const ids = new Set(contractSelected);
    const item = createInvItem(reward);
    const val = getItemPrice(item);
    onUpdateState((prev) => ({
      ...prev,
      arcaneDrops: RARITIES[reward.rarity].tier >= 5 ? prev.arcaneDrops + 1 : prev.arcaneDrops,
      bestDropName:
        val > prev.bestDropValue ? `${item.statTrack ? 'ST ' : ''}${reward.weapon} | ${reward.name}` : prev.bestDropName,
      bestDropValue: val > prev.bestDropValue ? val : prev.bestDropValue,
      inventory: [item, ...prev.inventory.filter((x) => !ids.has(x.uid))],
    }));
    setContractSelected([]);
    playWin(RARITIES[reward.rarity].tier);
    setRevealModal({ item, skin: reward });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-1 p-1 rounded-lg bg-[#111722] border border-[#253042] overflow-x-auto">
          {(
            [
              { id: 'cases', label: 'Кейсы и боксы', icon: PackageOpen },
              { id: 'inventory', label: `Инвентарь (${state.inventory.length})`, icon: Layers },
              { id: 'contract', label: 'Контракт 10→1', icon: Sparkles },
              { id: 'market', label: 'Рынок', icon: ShoppingBag },
            ] as const
          ).map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              onClick={() => !spinning && setSubTab(id)}
              className={`px-3.5 py-2 rounded-md text-xs sm:text-sm font-medium inline-flex items-center gap-1.5 whitespace-nowrap shrink-0 cursor-pointer ${
                subTab === id ? 'bg-[#F5A623] text-[#0C1016] font-semibold' : 'text-[#94A3B8] hover:text-[#F1F5F9]'
              }`}
            >
              <Icon className="w-4 h-4" />
              {label}
            </button>
          ))}
        </div>

        <button
          onClick={() => {
            onUpdateState((prev) => ({ ...prev, gold: Math.round((prev.gold + 100) * 100) / 100 }));
            playCoin();
            onToast('+100.00 G начислено');
          }}
          className="px-3.5 py-2 rounded-lg border border-[#253042] bg-[#111722] hover:border-[#F5A623] text-xs font-semibold text-[#F5A623] inline-flex items-center gap-1.5 cursor-pointer"
        >
          <Plus className="w-4 h-4" />
          Бонус 100 G
        </button>
      </div>

      {subTab === 'cases' && (
        <div className="space-y-6">
          <div className="rounded-xl border border-[#253042] bg-[#111722] p-5 space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="flex items-center gap-4">
                <img
                  src={selectedCase.image}
                  alt={selectedCase.title}
                  className="w-16 h-16 rounded-xl border border-[#253042] object-cover shrink-0"
                />
                <div>
                  <h3 className="text-2xl font-bold text-[#F1F5F9]" style={{ fontFamily: 'var(--font-display)' }}>
                    {selectedCase.title}
                  </h3>
                  <p className="text-xs text-[#94A3B8]">{selectedCase.subtitle}</p>
                </div>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <button
                  onClick={openWithRoulette}
                  disabled={spinning}
                  className="px-5 py-2.5 rounded-lg bg-[#F5A623] hover:bg-[#FFB840] disabled:opacity-60 text-[#0C1016] text-sm font-semibold font-mono tabular-nums cursor-pointer"
                >
                  {spinning ? 'Прокрутка...' : `Открыть · ${fmtGold(selectedCase.price)}`}
                </button>
                <button
                  onClick={openFast}
                  disabled={spinning}
                  className="px-4 py-2.5 rounded-lg border border-[#253042] bg-[#0C1016] text-sm font-medium text-[#F1F5F9] cursor-pointer"
                >
                  Быстро
                </button>
              </div>
            </div>

            <RouletteSpinner
              selectedCase={selectedCase}
              spinRequestId={spinRequestId}
              winner={pendingWinner}
              onSpinComplete={onSpinDone}
            />
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {collectionSkins.map((skin) => {
              const r = RARITIES[skin.rarity];
              return (
                <div
                  key={skin.id}
                  className="rounded-lg border border-[#253042] bg-[#111722] p-3"
                  style={{ borderBottomWidth: '3px', borderBottomColor: r.color }}
                >
                  <WeaponSvg skin={skin} className="w-full h-14 mb-2" />
                  <p className="text-sm font-semibold text-[#F1F5F9] truncate">{skin.name}</p>
                  <p className="text-xs truncate" style={{ color: r.color }}>
                    {skin.weapon} · {r.ruName}
                  </p>
                </div>
              );
            })}
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {CASES.map((c) => (
              <button
                key={c.id}
                onClick={() => !spinning && setSelectedCase(c)}
                className={`text-left rounded-xl border p-2.5 transition-colors cursor-pointer ${
                  c.id === selectedCase.id ? 'border-[#F5A623] bg-[#191E28]' : 'border-[#253042] bg-[#111722]'
                }`}
              >
                <img src={c.image} alt={c.title} className="w-full aspect-square rounded-lg object-cover mb-2" />
                <p className="text-sm font-semibold text-[#F1F5F9] truncate">{c.title}</p>
                <p className="text-xs font-mono text-[#94A3B8]">{fmtGold(c.price)}</p>
              </button>
            ))}
          </div>
        </div>
      )}

      {subTab === 'inventory' && (
        <div className="space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 rounded-xl border border-[#253042] bg-[#111722] p-4">
            <div>
              <p className="text-base font-semibold text-[#F1F5F9]">Скинов: {state.inventory.length}</p>
              <p className="text-xs font-mono text-[#F5A623]">Стоимость: {fmtGold(invValue)}</p>
            </div>
            <button
              onClick={sellCheap}
              className="px-4 py-2 rounded-lg border border-[#EF4444]/50 bg-[#2B1A1D] text-xs font-semibold text-[#FCA5A5] inline-flex items-center gap-1.5 cursor-pointer"
            >
              <Trash2 className="w-4 h-4" />
              Продать Common / Rare
            </button>
          </div>
          <div className="flex gap-1.5 overflow-x-auto pb-1">
            {[
              { t: -1, l: 'Все' },
              { t: 2, l: 'Rare' },
              { t: 3, l: 'Epic' },
              { t: 4, l: 'Legendary' },
              { t: 5, l: 'Arcane' },
              { t: 6, l: 'Ножи' },
            ].map((f) => (
              <button
                key={f.t}
                onClick={() => setInvFilter(f.t)}
                className={`px-3 py-1.5 rounded-md text-xs font-semibold cursor-pointer ${
                  invFilter === f.t ? 'bg-[#F5A623] text-[#0C1016]' : 'bg-[#111722] border border-[#253042] text-[#94A3B8]'
                }`}
              >
                {f.l}
              </button>
            ))}
          </div>
          {filteredInv.length === 0 ? (
            <div className="rounded-xl border border-[#253042] bg-[#111722] py-14 text-center text-sm text-[#94A3B8]">
              Инвентарь пуст — открой кейс или забери награду в 3D-матче.
            </div>
          ) : (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              {filteredInv.map((item) => {
                const skin = findSkin(item.skinId);
                const r = RARITIES[skin.rarity];
                return (
                  <div
                    key={item.uid}
                    className="rounded-xl border border-[#253042] bg-[#111722] p-3 space-y-2"
                    style={{ borderBottomWidth: '3px', borderBottomColor: r.color }}
                  >
                    <button onClick={() => setRevealModal({ item, skin })} className="w-full text-left cursor-pointer">
                      <WeaponSvg skin={skin} className="w-full h-14 mb-1.5" />
                      <p className="text-sm font-semibold text-[#F1F5F9] truncate">
                        {item.statTrack ? 'ST ' : ''}
                        {skin.name}
                      </p>
                      <p className="text-xs truncate" style={{ color: r.color }}>
                        {skin.weapon} · {r.ruName}
                      </p>
                    </button>
                    <button
                      onClick={() => sellItem(item)}
                      className="w-full py-1.5 rounded bg-[#0C1016] border border-[#253042] hover:border-[#F5A623] text-xs font-mono text-[#F5A623] cursor-pointer"
                    >
                      {fmtGold(getItemPrice(item))}
                    </button>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {subTab === 'contract' && (
        <div className="space-y-4">
          <div className="rounded-xl border border-[#253042] bg-[#111722] p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <p className="text-sm text-[#CBD5E1]">
              Выбери 10 скинов одной редкости для крафта. Выбрано:{' '}
              <span className="font-mono text-[#F5A623]">{contractSelected.length}/10</span>
            </p>
            <button
              onClick={craftContract}
              disabled={contractSelected.length !== 10}
              className="px-4 py-2.5 rounded-lg bg-[#F5A623] disabled:bg-[#1E2633] disabled:text-[#64748B] text-[#0C1016] text-sm font-semibold cursor-pointer"
            >
              Скрафтить
            </button>
          </div>
          {contractPool.length === 0 ? (
            <div className="rounded-xl border border-[#253042] bg-[#111722] py-14 text-center text-sm text-[#94A3B8]">
              Нет подходящих скинов для контракта.
            </div>
          ) : (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              {contractPool.map((item) => {
                const skin = findSkin(item.skinId);
                const sel = contractSelected.includes(item.uid);
                return (
                  <button
                    key={item.uid}
                    onClick={() =>
                      setContractSelected((prev) =>
                        prev.includes(item.uid) ? prev.filter((id) => id !== item.uid) : prev.length < 10 ? [...prev, item.uid] : prev
                      )
                    }
                    className={`text-left rounded-xl border p-3 cursor-pointer ${
                      sel ? 'border-[#F5A623] bg-[#262015]' : 'border-[#253042] bg-[#111722]'
                    }`}
                  >
                    <WeaponSvg skin={skin} className="w-full h-12 mb-1.5" />
                    <p className="text-xs font-semibold text-[#F1F5F9] truncate">{skin.weapon} | {skin.name}</p>
                    <p className="text-[11px]" style={{ color: RARITIES[skin.rarity].color }}>
                      {RARITIES[skin.rarity].ruName}
                    </p>
                  </button>
                );
              })}
            </div>
          )}
        </div>
      )}

      {subTab === 'market' && (
        <div className="divide-y divide-[#253042] rounded-xl border border-[#253042] bg-[#111722] overflow-hidden">
          {marketSkins.map((skin) => (
            <div key={skin.id} className="flex items-center justify-between gap-4 px-4 py-3">
              <div className="flex items-center gap-3 min-w-0">
                <div className="w-20 shrink-0">
                  <WeaponSvg skin={skin} className="w-full h-10" />
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-[#F1F5F9] truncate">{skin.weapon} | {skin.name}</p>
                  <p className="text-xs" style={{ color: RARITIES[skin.rarity].color }}>
                    {skin.collection} · {RARITIES[skin.rarity].ruName}
                  </p>
                </div>
              </div>
              <button
                onClick={() => {
                  if (state.gold < skin.price) {
                    onToast('Недостаточно голды');
                    return;
                  }
                  const item = addDrop(skin, skin.price, false);
                  playWin(RARITIES[skin.rarity].tier);
                  setRevealModal({ item, skin });
                }}
                className="px-4 py-2 rounded-lg border border-[#253042] bg-[#0C1016] hover:border-[#F5A623] text-xs font-mono text-[#F5A623] cursor-pointer whitespace-nowrap shrink-0"
              >
                {fmtGold(skin.price)}
              </button>
            </div>
          ))}
        </div>
      )}

      {revealModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4">
          <div
            className="relative w-full max-w-md rounded-2xl border bg-[#131923] p-6 text-center space-y-4"
            style={{ borderColor: RARITIES[revealModal.skin.rarity].color }}
          >
            <button
              onClick={() => setRevealModal(null)}
              aria-label="Закрыть"
              className="absolute top-4 right-4 p-1.5 text-[#94A3B8] hover:text-[#F1F5F9] cursor-pointer"
            >
              <X className="w-5 h-5" />
            </button>
            <p className="text-sm font-semibold" style={{ color: RARITIES[revealModal.skin.rarity].color }}>
              {RARITIES[revealModal.skin.rarity].ruName}
              {revealModal.item.statTrack ? ' · StatTrack' : ''}
            </p>
            <h3 className="text-3xl font-bold text-[#F1F5F9]" style={{ fontFamily: 'var(--font-display)' }}>
              {revealModal.skin.weapon} | {revealModal.skin.name}
            </h3>
            <div className="py-5 rounded-xl bg-[#0C1016] border border-[#253042]">
              <WeaponSvg skin={revealModal.skin} className="w-full h-24" />
            </div>
            <p className="text-xs font-mono text-[#94A3B8]">
              {revealModal.skin.collection} · Float {revealModal.item.wear.toFixed(4)}
            </p>
            <p className="text-2xl font-mono font-bold text-[#F5A623]">
              {fmtGold(getItemPrice(revealModal.item))}
            </p>
            <div className="grid grid-cols-2 gap-3">
              <button
                onClick={() => setRevealModal(null)}
                className="py-2.5 rounded-lg border border-[#253042] bg-[#171E2A] text-sm font-semibold text-[#F1F5F9] cursor-pointer"
              >
                В инвентарь
              </button>
              <button
                onClick={() => sellItem(revealModal.item)}
                className="py-2.5 rounded-lg bg-[#F5A623] text-sm font-semibold text-[#0C1016] cursor-pointer"
              >
                Продать
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
