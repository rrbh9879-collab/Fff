let audioCtx: AudioContext | null = null;
let globalVolume = 0.7;
let globalMuted = false;

export function setAudioConfig(volume: number, muted: boolean) {
  globalVolume = Math.max(0, Math.min(1, volume));
  globalMuted = muted;
}

function getCtx(): AudioContext | null {
  if (globalMuted || globalVolume <= 0.01 || typeof window === 'undefined') return null;
  if (!audioCtx) {
    const Ctor =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (Ctor) audioCtx = new Ctor();
  }
  if (audioCtx && audioCtx.state === 'suspended') {
    audioCtx.resume().catch(() => {});
  }
  return audioCtx;
}

function beep(freq: number, duration: number, volume = 0.08, delay = 0, type: OscillatorType = 'sine') {
  const ctx = getCtx();
  if (!ctx) return;
  const now = ctx.currentTime + delay;
  const osc = ctx.createOscillator();
  const gain = ctx.createGain();
  osc.type = type;
  osc.frequency.setValueAtTime(freq, now);
  const v = Math.max(0.0005, volume * globalVolume);
  gain.gain.setValueAtTime(0.0001, now);
  gain.gain.exponentialRampToValueAtTime(v, now + 0.006);
  gain.gain.exponentialRampToValueAtTime(0.0001, now + duration);
  osc.connect(gain);
  gain.connect(ctx.destination);
  osc.start(now);
  osc.stop(now + duration + 0.02);
}

export function playTick() {
  beep(960, 0.022, 0.04);
}

export function playCoin() {
  beep(1160, 0.055, 0.07, 0);
  beep(1540, 0.09, 0.07, 0.045);
}

export function playWin(tier: number) {
  if (tier >= 5) {
    beep(523.25, 0.14, 0.09, 0);
    beep(659.25, 0.14, 0.09, 0.1);
    beep(783.99, 0.18, 0.1, 0.2);
    beep(1046.5, 0.34, 0.12, 0.32);
  } else if (tier >= 3) {
    beep(440, 0.11, 0.08, 0);
    beep(660, 0.22, 0.09, 0.09);
  } else {
    beep(392, 0.12, 0.065, 0);
  }
}

export function playGunshot(kind: 'rifle' | 'sniper' | 'pistol' | 'knife') {
  const ctx = getCtx();
  if (!ctx) return;
  const now = ctx.currentTime;

  if (kind === 'knife') {
    beep(340, 0.08, 0.06, 0, 'triangle');
    return;
  }

  const dur = kind === 'sniper' ? 0.28 : kind === 'rifle' ? 0.12 : 0.09;
  const bufSize = Math.floor(ctx.sampleRate * dur);
  const buffer = ctx.createBuffer(1, bufSize, ctx.sampleRate);
  const data = buffer.getChannelData(0);
  for (let i = 0; i < bufSize; i++) {
    const env = Math.pow(1 - i / bufSize, kind === 'sniper' ? 1.5 : 2.2);
    data[i] = (Math.random() * 2 - 1) * env;
  }
  const src = ctx.createBufferSource();
  src.buffer = buffer;

  const filter = ctx.createBiquadFilter();
  filter.type = 'lowpass';
  filter.frequency.setValueAtTime(kind === 'sniper' ? 1100 : kind === 'rifle' ? 1800 : 2200, now);

  const gain = ctx.createGain();
  gain.gain.setValueAtTime((kind === 'sniper' ? 0.24 : 0.16) * globalVolume, now);
  gain.gain.exponentialRampToValueAtTime(0.001, now + dur);

  src.connect(filter);
  filter.connect(gain);
  gain.connect(ctx.destination);
  src.start(now);

  beep(kind === 'sniper' ? 115 : 165, 0.09, 0.14, 0, 'triangle');
}

export function playHit(headshot: boolean) {
  if (headshot) {
    beep(1420, 0.06, 0.1, 0, 'triangle');
    beep(1960, 0.1, 0.12, 0.045, 'sine');
  } else {
    beep(580, 0.045, 0.07, 0, 'triangle');
  }
}

export function playReload() {
  beep(420, 0.05, 0.05, 0, 'square');
  beep(640, 0.06, 0.05, 0.25, 'square');
}
