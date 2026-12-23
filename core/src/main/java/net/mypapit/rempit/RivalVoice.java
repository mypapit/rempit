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

/** The engine of another rider's bike, heard from where that bike is, with Doppler shift. */
final class RivalVoice implements Disposable {
	private static final float RANGE = 300f, VOLUME = .33f;

	private final RempitAudioEngine engine;
	private final float scale;
	private final MASound idle, exhaust, high, overrun;
	private float load, revs, doppler = 1f;

	/**
	 * @param engine a working audio engine
	 * @param detune keeps a rival from sounding in unison with the same bike under the player
	 */
	RivalVoice(RempitAudioEngine engine, BikeClass bike, float detune) {
		this.engine = engine;
		scale = bike.enginePitchScale * detune;
		String prefix = "data/" + MotorcycleSFX.engineSoundPrefix(bike);
		idle = loop(engine, prefix + "IdleSound.wav", 10f, RANGE);
		exhaust = loop(engine, prefix + "ExhaustSound.wav", 10f, RANGE);
		high = loop(engine, prefix + "HighSound.wav", 10f, RANGE);
		overrun = loop(engine, prefix + "OverrunSound.wav", 10f, RANGE);
	}

	/** Starts a silent loop, so that later only its volume changes. */
	static MASound loop(RempitAudioEngine engine, String path, float minDistance, float range) {
		MASound s = engine.createWorldSound(path, true, minDistance, range, 1f);
		s.setVolume(0f);
		s.play();
		return s;
	}

	/**
	 * Call once per drawn frame.
	 * @param yaw    where the bike points, in degrees
	 * @param output speed as a fraction of the bike's top speed
	 * @param ear    listener position
	 * @param vx     player velocity, units per second
	 * @param gain   0 is silent, 1 is normal
	 */
	void update(float x, float z, float yaw, float speed, float output, boolean throttle,
			Vector3 ear, float vx, float vz, float gain, float delta) {
		float ease = 1f - (float) Math.exp(-delta / .05f);
		float dx = x - ear.x, dy = 1f - ear.y, dz = z - ear.z;
		double a = Math.toRadians(yaw);
		float shift = RivalSFX.doppler(dx, dy, dz, speed * (float) Math.sin(a) - vx, speed * (float) Math.cos(a) - vz);
		doppler += (shift - doppler) * ease;
		load = MotorcycleSFX.nextEngineLoad(load, throttle, delta);
		revs += (MotorcycleSFX.revFractionFor(output) - revs) * ease;

		idle.setPosition(x, 1f, z);
		exhaust.setPosition(x, 1f, z);
		high.setPosition(x, 1f, z);
		overrun.setPosition(x, 1f, z);
		float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		mix(gain * VOLUME * RivalSFX.rangeFade(distance, RANGE), Math.min(1f, speed / 6f));
	}

	void mute() {
		mix(0f, 0f);
	}

	/** Smoothed Doppler factor, for other sounds on the same bike. */
	float doppler() {
		return doppler;
	}

	/** The same equal-power crossfades as the player's engine, plus an idle for the grid. */
	private void mix(float volume, float moving) {
		float pitch = Math.max(.5f, Math.min(2.4f, (.5f + revs * 1.5f) * scale));
		float blend = MotorcycleSFX.highBlend(pitch / scale) * (float) (Math.PI / 2);
		float on = volume * (float) Math.sqrt(moving * load);
		float off = volume * (float) Math.sqrt(moving * (1f - load)) * .8f;
		set(idle, volume * (float) Math.sqrt(1f - moving), doppler);
		set(exhaust, on * (float) Math.cos(blend), pitch * doppler);
		set(high, on * (float) Math.sin(blend), pitch * doppler / MotorcycleSFX.HIGH_RATIO);
		set(overrun, off, pitch * doppler / MotorcycleSFX.OVERRUN_RATIO);
	}

	private static void set(MASound s, float volume, float pitch) {
		s.setVolume(volume);
		s.setPitch(pitch);
	}

	@Override
	public void dispose() {
		engine.disposeSound(idle);
		engine.disposeSound(exhaust);
		engine.disposeSound(high);
		engine.disposeSound(overrun);
	}
}
