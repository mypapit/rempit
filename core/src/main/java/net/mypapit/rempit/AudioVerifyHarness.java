/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import games.rednblack.miniaudio.MASound;
import net.mypapit.rempit.audio.RempitAudioEngine;

/** Automated gdx-miniaudio verification suite (`--ez audio_verify true`). */
public class AudioVerifyHarness {
	private static final String TAG = "REMPIT_AUDIO";
	private boolean ran = false;

	public void runOnceIfNeeded(Motorcycle bike, BackgroundObjs bgObjs,
			RempitAudioEngine audioEngine, Camera camera, MotomanBGMusic bgMusic) {
		if (ran) return;
		ran = true;

		boolean engineInitOk = audioEngine != null && audioEngine.isInitialized() && audioEngine.isEngineRunning();

		audioEngine.updateListener(camera);
		boolean listenerOk = camera != null
				&& audioEngine.getLastListenerPos().epsilonEquals(camera.position, 0.01f)
				&& audioEngine.getLastListenerDir().epsilonEquals(camera.direction, 0.01f);

		boolean spatialPanOk = false;
		MASound planeSound = bgObjs.getAirplaneSound();
		if (planeSound != null && camera != null) {
			boolean planeSpatial = audioEngine.isSpatialized(planeSound);
			float[] xOffsets = new float[] { -25f, 0f, 25f, 0f };
			float[] zOffsets = new float[] { -10f, -6f, -10f, -120f };
			planeSound.play();
			for (int i = 0; i < xOffsets.length; i++) {
				planeSound.setPosition(camera.position.x + xOffsets[i], camera.position.y + 8f, camera.position.z + zOffsets[i]);
			}
			planeSound.stop();
			spatialPanOk = planeSpatial;
			Gdx.app.log(TAG + "_DETAIL", "spatial_airplane spatial=" + planeSpatial + " listenerPos=" + audioEngine.getLastListenerPos());
		}

		// Measure drivetrain-linked engine pitch between low crawl and high speed.
		bike.state.isStandBy = false;
		bike.state.isCrashed = false;
		bike.state.engineOutput = 20f;
		bike.sfx.update(1 / 60f);
		float idlePitch = bike.sfx.getLastExhaustPitch();

		bike.state.engineOutput = bike.engineOutputMax * 0.90f;
		for (int i = 0; i < 4; i++) bike.sfx.update(1 / 60f);
		float highPitch = bike.sfx.getLastExhaustPitch();
		bike.reset();
		boolean enginePitchOk = highPitch > idlePitch + 0.35f;
		Gdx.app.log(TAG + "_DETAIL", String.format(java.util.Locale.US,
				"bike=%s two_stroke=%s engine_pitch idle=%.2f high=%.2f",
				bike.getBikeClass().name(), Boolean.toString(bike.sfx.isTwoStrokeProfile()), idlePitch, highPitch));

		// Trigger event sounds and check world vs UI spatialization flags.
		bike.sfx.playScreechSound();
		bike.sfx.playStuntCueSound();
		bike.sfx.playCrashSound();
		audioEngine.playUiClick();
		bike.sfx.clear();
		boolean eventsAndUiOk = audioEngine.isSpatialized(bike.sfx.getExhaustSound())
				&& audioEngine.isSpatialized(bike.sfx.getBrakeSound())
				&& audioEngine.isSpatialized(bike.sfx.getScreechSound())
				&& audioEngine.isSpatialized(bike.sfx.getCrashSound())
				&& audioEngine.isSpatialized(bike.sfx.getStuntCueSound())
				&& !audioEngine.isSpatialized(audioEngine.getUiClickSound())
				&& !audioEngine.isSpatialized(bgMusic.getMusicSound());

		// Audio focus + pause/resume transitions during an active engine loop.
		audioEngine.onFocusLost();
		boolean lostStopped = !audioEngine.isEngineRunning() && audioEngine.isFocusLost();
		audioEngine.onFocusDuck();
		boolean duckedRunning = audioEngine.isEngineRunning() && audioEngine.isDucked();
		audioEngine.onFocusGain();
		boolean gainRunning = audioEngine.isEngineRunning() && !audioEngine.isDucked() && !audioEngine.isFocusLost();
		audioEngine.onAppPause();
		boolean pausedStopped = !audioEngine.isEngineRunning();
		audioEngine.onAppResume();
		boolean resumedRunning = audioEngine.isEngineRunning();
		boolean focusLifecycleOk = lostStopped && duckedRunning && gainRunning && pausedStopped && resumedRunning;
		Gdx.app.log(TAG + "_DETAIL", "focus_lifecycle lost=" + lostStopped + " duck=" + duckedRunning
				+ " gain=" + gainRunning + " pause=" + pausedStopped + " resume=" + resumedRunning);

		boolean disposeOk = true;
		for (int i = 0; i < 5; i++) {
			MASound tmp = audioEngine.createWorldSound("data/uiClickSound.wav", false, 2f, 50f, 1f);
			if (tmp == null) {
				disposeOk = false;
				break;
			}
			tmp.play();
			tmp.stop();
			audioEngine.disposeSound(tmp);
		}

		Gdx.app.log(TAG,
				"engine_init_ok=" + engineInitOk
				+ " listener_ok=" + listenerOk
				+ " spatial_pan_ok=" + spatialPanOk
				+ " engine_pitch_ok=" + enginePitchOk
				+ " events_and_ui_ok=" + eventsAndUiOk
				+ " focus_lifecycle_ok=" + focusLifecycleOk
				+ " dispose_ok=" + disposeOk);
	}
}
