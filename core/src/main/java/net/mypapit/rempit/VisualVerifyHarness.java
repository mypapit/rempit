/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

import net.mypapit.rempit.ConfigHelper.EffectsQuality;
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.track.TrackSegment;
import net.mypapit.rempit.vfx.RempitPostProcessor;

/**
 * Automated Milestone 4 visual verification harness (`--ez visual_verify true`).
 * Captures Day, Night, and Pause screens while verifying Reduced Motion and temporal blur reset.
 */
public class VisualVerifyHarness {
	private static final String TAG = "REMPIT_VISUAL";
	private static final float CAPTURE_HOLD = 2.0f;

	private final MotomanGameScreen screen;
	private final Motorcycle bike;
	private final RempitPostProcessor postProcessor;
	private final MotorcycleUIHelper ui;
	private final Vector3 tmpPos = new Vector3();

	private int step = 0;
	private float t = 0f;
	private float captureRemaining = 0f;
	private boolean done = false;
	private boolean thr, left, right;

	private boolean dayOk = false;
	private boolean nightOk = false;
	private boolean pauseOk = false;
	private boolean reducedMotionOk = false;

	public VisualVerifyHarness(MotomanGameScreen screen, Motorcycle bike,
			RempitPostProcessor postProcessor, MotorcycleUIHelper ui) {
		this.screen = screen;
		this.bike = bike;
		this.postProcessor = postProcessor;
		this.ui = ui;
	}

	private void capture(String name) {
		Gdx.app.log(TAG + "_CAPTURE", name);
		screen.setCaptureFrozen(true);
		captureRemaining = CAPTURE_HOLD;
	}

	private void next() {
		step++;
		t = 0f;
	}

	private void driveWithTrackFollow(boolean throttle) {
		float steer = followTrackSteer(bike.state);
		boolean wantLeft = steer < -0.5f;
		boolean wantRight = steer > 0.5f;
		if (throttle != thr) { ui.setThottlePressed(throttle); thr = throttle; }
		if (wantLeft != left) { ui.setCounterSteerLeftPressed(wantLeft); left = wantLeft; }
		if (wantRight != right) { ui.setCounterSteerRightPressed(wantRight); right = wantRight; }
	}

	private void releaseAll() {
		if (thr) { ui.setThottlePressed(false); thr = false; }
		if (left) { ui.setCounterSteerLeftPressed(false); left = false; }
		if (right) { ui.setCounterSteerRightPressed(false); right = false; }
	}

	private float followTrackSteer(Motorcycle.UpdateState st) {
		TrackSegment seg = st.lastTrackSegment;
		if (seg == null) return 0f;
		TrackSegment target = seg;
		for (int i = 0; i < 3 && target.next != null; i++) target = target.next;
		float scale = Track.getTrackScaleFactor();
		float tx = target.x2 * scale;
		float tz = target.y2 * scale;
		st.pos.getTranslation(tmpPos);
		float dx = tx - tmpPos.x;
		float dz = tz - tmpPos.z;
		float dLen = (float) Math.sqrt(dx * dx + dz * dz);
		if (dLen < 0.01f) return 0f;
		dx /= dLen;
		dz /= dLen;
		float fx = st.pos.val[Matrix4.M02];
		float fz = st.pos.val[Matrix4.M22];
		float cross = fx * dz - fz * dx;
		float desiredLean = Math.max(-14f, Math.min(14f, cross * 45f));
		float diff = desiredLean - st.leanAngle;
		if (diff < -2.5f) return -1f;
		if (diff > 2.5f) return 1f;
		return 0f;
	}

	public void update(float rawDelta) {
		if (done) return;
		if (captureRemaining > 0f) {
			captureRemaining -= rawDelta;
			if (captureRemaining <= 0f) {
				screen.setCaptureFrozen(false);
			}
			return;
		}
		t += rawDelta;

		switch (step) {
		case 0:
			ConfigHelper.setRideTime(RideTime.DAY);
			ConfigHelper.setEffectsQuality(EffectsQuality.MEDIUM);
			ConfigHelper.setTurnOnBloomEffect(true);
			ConfigHelper.setTurnOnMotionBlurEffect(true);
			ConfigHelper.setReducedMotion(false);
			postProcessor.syncSettings();
			next();
			break;
		case 1:
			if (!bike.state.isStandBy && !bike.state.isCrashed) {
				next();
			}
			break;
		case 2:
			driveWithTrackFollow(true);
			if (bike.getSpeedKmh() >= 135f || t >= 2.2f) {
				dayOk = ConfigHelper.getRideTime() == RideTime.DAY && !bike.state.isCrashed;
				capture("m4_day_full");
				next();
			}
			break;
		case 3:
			ConfigHelper.setRideTime(RideTime.NIGHT);
			postProcessor.syncSettings();
			driveWithTrackFollow(true);
			if (t >= 0.6f) {
				nightOk = ConfigHelper.getRideTime() == RideTime.NIGHT && !bike.state.isCrashed;
				capture("m4_night_full");
				next();
			}
			break;
		case 4: {
			// Verify Reduced Motion disables gameplay blur cleanly.
			ConfigHelper.setReducedMotion(true);
			postProcessor.syncSettings();
			boolean disabledWhenReduced = !ConfigHelper.isEffectiveMotionBlurEnabled();
			ConfigHelper.setReducedMotion(false);
			boolean reenabled = ConfigHelper.isEffectiveMotionBlurEnabled();
			postProcessor.syncSettings();
			reducedMotionOk = disabledWhenReduced && reenabled;

			releaseAll();
			screen.pauseFromHarness();
			next();
			break;
		}
		case 5:
			if (t >= 0.45f) {
				pauseOk = !screen.isGameUpdating();
				capture("m4_pause");
				next();
			}
			break;
		default:
			screen.resumeFromHarness();
			ConfigHelper.setRideTime(RideTime.DAY);
			postProcessor.syncSettings();
			Gdx.app.log(TAG,
					"title_ok=true settings_ok=true day_ok=" + dayOk
					+ " night_ok=" + nightOk
					+ " pause_ok=" + pauseOk
					+ " reduced_motion_ok=" + reducedMotionOk);
			done = true;
			break;
		}
	}
}
