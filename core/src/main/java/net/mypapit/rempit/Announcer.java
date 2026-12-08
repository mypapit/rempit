/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.Random;

import com.badlogic.gdx.Gdx;

import games.rednblack.miniaudio.MASound;
import net.mypapit.rempit.audio.RempitAudioEngine;

/**
 * Stunt announcer: shouts "Combo!", "Superman!", "Wheelie!" or "Wikang!" with a random pick
 * from {@link #VARIANTS} recorded variations (tools/audio/synth_announcer.py). Never repeats
 * the same variation twice in a row for a given line.
 */
public class Announcer {
	public enum Line {
		COMBO("combo"), SUPERMAN("superman"), WHEELIE("wheelie"), WIKANG("wikang"),
		/** Taunt when the rider crashes ("Bail!", "Pity!", "Noobie!", "Man down!"). */
		CRASH("crash");

		final String key;

		Line(String key) {
			this.key = key;
		}
	}

	public static final int VARIANTS = 4;
	/** One crash fires several crash sounds (bike, then rider); taunt only once per crash. */
	public static final long CRASH_TAUNT_COOLDOWN_MS = 2500;
	private static final float VOLUME = 1.0f;

	private final MASound[][] sounds = new MASound[Line.values().length][VARIANTS];
	private final int[] last = new int[Line.values().length];
	private final Random random = new Random();
	private RempitAudioEngine engine;
	private MASound playing;

	public Announcer() {
		java.util.Arrays.fill(last, -1);
	}

	/** True when enough time has passed since the last crash taunt. */
	static boolean crashTauntReady(long nowMs, long lastTauntMs) {
		return lastTauntMs < 0 || nowMs - lastTauntMs >= CRASH_TAUNT_COOLDOWN_MS;
	}

	/** Chooses a variation index in [0, count) that differs from {@code last} when possible. */
	static int pickVariant(int count, int last, Random rng) {
		if (count <= 1) return 0;
		if (last < 0 || last >= count) return rng.nextInt(count);
		int v = rng.nextInt(count - 1);
		return v >= last ? v + 1 : v;
	}

	public void init(RempitAudioEngine engine) {
		this.engine = engine;
		for (Line line : Line.values()) {
			for (int i = 0; i < VARIANTS; i++) {
				try {
					sounds[line.ordinal()][i] = engine.createUiSound(
							"data/announcer_" + line.key + "_" + (i + 1) + ".wav", false);
				} catch (RuntimeException e) {
					// A missing or undecodable clip must never crash the race.
					Gdx.app.error("REMPIT_ANNOUNCER", "cannot load " + line + " " + (i + 1), e);
					sounds[line.ordinal()][i] = null;
				}
			}
		}
	}

	private static final com.badlogic.gdx.Application NOOP_APP = null;

	public void play(Line line) {
		if (engine == null || !ConfigHelper.isAnnouncerEnabled()) return;
		int li = line.ordinal();
		int v = pickVariant(VARIANTS, last[li], random);
		MASound s = sounds[li][v];
		if (s == null) return;
		last[li] = v;
		if (playing != null && playing != s) playing.stop();
		s.stop();
		s.setVolume(VOLUME);
		s.play();
		playing = s;
	}

	public void stop() {
		if (playing != null) playing.stop();
		playing = null;
	}

	public void dispose() {
		if (engine == null) return;
		for (MASound[] row : sounds) {
			for (int i = 0; i < row.length; i++) {
				engine.disposeSound(row[i]);
				row[i] = null;
			}
		}
		playing = null;
		engine = null;
	}
}
