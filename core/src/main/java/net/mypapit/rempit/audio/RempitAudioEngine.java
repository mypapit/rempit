/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.audio;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.math.Vector3;

import games.rednblack.miniaudio.MAAttenuationModel;
import games.rednblack.miniaudio.MAPositioning;
import games.rednblack.miniaudio.MASound;
import games.rednblack.miniaudio.MiniAudio;

/**
 * Shared gdx-miniaudio engine manager for Rempit!.
 * Owns listener orientation, spatialized world sounds, non-spatial UI/music sounds,
 * and Android audio focus + pause/resume lifecycle state.
 */
public class RempitAudioEngine implements PlatformAudioHook.AudioFocusCallback {
	private final PlatformAudioHook platformHook;
	private final Set<MASound> spatialSounds = Collections.newSetFromMap(new IdentityHashMap<MASound, Boolean>());
	private final Set<MASound> uiSounds = Collections.newSetFromMap(new IdentityHashMap<MASound, Boolean>());

	private MiniAudio miniAudio;
	private MASound uiClickSound;
	private boolean initialized = false;
	private boolean disposed = false;
	private boolean engineRunning = false;
	private boolean appPaused = false;
	private boolean focusLost = false;
	private boolean ducked = false;

	private final Vector3 lastListenerPos = new Vector3();
	private final Vector3 lastListenerDir = new Vector3(0f, 0f, -1f);

	public RempitAudioEngine(PlatformAudioHook platformHook) {
		this.platformHook = platformHook;
	}

	public synchronized void init() {
		if (initialized) return;
		disposed = false;
		miniAudio = new MiniAudio();
		if (platformHook != null) {
			platformHook.setupMiniAudio(miniAudio);
			platformHook.setAudioFocusListener(this);
		}
		miniAudio.setListenerPosition(0f, 0f, 0f);
		miniAudio.setListenerDirection(0f, 0f, -1f);
		miniAudio.setListenerWorldUp(0f, 1f, 0f);
		miniAudio.setMasterVolume(1f);
		initialized = true;
		engineRunning = true;

		uiClickSound = createUiSound("data/uiClickSound.wav", false);
		updateEngineState();
	}

	public boolean isInitialized() {
		return initialized && !disposed;
	}

	public boolean isEngineRunning() {
		return engineRunning;
	}

	public boolean isDucked() {
		return ducked;
	}

	public boolean isFocusLost() {
		return focusLost;
	}

	public Vector3 getLastListenerPos() {
		return lastListenerPos;
	}

	public Vector3 getLastListenerDir() {
		return lastListenerDir;
	}

	public void updateListener(Camera camera) {
		if (!isInitialized() || camera == null) return;
		lastListenerPos.set(camera.position);
		lastListenerDir.set(camera.direction);
		miniAudio.setListenerPosition(camera.position.x, camera.position.y, camera.position.z);
		miniAudio.setListenerDirection(camera.direction.x, camera.direction.y, camera.direction.z);
		miniAudio.setListenerWorldUp(camera.up.x, camera.up.y, camera.up.z);
	}

	public MASound createWorldSound(String assetPath, boolean looping,
			float minDist, float maxDist, float rolloff) {
		if (!isInitialized()) return null;
		MASound s = miniAudio.createSound(assetPath);
		s.setLooping(looping);
		s.setSpatialization(true);
		s.setPositioning(MAPositioning.ABSOLUTE);
		s.setAttenuationModel(MAAttenuationModel.INVERSE);
		s.setDistanceRange(minDist, maxDist);
		s.setRolloff(rolloff);
		s.setDopplerFactor(0f);
		spatialSounds.add(s);
		return s;
	}

	public MASound createUiSound(String assetPath, boolean looping) {
		if (!isInitialized()) return null;
		MASound s = miniAudio.createSound(assetPath);
		s.setLooping(looping);
		s.setSpatialization(false);
		uiSounds.add(s);
		return s;
	}

	public void disposeSound(MASound sound) {
		if (sound == null) return;
		spatialSounds.remove(sound);
		uiSounds.remove(sound);
		sound.stop();
		sound.dispose();
	}

	public boolean isSpatialized(MASound sound) {
		return sound != null && spatialSounds.contains(sound);
	}

	public MASound getUiClickSound() {
		return uiClickSound;
	}

	public void playUiClick() {
		if (uiClickSound == null || !engineRunning) return;
		uiClickSound.stop();
		uiClickSound.setVolume(0.75f);
		uiClickSound.play();
	}

	public synchronized void onAppPause() {
		appPaused = true;
		updateEngineState();
	}

	public synchronized void onAppResume() {
		appPaused = false;
		updateEngineState();
	}

	@Override
	public synchronized void onFocusLost() {
		focusLost = true;
		updateEngineState();
	}

	@Override
	public synchronized void onFocusDuck() {
		focusLost = false;
		ducked = true;
		updateEngineState();
	}

	@Override
	public synchronized void onFocusGain() {
		focusLost = false;
		ducked = false;
		updateEngineState();
	}

	private void updateEngineState() {
		if (!initialized || disposed || miniAudio == null) return;
		boolean shouldRun = !appPaused && !focusLost;
		if (shouldRun && !engineRunning) {
			miniAudio.startEngine();
			engineRunning = true;
		} else if (!shouldRun && engineRunning) {
			miniAudio.stopEngine();
			engineRunning = false;
		}
		miniAudio.setMasterVolume(ducked ? 0.25f : 1.0f);
	}

	public synchronized void dispose() {
		if (disposed) return;
		disposed = true;
		if (platformHook != null) {
			platformHook.setAudioFocusListener(null);
		}
		if (uiClickSound != null) {
			uiClickSound.stop();
			uiClickSound.dispose();
			uiSounds.remove(uiClickSound);
			uiClickSound = null;
		}
		spatialSounds.clear();
		uiSounds.clear();
		if (miniAudio != null) {
			if (engineRunning) {
				miniAudio.stopEngine();
				engineRunning = false;
			}
			miniAudio.dispose();
			miniAudio = null;
		}
		initialized = false;
	}
}
