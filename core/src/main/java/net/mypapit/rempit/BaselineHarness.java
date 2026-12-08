/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.Arrays;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.FloatArray;

public class BaselineHarness {
	private enum Phase {
		WAIT_STANDBY,
		ACCEL_CORNER_LEFT,
		ACCEL_CORNER_RIGHT,
		BRAKE,
		DRIVE_TO_CRASH,
		WAIT_RECOVER,
		PAUSE_HOLD,
		RESUME_HOLD,
		RESTART_HOLD,
		DONE
	}

	private final MotomanGameScreen screen;
	private final Motorcycle motorcycle;
	private final MotorcycleUIHelper uiHelper;

	private Phase phase = Phase.WAIT_STANDBY;
	private float phaseElapsed = 0f;
	private boolean throttleHeld = false;
	private boolean brakeHeld = false;
	private boolean leftHeld = false;
	private boolean rightHeld = false;

	private int crashedCount = 0;
	private boolean wasCrashedPrev = false;
	private boolean recovered = false;
	private boolean pausedDone = false;
	private boolean resumedDone = false;
	private boolean restartedDone = false;
	private final FloatArray frameTimesMs = new FloatArray(1024);

	public BaselineHarness(MotomanGameScreen screen, Motorcycle motorcycle, MotorcycleUIHelper uiHelper) {
		this.screen = screen;
		this.motorcycle = motorcycle;
		this.uiHelper = uiHelper;
	}

	public void update(float rawDelta) {
		if (phase == Phase.DONE) return;

		frameTimesMs.add(rawDelta * 1000f);
		phaseElapsed += rawDelta;

		if (motorcycle.state.isCrashed && !wasCrashedPrev) {
			crashedCount++;
		}
		wasCrashedPrev = motorcycle.state.isCrashed;

		switch (phase) {
		case WAIT_STANDBY:
			setInputs(false, false, false, false);
			if (!motorcycle.state.isStandBy) {
				transition(Phase.ACCEL_CORNER_LEFT);
			}
			break;
		case ACCEL_CORNER_LEFT:
			setInputs(true, false, true, false);
			if (phaseElapsed >= 0.8f) {
				transition(Phase.ACCEL_CORNER_RIGHT);
			}
			break;
		case ACCEL_CORNER_RIGHT:
			setInputs(true, false, false, true);
			if (phaseElapsed >= 0.8f) {
				transition(Phase.BRAKE);
			}
			break;
		case BRAKE:
			setInputs(false, true, false, false);
			if (phaseElapsed >= 0.7f) {
				transition(Phase.DRIVE_TO_CRASH);
			}
			break;
		case DRIVE_TO_CRASH:
			setInputs(true, false, false, true);
			if (motorcycle.state.isCrashed) {
				setInputs(false, false, false, false);
				transition(Phase.WAIT_RECOVER);
			} else if (phaseElapsed >= 8.0f) {
				setInputs(false, false, false, false);
				transition(Phase.PAUSE_HOLD);
			}
			break;
		case WAIT_RECOVER:
			setInputs(false, false, false, false);
			if (!motorcycle.state.isCrashed && phaseElapsed >= 0.5f) {
				recovered = true;
				screen.pauseFromHarness();
				pausedDone = true;
				transition(Phase.PAUSE_HOLD);
			}
			break;
		case PAUSE_HOLD:
			if (phaseElapsed >= 0.6f) {
				screen.resumeFromHarness();
				resumedDone = true;
				transition(Phase.RESUME_HOLD);
			}
			break;
		case RESUME_HOLD:
			if (phaseElapsed >= 0.6f) {
				screen.restartTrack();
				restartedDone = true;
				transition(Phase.RESTART_HOLD);
			}
			break;
		case RESTART_HOLD:
			if (phaseElapsed >= 0.8f) {
				emitSummary();
				transition(Phase.DONE);
			}
			break;
		case DONE:
			break;
		}
	}

	private void transition(Phase next) {
		phase = next;
		phaseElapsed = 0f;
	}

	private void setInputs(boolean throttle, boolean brake, boolean left, boolean right) {
		if (throttle != throttleHeld) {
			uiHelper.setThottlePressed(throttle);
			throttleHeld = throttle;
		}
		if (brake != brakeHeld) {
			uiHelper.setBrakePressed(brake);
			brakeHeld = brake;
		}
		if (left != leftHeld) {
			uiHelper.setCounterSteerLeftPressed(left);
			leftHeld = left;
		}
		if (right != rightHeld) {
			uiHelper.setCounterSteerRightPressed(right);
			rightHeld = right;
		}
	}

	private void emitSummary() {
		float[] sorted = frameTimesMs.toArray();
		Arrays.sort(sorted);
		float median = sorted.length > 0 ? sorted[sorted.length / 2] : 0f;
		int p95Idx = sorted.length > 0 ? Math.min(sorted.length - 1, (int) Math.floor(sorted.length * 0.95f)) : 0;
		float p95 = sorted.length > 0 ? sorted[p95Idx] : 0f;
		float javaHeapMb = Gdx.app.getJavaHeap() / (1024f * 1024f);
		float nativeHeapMb = Gdx.app.getNativeHeap() / (1024f * 1024f);
		String glVersion = Gdx.gl.glGetString(GL20.GL_VERSION);
		Gdx.app.log("REMPIT_BASELINE",
				"seed=999939"
				+ " gl_version=\"" + glVersion + "\""
				+ " frames=" + sorted.length
				+ " median_ms=" + String.format(java.util.Locale.US, "%.2f", median)
				+ " p95_ms=" + String.format(java.util.Locale.US, "%.2f", p95)
				+ " java_heap_mb=" + String.format(java.util.Locale.US, "%.2f", javaHeapMb)
				+ " native_heap_mb=" + String.format(java.util.Locale.US, "%.2f", nativeHeapMb)
				+ " crashed_count=" + crashedCount
				+ " recovered=" + recovered
				+ " paused_resumed=" + (pausedDone && resumedDone)
				+ " restarted=" + restartedDone
				+ " ride_time=" + ConfigHelper.getRideTime().name()
				+ " quality=" + ConfigHelper.getEffectsQuality().name()
				+ " vfx_bloom=" + ConfigHelper.turnOnBloomEffect()
				+ " vfx_blur=" + ConfigHelper.isEffectiveMotionBlurEnabled()
				+ " reduced_motion=" + ConfigHelper.isReducedMotion());
	}
}
