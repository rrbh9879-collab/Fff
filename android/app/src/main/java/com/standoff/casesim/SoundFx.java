package com.standoff.casesim;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.media.SoundPool;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * DRAVEN v3.0.0 Audio Engine.
 * Loads real 48 kHz stereo WAV files from downloaded game cache into SoundPool + MediaPlayer
 * (weapon shots, suppressed shots, reloads, bolts, 8 footstep surfaces, hit/HS/armor,
 * bomb plant/tick/defuse/explode, knives, grenades, rank/medal/UI SFX, biome ambient loops).
 * Falls back to lightweight synthesis only when cache is not installed yet.
 */
public final class SoundFx {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final int SAMPLE_RATE = 22050;
    private static final Random RNG = new Random();
    public static volatile boolean muted = false;

    private static SoundPool pool;
    private static final Map<String, Integer> loadedIds = new HashMap<>();
    private static final Map<Integer, Boolean> readyIds = new HashMap<>();
    private static MediaPlayer ambientPlayer;
    private static String currentAmbient = "";

    private SoundFx() {}

    public static synchronized void initFromCache(Context ctx) {
        if (pool == null) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            pool = new SoundPool.Builder().setMaxStreams(14).setAudioAttributes(attrs).build();
            pool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
                @Override
                public void onLoadComplete(SoundPool soundPool, int sampleId, int status) {
                    if (status == 0) readyIds.put(sampleId, Boolean.TRUE);
                }
            });
        }
        String[] keys = {
            "weapons/akr_shot_1.wav", "weapons/akr_shot_2.wav",
            "weapons/m4a1s_shot_1.wav", "weapons/awm_shot_1.wav",
            "weapons/deagle_shot_1.wav", "weapons/usps_shot_1.wav",
            "weapons/p90_shot_1.wav", "weapons/sm1014_shot_1.wav",
            "weapons/knife_slash_1.wav", "weapons/knife_hit_1.wav",
            "reloads/rifle_mag_out.wav", "reloads/rifle_mag_in.wav", "reloads/awm_bolt.wav",
            "impacts/hit_body_1.wav", "impacts/hit_headshot_1.wav", "impacts/armor_break.wav",
            "ui/ui_click.wav", "ui/ui_hover.wav", "ui/case_tick.wav", "ui/case_win_common.wav", "ui/case_win_arcane.wav",
            "ui/rank_up.wav", "ui/medal_unlock.wav",
            "bomb/bomb_tick.wav", "bomb/bomb_plant.wav", "bomb/bomb_defuse.wav", "bomb/bomb_explode.wav",
            "footsteps/sand_1.wav", "footsteps/stone_1.wav", "footsteps/metal_1.wav",
            "footsteps/snow_1.wav", "footsteps/wood_1.wav", "footsteps/concrete_1.wav", "footsteps/gravel_1.wav"
        };
        for (String rel : keys) {
            if (loadedIds.containsKey(rel)) continue;
            File f = CacheManager.getAssetFile(ctx, "audio/" + rel);
            if (f.isFile() && f.length() > 100) {
                try {
                    int id = pool.load(f.getAbsolutePath(), 1);
                    loadedIds.put(rel, id);
                } catch (Throwable ignored) {}
            }
        }
    }

    private static boolean playCached(String rel, float vol, float rate) {
        if (muted || pool == null) return false;
        Integer id = loadedIds.get(rel);
        if (id != null && Boolean.TRUE.equals(readyIds.get(id))) {
            pool.play(id, vol, vol, 1, 0, rate);
            return true;
        }
        return false;
    }

    public static void playWeaponShot(int weaponId) {
        if (muted) return;
        float pitch = 0.96f + RNG.nextFloat() * 0.08f;
        switch (weaponId) {
            case 0: if (playCached(RNG.nextBoolean() ? "weapons/akr_shot_1.wav" : "weapons/akr_shot_2.wav", 0.85f, pitch)) return; break;
            case 1: if (playCached("weapons/m4a1s_shot_1.wav", 0.78f, pitch)) return; break;
            case 2: if (playCached("weapons/awm_shot_1.wav", 0.96f, pitch)) return; break;
            case 3: if (playCached("weapons/deagle_shot_1.wav", 0.88f, pitch)) return; break;
            case 4: if (playCached("weapons/usps_shot_1.wav", 0.72f, pitch)) return; break;
            case 5: if (playCached("weapons/p90_shot_1.wav", 0.76f, pitch)) return; break;
            case 6: if (playCached("weapons/sm1014_shot_1.wav", 0.90f, pitch)) return; break;
            case 7: if (playCached("weapons/knife_slash_1.wav", 0.75f, pitch)) return; break;
        }
        playGunshot(weaponId == 2 || weaponId == 6);
    }

    public static void playFootstep(String surface) {
        if (muted) return;
        String key = "footsteps/" + (surface == null || surface.isEmpty() ? "stone" : surface) + "_1.wav";
        if (playCached(key, 0.36f, 0.90f + RNG.nextFloat() * 0.22f)) return;
        tone(120 + RNG.nextInt(50), 22, 0.06);
    }

    public static void startAmbient(Context ctx, String surface) {
        if (muted) return;
        String file = "ambient/ambient_" + (surface == null ? "sand" : surface) + ".wav";
        if (file.equals(currentAmbient) && ambientPlayer != null && ambientPlayer.isPlaying()) return;
        stopAmbient();
        File f = CacheManager.getAssetFile(ctx, "audio/" + file);
        if (!f.isFile() || f.length() < 1000) return;
        try {
            ambientPlayer = new MediaPlayer();
            ambientPlayer.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            ambientPlayer.setDataSource(f.getAbsolutePath());
            ambientPlayer.setLooping(true);
            ambientPlayer.setVolume(0.22f, 0.22f);
            ambientPlayer.prepare();
            ambientPlayer.start();
            currentAmbient = file;
        } catch (Throwable ignored) {
            stopAmbient();
        }
    }

    public static void stopAmbient() {
        currentAmbient = "";
        if (ambientPlayer != null) {
            try { ambientPlayer.stop(); } catch (Throwable ignored) {}
            try { ambientPlayer.release(); } catch (Throwable ignored) {}
            ambientPlayer = null;
        }
    }

    public static void playClick() {
        if (playCached("ui/ui_click.wav", 0.55f, 1.0f)) return;
        tone(820, 16, 0.10);
    }

    public static void playTick() {
        if (playCached("ui/case_tick.wav", 0.55f, 1.0f)) return;
        tone(980, 18, 0.14);
    }

    public static void playCoin() {
        if (muted) return;
        tone(1180, 45, 0.15);
        toneDelayed(1560, 75, 0.15, 40);
    }

    public static void playRankUp() {
        if (playCached("ui/rank_up.wav", 0.85f, 1.0f)) return;
        playWin(5);
    }

    public static void playWin(int tier) {
        if (muted) return;
        if (tier >= 5 && playCached("ui/case_win_arcane.wav", 0.85f, 1.0f)) return;
        if (tier < 5 && playCached("ui/case_win_common.wav", 0.65f, 1.0f)) return;
        if (tier >= 5) {
            tone(523, 110, 0.22);
            toneDelayed(659, 120, 0.22, 95);
            toneDelayed(784, 150, 0.24, 200);
            toneDelayed(1046, 280, 0.26, 320);
        } else if (tier >= 3) {
            tone(440, 100, 0.2);
            toneDelayed(660, 180, 0.22, 90);
        } else {
            tone(392, 90, 0.16);
        }
    }

    public static void playGunshot(final boolean heavy) {
        if (muted) return;
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    int ms = heavy ? 210 : 95;
                    int count = (int) (SAMPLE_RATE * (ms / 1000.0));
                    short[] samples = new short[count];
                    for (int i = 0; i < count; i++) {
                        double t = (double) i / count;
                        double env = Math.pow(1.0 - t, heavy ? 1.5 : 2.3);
                        double noise = (RNG.nextDouble() * 2.0 - 1.0) * 0.72;
                        double punch = Math.sin(2.0 * Math.PI * i * (heavy ? 110 : 175) / SAMPLE_RATE) * 0.28;
                        samples[i] = (short) ((noise + punch) * env * 0.36 * Short.MAX_VALUE);
                    }
                    playSamples(samples, ms);
                } catch (Throwable ignored) {}
            }
        });
    }

    public static void playHit(boolean headshot) {
        if (muted) return;
        if (headshot && playCached("impacts/hit_headshot_1.wav", 0.90f, 1.0f)) return;
        if (!headshot && playCached("impacts/hit_body_1.wav", 0.72f, 1.0f)) return;
        if (headshot) {
            tone(1450, 55, 0.22);
            toneDelayed(1980, 90, 0.24, 42);
        } else {
            tone(580, 42, 0.16);
        }
    }

    public static void playReload() {
        if (muted) return;
        if (playCached("reloads/rifle_mag_out.wav", 0.65f, 1.0f)) {
            EXEC.execute(new Runnable() {
                @Override
                public void run() {
                    try { Thread.sleep(360); } catch (InterruptedException ignored) {}
                    playCached("reloads/rifle_mag_in.wav", 0.65f, 1.0f);
                }
            });
            return;
        }
        tone(420, 40, 0.12);
        toneDelayed(650, 55, 0.12, 240);
    }

    private static void toneDelayed(final double freq, final int ms, final double vol, final long delayMs) {
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(delayMs);
                    emitTone(freq, ms, vol);
                } catch (Throwable ignored) {}
            }
        });
    }

    private static void tone(final double freq, final int ms, final double vol) {
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                try { emitTone(freq, ms, vol); } catch (Throwable ignored) {}
            }
        });
    }

    private static void emitTone(double freq, int ms, double vol) {
        int count = (int) (SAMPLE_RATE * (ms / 1000.0));
        short[] samples = new short[count];
        for (int i = 0; i < count; i++) {
            double env = 1.0 - ((double) i / count);
            samples[i] = (short) (Math.sin(2.0 * Math.PI * i * freq / SAMPLE_RATE) * env * vol * Short.MAX_VALUE);
        }
        playSamples(samples, ms);
    }

    private static void playSamples(short[] samples, int ms) {
        AudioTrack track = new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build())
            .setAudioFormat(new AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build())
            .setBufferSizeInBytes(samples.length * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build();
        track.write(samples, 0, samples.length);
        track.play();
        try { Thread.sleep(ms + 40); } catch (InterruptedException ignored) {}
        track.release();
    }
}
