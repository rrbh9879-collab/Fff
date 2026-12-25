import React, { useState } from 'react';
import { Copy, Play, Plus, RefreshCw, Shield, Trash2, UserPlus, Users } from 'lucide-react';
import { GAME_MODES, MAPS } from '../game/maps';
import { FriendItem, LobbyConfig, randomCode, randomPlayerId } from '../game/store';
import { MEDIA } from '../game/assets';

interface SocialPanelProps {
  friends: FriendItem[];
  lobby: LobbyConfig;
  onUpdateFriends: (next: FriendItem[]) => void;
  onUpdateLobby: (next: LobbyConfig) => void;
  onStartMatch: (mapId: string, modeId: LobbyConfig['modeId']) => void;
  onToast: (msg: string) => void;
}

export const SocialPanel: React.FC<SocialPanelProps> = ({
  friends,
  lobby,
  onUpdateFriends,
  onUpdateLobby,
  onStartMatch,
  onToast,
}) => {
  const [friendQuery, setFriendQuery] = useState('');
  const [joinCode, setJoinCode] = useState('');

  const selectedMap = MAPS.find((m) => m.id === lobby.mapId) ?? MAPS[0];
  const selectedMode = GAME_MODES.find((m) => m.id === lobby.modeId) ?? GAME_MODES[0];

  function addFriend(e: React.FormEvent) {
    e.preventDefault();
    const val = friendQuery.trim();
    if (!val) return;
    if (friends.some((f) => f.nickname.toLowerCase() === val.toLowerCase())) {
      onToast('Игрок уже в друзьях');
      return;
    }
    const next: FriendItem = {
      id: randomPlayerId(),
      nickname: val.slice(0, 18),
      rank: 'Gold II',
      status: 'online',
      avatar: friends.length % 2 === 0 ? MEDIA.operatorCT : MEDIA.operatorT,
    };
    onUpdateFriends([next, ...friends]);
    setFriendQuery('');
    onToast(`${next.nickname} добавлен в друзья`);
  }

  function inviteFriend(f: FriendItem) {
    if (lobby.members.some((m) => m.id === f.id)) {
      onToast(`${f.nickname} уже в лобби`);
      return;
    }
    if (lobby.members.length >= lobby.maxPlayers) {
      onToast('Лобби заполнено');
      return;
    }
    const ctCount = lobby.members.filter((m) => m.team === 'CT').length;
    const tCount = lobby.members.filter((m) => m.team === 'T').length;
    onUpdateLobby({
      ...lobby,
      members: [
        ...lobby.members,
        { id: f.id, nickname: f.nickname, team: ctCount <= tCount ? 'CT' : 'T', ready: true },
      ],
    });
    onToast(`${f.nickname} приглашён в лобби`);
  }

  function switchTeam(memberId: string) {
    onUpdateLobby({
      ...lobby,
      members: lobby.members.map((m) =>
        m.id === memberId ? { ...m, team: m.team === 'CT' ? 'T' : 'CT' } : m
      ),
    });
  }

  function removeMember(memberId: string) {
    onUpdateLobby({
      ...lobby,
      members: lobby.members.filter((m) => m.id !== memberId),
    });
  }

  const ctMembers = lobby.members.filter((m) => m.team === 'CT');
  const tMembers = lobby.members.filter((m) => m.team === 'T');

  return (
    <div className="grid lg:grid-cols-12 gap-6">
      {/* Lobby Creator & Squad */}
      <div className="lg:col-span-8 space-y-6">
        <div className="rounded-2xl border border-[#253042] bg-[#111722] p-5 space-y-5">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-[#253042] pb-4">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <Users className="w-5 h-5 text-[#F5A623]" />
                <h2 className="text-lg font-semibold text-[#F1F5F9]">{lobby.name}</h2>
              </div>
              <p className="text-xs text-[#94A3B8]">
                Код лобби:{' '}
                <button
                  onClick={() => {
                    navigator.clipboard?.writeText(lobby.code).catch(() => {});
                    onToast(`Код ${lobby.code} скопирован`);
                  }}
                  className="font-mono text-[#F5A623] inline-flex items-center gap-1 cursor-pointer"
                >
                  {lobby.code}
                  <Copy className="w-3 h-3" />
                </button>
                {' · '}
                {lobby.members.length}/{lobby.maxPlayers} игроков
              </p>
            </div>
            <div className="flex items-center gap-2">
              <button
                onClick={() => {
                  onUpdateLobby({ ...lobby, code: randomCode() });
                  onToast('Создан новый код лобби');
                }}
                className="px-3 py-2 rounded-lg border border-[#253042] bg-[#0C1016] text-xs font-medium text-[#CBD5E1] inline-flex items-center gap-1.5 cursor-pointer"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                Новый код
              </button>
              <button
                onClick={() => onStartMatch(lobby.mapId, lobby.modeId)}
                className="px-5 py-2.5 rounded-lg bg-[#F5A623] hover:bg-[#FFB840] text-[#0C1016] text-sm font-semibold inline-flex items-center gap-2 cursor-pointer"
              >
                <Play className="w-4 h-4 fill-current" />
                Запустить матч
              </button>
            </div>
          </div>

          {/* Match settings */}
          <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-3">
            <label className="space-y-1">
              <span className="text-xs text-[#94A3B8]">Название лобби</span>
              <input
                value={lobby.name}
                onChange={(e) => onUpdateLobby({ ...lobby, name: e.target.value })}
                className="w-full px-3 py-2 rounded-lg border border-[#253042] bg-[#0C1016] text-xs text-[#F1F5F9]"
              />
            </label>
            <label className="space-y-1">
              <span className="text-xs text-[#94A3B8]">Режим</span>
              <select
                value={lobby.modeId}
                onChange={(e) =>
                  onUpdateLobby({ ...lobby, modeId: e.target.value as LobbyConfig['modeId'] })
                }
                className="w-full px-3 py-2 rounded-lg border border-[#253042] bg-[#0C1016] text-xs text-[#F1F5F9]"
              >
                {GAME_MODES.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.title}
                  </option>
                ))}
              </select>
            </label>
            <label className="space-y-1">
              <span className="text-xs text-[#94A3B8]">Карта</span>
              <select
                value={lobby.mapId}
                onChange={(e) => onUpdateLobby({ ...lobby, mapId: e.target.value })}
                className="w-full px-3 py-2 rounded-lg border border-[#253042] bg-[#0C1016] text-xs text-[#F1F5F9]"
              >
                {MAPS.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.name}
                  </option>
                ))}
              </select>
            </label>
            <label className="space-y-1">
              <span className="text-xs text-[#94A3B8]">Раунд (сек.)</span>
              <input
                type="number"
                min={30}
                max={300}
                value={lobby.roundTime}
                onChange={(e) => onUpdateLobby({ ...lobby, roundTime: Number(e.target.value) || 120 })}
                className="w-full px-3 py-2 rounded-lg border border-[#253042] bg-[#0C1016] text-xs font-mono text-[#F1F5F9]"
              />
            </label>
          </div>

          <div className="flex flex-wrap items-center gap-5 text-xs text-[#CBD5E1]">
            <label className="inline-flex items-center gap-2 cursor-pointer">
              <input
                type="checkbox"
                checked={lobby.privateRoom}
                onChange={(e) => onUpdateLobby({ ...lobby, privateRoom: e.target.checked })}
                className="accent-[#F5A623]"
              />
              Приватное лобби (только по коду)
            </label>
            <label className="inline-flex items-center gap-2 cursor-pointer">
              <input
                type="checkbox"
                checked={lobby.friendlyFire}
                onChange={(e) => onUpdateLobby({ ...lobby, friendlyFire: e.target.checked })}
                className="accent-[#F5A623]"
              />
              Огонь по своим
            </label>
          </div>

          {/* Selected map preview strip */}
          <div className="relative h-32 rounded-xl overflow-hidden border border-[#253042]">
            <img src={selectedMap.image} alt={selectedMap.name} className="w-full h-full object-cover" />
            <div className="absolute inset-0 bg-gradient-to-r from-[#0C1016]/90 via-[#0C1016]/50 to-transparent flex items-center px-5">
              <div>
                <p className="text-xs text-[#F5A623]">{selectedMode.title}</p>
                <p className="text-2xl font-bold text-[#F1F5F9]" style={{ fontFamily: 'var(--font-display)' }}>
                  {selectedMap.name}
                </p>
                <p className="text-xs text-[#CBD5E1]">{selectedMap.desc}</p>
              </div>
            </div>
          </div>

          {/* Teams CT / T */}
          <div className="grid sm:grid-cols-2 gap-4">
            {[
              { side: 'CT' as const, title: 'Спецназ (CT)', color: '#60A5FA', members: ctMembers },
              { side: 'T' as const, title: 'Террористы (T)', color: '#F5A623', members: tMembers },
            ].map((team) => (
              <div key={team.side} className="rounded-xl border border-[#253042] bg-[#0C1016] p-3.5 space-y-2">
                <div className="flex items-center justify-between text-xs font-semibold" style={{ color: team.color }}>
                  <span className="inline-flex items-center gap-1.5">
                    <Shield className="w-3.5 h-3.5" />
                    {team.title}
                  </span>
                  <span className="font-mono">{team.members.length}/5</span>
                </div>
                {team.members.map((m) => (
                  <div
                    key={m.id}
                    className="flex items-center justify-between gap-2 px-3 py-2 rounded-lg bg-[#131923] border border-[#253042] text-xs"
                  >
                    <span className="font-medium text-[#F1F5F9] truncate">{m.nickname}</span>
                    <div className="flex items-center gap-1.5">
                      <button
                        onClick={() => switchTeam(m.id)}
                        className="px-2 py-0.5 rounded border border-[#253042] text-[11px] text-[#CBD5E1] hover:border-[#F5A623] cursor-pointer"
                      >
                        Смена
                      </button>
                      {lobby.members.length > 1 && (
                        <button
                          onClick={() => removeMember(m.id)}
                          aria-label="Удалить"
                          className="p-1 text-[#94A3B8] hover:text-[#EF4444] cursor-pointer"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      )}
                    </div>
                  </div>
                ))}
                <button
                  onClick={() =>
                    onUpdateLobby({
                      ...lobby,
                      members: [
                        ...lobby.members,
                        {
                          id: `bot_${Date.now()}`,
                          nickname: `Bot_${team.side}_${team.members.length + 1}`,
                          team: team.side,
                          ready: true,
                          isBot: true,
                        },
                      ],
                    })
                  }
                  disabled={team.members.length >= 5}
                  className="w-full py-1.5 rounded-lg border border-dashed border-[#2F3C52] text-[11px] text-[#94A3B8] hover:text-[#F1F5F9] disabled:opacity-40 inline-flex items-center justify-center gap-1 cursor-pointer"
                >
                  <Plus className="w-3.5 h-3.5" />
                  Добавить бота
                </button>
              </div>
            ))}
          </div>
        </div>

        {/* Join by code */}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!joinCode.trim()) return;
            onUpdateLobby({ ...lobby, code: joinCode.trim().toUpperCase().slice(0, 6) });
            setJoinCode('');
            onToast('Подключено к лобби');
          }}
          className="rounded-xl border border-[#253042] bg-[#111722] p-4 flex items-center gap-3"
        >
          <input
            value={joinCode}
            onChange={(e) => setJoinCode(e.target.value)}
            placeholder="Ввести код лобби (например SO2WIN)"
            className="flex-1 px-3 py-2 rounded-lg border border-[#253042] bg-[#0C1016] text-sm font-mono uppercase text-[#F1F5F9]"
          />
          <button
            type="submit"
            className="px-4 py-2 rounded-lg border border-[#324056] bg-[#171E2A] hover:border-[#F5A623] text-sm font-medium text-[#F1F5F9] cursor-pointer"
          >
            Войти
          </button>
        </form>
      </div>

      {/* Friends list */}
      <div className="lg:col-span-4 rounded-2xl border border-[#253042] bg-[#111722] p-5 space-y-4 h-fit">
        <div className="flex items-center justify-between">
          <h3 className="text-base font-semibold text-[#F1F5F9]">Друзья ({friends.length})</h3>
          <span className="text-xs text-[#94A3B8]">В сети: {friends.filter((f) => f.status !== 'offline').length}</span>
        </div>

        <form onSubmit={addFriend} className="flex gap-2">
          <input
            value={friendQuery}
            onChange={(e) => setFriendQuery(e.target.value)}
            placeholder="Ник или ID игрока"
            className="flex-1 px-3 py-2 rounded-lg border border-[#253042] bg-[#0C1016] text-xs text-[#F1F5F9]"
          />
          <button
            type="submit"
            aria-label="Добавить друга"
            className="px-3 py-2 rounded-lg bg-[#F5A623] text-[#0C1016] cursor-pointer"
          >
            <UserPlus className="w-4 h-4" />
          </button>
        </form>

        <div className="space-y-2.5">
          {friends.map((f) => (
            <div
              key={f.id}
              className="flex items-center justify-between gap-2 p-2.5 rounded-xl border border-[#253042] bg-[#0C1016]"
            >
              <div className="flex items-center gap-2.5 min-w-0">
                <img
                  src={f.avatar}
                  alt={f.nickname}
                  className="w-10 h-10 rounded-lg object-cover object-top border border-[#253042] shrink-0"
                />
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-[#F1F5F9] truncate">{f.nickname}</p>
                  <p className="text-[11px] text-[#94A3B8]">
                    {f.rank} · {f.status === 'online' ? 'В сети' : f.status === 'lobby' ? 'В лобби' : 'Не в сети'}
                  </p>
                </div>
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <button
                  onClick={() => inviteFriend(f)}
                  className="px-2.5 py-1.5 rounded-md bg-[#171E2A] border border-[#253042] hover:border-[#F5A623] text-[11px] font-medium text-[#F5A623] cursor-pointer"
                >
                  Звать
                </button>
                <button
                  onClick={() => onUpdateFriends(friends.filter((x) => x.id !== f.id))}
                  aria-label="Удалить друга"
                  className="p-1.5 text-[#94A3B8] hover:text-[#EF4444] cursor-pointer"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
