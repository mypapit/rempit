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

	private static final float SIREN_RANGE = 420f;
	private static final float SIREN_VOLUME = .27f;
	/** Same order as {@link OutlawRace#grid}: police, Jebat, Kilat. */
	private static final BikeClass[] BIKES = { BikeClass.SPORT_250, BikeClass.SUPERBIKE_1000, BikeClass.KAPCAI_125 };
	/** Keeps a rival from sounding in unison with the same bike under the player. */
	private static final float[] DETUNE = { .95f, 1.05f, .94f };

	private final RempitAudioEngine engine;
	private final RivalVoice[] voices = new RivalVoice[BIKES.length];
	private MASound siren;

	RivalSFX(RempitAudioEngine engine) {
		this.engine = engine;
		if (engine == null || !engine.isInitialized()) return;
		for (int i = 0; i < voices.length; i++) voices[i] = new RivalVoice(engine, BIKES[i], DETUNE[i]);
		siren = RivalVoice.loop(engine, "data/policeSirenSound.wav", 14f, SIREN_RANGE);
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
			for (RivalVoice v : voices) v.mute();
			siren.setVolume(0f);
			return;
		}
		for (int i = 0; i < voices.length; i++) {
			OutlawRace.Rival r = race.grid[i];
			voices[i].update(r.x, r.z, r.yaw, r.speed, race.output(r), r.throttle, ear, vx, vz, 1f, delta);
		}
		OutlawRace.Rival police = race.grid[0];
		siren.setPosition(police.x, 3f, police.z);
		siren.setPitch(voices[0].doppler());
		siren.setVolume(SIREN_VOLUME * rangeFade(ear.dst(police.x, 1f, police.z), SIREN_RANGE));
	}

	@Override
	public void dispose() {
		if (siren == null) return;
		for (RivalVoice v : voices) v.dispose();
		engine.disposeSound(siren);
		siren = null;
	}
}
