/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;

import games.rednblack.miniaudio.MASound;
import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.audio.RempitAudioEngine;

/** Engines of the three Outlaw rivals and the police siren, with Doppler shift. */
final class RivalSFX implements Disposable {
	/**
	 * Speed of sound in world units per second. One unit/s reads as 1.5 km/h, so the real figure
	 * is about 820. Riders pass each other slowly, so a lower value makes the shift audible.
	 */
	static final float SOUND_SPEED = 160f;
	static final float MIN_DOPPLER = .7f, MAX_DOPPLER = 1.4f;

	private static final float ENGINE_RANGE = 300f, SIREN_RANGE = 420f;
	private static final float ENGINE_VOLUME = .33f, SIREN_VOLUME = .36f;
	/** Same order as {@link OutlawRace#grid}: police, Jebat, Kilat. */
	private static final BikeClass[] BIKES = { BikeClass.SPORT_250, BikeClass.SUPERBIKE_1000, BikeClass.KAPCAI_125 };
	/** Keeps a rival from sounding in unison with the same bike under the player. */
	private static final float[] DETUNE = { .95f, 1.05f, .94f };

	private final RempitAudioEngine engine;
	private final Voice[] voices = new Voice[BIKES.length];
	private MASound siren;

	private static final class Voice {
		MASound idle, exhaust, high, overrun;
		float load, revs, doppler = 1f;
	}

	RivalSFX(RempitAudioEngine engine) {
		this.engine = engine;
		if (engine == null || !engine.isInitialized()) return;
		for (int i = 0; i < voices.length; i++) {
			Voice v = voices[i] = new Voice();
			String bike = "data/" + MotorcycleSFX.engineSoundPrefix(BIKES[i]);
			v.idle = loop(bike + "IdleSound.wav", 10f, ENGINE_RANGE);
			v.exhaust = loop(bike + "ExhaustSound.wav", 10f, ENGINE_RANGE);
			v.high = loop(bike + "HighSound.wav", 10f, ENGINE_RANGE);
			v.overrun = loop(bike + "OverrunSound.wav", 10f, ENGINE_RANGE);
		}
		siren = loop("data/policeSirenSound.wav", 14f, SIREN_RANGE);
	}

	private MASound loop(String path, float minDistance, float range) {
		MASound s = engine.createWorldSound(path, true, minDistance, range, 1f);
		if (s == null) return null;
		s.setVolume(0f);
		s.play();
		return s;
	}

	/** Pitch factor heard by the listener. Offsets and velocities are source minus listener. */
	static float doppler(float x, float y, float z, float vx, float vz) {
		float distance = (float) Math.sqrt(x * x + y * y + z * z);
		if (distance < .01f) return 1f;
		float receding = (x * vx + z * vz) / distance;
		float ratio = SOUND_SPEED / Math.max(1f, SOUND_SPEED + receding);
		return Math.max(MIN_DOPPLER, Math.min(MAX_DOPPLER, ratio));
	}

	/** Fades a source to silence at its range. The mixer alone would leave it faintly audible forever. */
	static float rangeFade(float distance, float range) {
		float t = Math.max(0f, Math.min(1f, (range - distance) / (range * .5f)));
		return t * t * (3f - 2f * t);
	}

	/**
	 * Call once per drawn frame, after {@link OutlawRace#present}.
	 * @param ear listener position
	 * @param vx  player velocity, units per second
	 */
	void update(OutlawRace race, Vector3 ear, float vx, float vz, float delta, boolean active) {
		if (siren == null) return;
		if (!active) {
			for (Voice v : voices) mix(v, 0f, 0f, 1f);
			siren.setVolume(0f);
			return;
		}
		float ease = 1f - (float) Math.exp(-delta / .05f);
		for (int i = 0; i < voices.length; i++) {
			OutlawRace.Rival r = race.grid[i];
			Voice v = voices[i];
			float x = r.x - ear.x, y = 1f - ear.y, z = r.z - ear.z;
			double yaw = Math.toRadians(r.yaw);
			float shift = doppler(x, y, z, r.speed * (float) Math.sin(yaw) - vx, r.speed * (float) Math.cos(yaw) - vz);
			v.doppler += (shift - v.doppler) * ease;
			v.load = MotorcycleSFX.nextEngineLoad(v.load, r.throttle, delta);
			v.revs += (MotorcycleSFX.revFractionFor(race.output(r)) - v.revs) * ease;

			v.idle.setPosition(r.x, 1f, r.z);
			v.exhaust.setPosition(r.x, 1f, r.z);
			v.high.setPosition(r.x, 1f, r.z);
			v.overrun.setPosition(r.x, 1f, r.z);
			float distance = (float) Math.sqrt(x * x + y * y + z * z);
			float moving = Math.min(1f, r.speed / 6f);
			mix(v, ENGINE_VOLUME * rangeFade(distance, ENGINE_RANGE), moving, BIKES[i].enginePitchScale * DETUNE[i]);
			if (i == 0) {
				siren.setPosition(r.x, 3f, r.z);
				siren.setPitch(v.doppler);
				siren.setVolume(SIREN_VOLUME * rangeFade(distance, SIREN_RANGE));
			}
		}
	}

	/** The same equal-power crossfades as the player's engine, plus an idle for the grid. */
	private static void mix(Voice v, float volume, float moving, float scale) {
		float pitch = Math.max(.5f, Math.min(2.4f, (.5f + v.revs * 1.5f) * scale));
		float high = MotorcycleSFX.highBlend(pitch / scale) * (float) (Math.PI / 2);
		float on = volume * (float) Math.sqrt(moving * v.load);
		float off = volume * (float) Math.sqrt(moving * (1f - v.load)) * .8f;
		set(v.idle, volume * (float) Math.sqrt(1f - moving), v.doppler);
		set(v.exhaust, on * (float) Math.cos(high), pitch * v.doppler);
		set(v.high, on * (float) Math.sin(high), pitch * v.doppler / MotorcycleSFX.HIGH_RATIO);
		set(v.overrun, off, pitch * v.doppler / MotorcycleSFX.OVERRUN_RATIO);
	}

	private static void set(MASound s, float volume, float pitch) {
		s.setVolume(volume);
		s.setPitch(pitch);
	}

	@Override
	public void dispose() {
		if (siren == null) return;
		for (Voice v : voices) {
			engine.disposeSound(v.idle);
			engine.disposeSound(v.exhaust);
			engine.disposeSound(v.high);
			engine.disposeSound(v.overrun);
		}
		engine.disposeSound(siren);
		siren = null;
	}
}
