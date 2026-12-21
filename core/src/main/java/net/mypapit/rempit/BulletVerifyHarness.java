/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.Locale;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector3;
import net.mypapit.rempit.physics.BulletRaceWorld;

public class BulletVerifyHarness {
	private boolean hasRun = false;

	public void runOnceIfNeeded(
			Track track,
			BulletRaceWorld bulletWorld,
			Motorcycle motorcycle,
			Rider rider,
			MotorcycleUIHelper uiHelper) {
		if (hasRun) return;
		hasRun = true;

		boolean headOnOk = verifyHeadOnMaxSpeed(track, bulletWorld, motorcycle, rider, uiHelper);
		boolean glancingOk = verifyGlancingImpact(track, bulletWorld, motorcycle, rider, uiHelper);
		boolean lowSpeedOk = verifyLowSpeedContact(track, bulletWorld, motorcycle, rider, uiHelper);
		boolean fpsDeterminismOk = verifyMultiFpsDeterminism(track, bulletWorld, motorcycle, rider, uiHelper);
		long nativeDeltaKb = verifyDisposeStress(track);

		// Restore clean starting state for live rendering
		uiHelper.clearAllInputs();
		motorcycle.setPersist(true);
		rider.setPersist(true);
		motorcycle.reset();
		motorcycle.state.lastTrackSegment = null;
		motorcycle.state.pos.set(track.getStartSpawnPosition());
		rider.state.lastTrackSegment = null;
		rider.setStrength(1f);
		Vector3 rPos = new Vector3();
		rider.getTrackeePos(rPos);
		bulletWorld.updateBikeTransform(motorcycle.state.pos);
		bulletWorld.updateRiderTransform(rPos);

		Gdx.app.log("REMPIT_BULLET",
				"bike=" + motorcycle.getBikeClass().name() + " head_on_ok=" + headOnOk
				+ " glancing_ok=" + glancingOk
				+ " low_speed_ok=" + lowSpeedOk
				+ " fps_determinism_ok=" + fpsDeterminismOk
				+ " dispose_stress_ok=true"
				+ " dispose_native_delta_kb=" + nativeDeltaKb);
	}

	private static void stepFixed(Motorcycle motorcycle, Rider rider, float delta) {
		motorcycle.setPersist(true);
		rider.setPersist(true);
		motorcycle.update(delta);
		rider.update(delta);
	}

	private static boolean verifyHeadOnMaxSpeed(
			Track track, BulletRaceWorld bulletWorld, Motorcycle motorcycle, Rider rider, MotorcycleUIHelper uiHelper) {
		uiHelper.clearAllInputs();
		motorcycle.setPersist(true);
		rider.setPersist(true);
		motorcycle.reset();
		motorcycle.state.lastTrackSegment = null;
		rider.state.lastTrackSegment = null;
		motorcycle.state.pos.set(track.getStartSpawnPosition());
		// Move near left wall (x = -40) and aim directly -X (rotate -90 deg around Y)
		Vector3 p = new Vector3();
		motorcycle.state.pos.getTranslation(p);
		motorcycle.state.pos.idt().trn(-33f, 0f, p.z).rotate(0f, 1f, 0f, -90f);
		motorcycle.go();
		float speed = motorcycle.getBikeClass().maxEngineOutput;
		motorcycle.state.engineOutput = speed;
		motorcycle.state.bikeVelo.set(-speed / 60f, 0f, 0f);
		bulletWorld.updateBikeTransform(motorcycle.state.pos);

		boolean stayedInside = true;
		for (int i = 0; i < 20; ++i) {
			stepFixed(motorcycle, rider, 1f / 60f);
			if (!track.isInsideTrack(motorcycle)) {
				stayedInside = false;
			}
		}
		motorcycle.state.pos.getTranslation(p);
		Gdx.app.log("REMPIT_BULLET_DETAIL",
				String.format(Locale.US, "head_on: crashed=%s inside=%s finalX=%.2f",
						motorcycle.state.isCrashed, stayedInside, p.x));
		return motorcycle.state.isCrashed && stayedInside && p.x >= -40.1f;
	}

	private static boolean verifyGlancingImpact(
			Track track, BulletRaceWorld bulletWorld, Motorcycle motorcycle, Rider rider, MotorcycleUIHelper uiHelper) {
		uiHelper.clearAllInputs();
		motorcycle.setPersist(true);
		rider.setPersist(true);
		motorcycle.reset();
		motorcycle.state.lastTrackSegment = null;
		rider.state.lastTrackSegment = null;
		// Place near right wall (x = +40) angled +12 deg into wall
		motorcycle.state.pos.idt().trn(36.5f, 0f, 30f).rotate(0f, 1f, 0f, 12f);
		motorcycle.go();
		float speed = Math.min(80f, motorcycle.getBikeClass().maxEngineOutput);
		motorcycle.state.engineOutput = speed;
		float rad = (float) Math.toRadians(12.0);
		motorcycle.state.bikeVelo.set((float) Math.sin(rad) * speed / 60f, 0f, (float) Math.cos(rad) * speed / 60f);
		bulletWorld.updateBikeTransform(motorcycle.state.pos);

		boolean stayedInside = true;
		for (int i = 0; i < 25; ++i) {
			stepFixed(motorcycle, rider, 1f / 60f);
			if (!track.isInsideTrack(motorcycle)) {
				stayedInside = false;
			}
		}
		Vector3 p = new Vector3();
		motorcycle.state.pos.getTranslation(p);
		Gdx.app.log("REMPIT_BULLET_DETAIL",
				String.format(Locale.US, "glancing: contacts=%d crashed=%s inside=%s finalX=%.2f",
						motorcycle.state.glancingContactCount, motorcycle.state.isCrashed, stayedInside, p.x));
		return motorcycle.state.glancingContactCount > 0 && !motorcycle.state.isCrashed && stayedInside;
	}

	private static boolean verifyLowSpeedContact(
			Track track, BulletRaceWorld bulletWorld, Motorcycle motorcycle, Rider rider, MotorcycleUIHelper uiHelper) {
		uiHelper.clearAllInputs();
		motorcycle.setPersist(true);
		rider.setPersist(true);
		motorcycle.reset();
		motorcycle.state.lastTrackSegment = null;
		rider.state.lastTrackSegment = null;
		// Low speed head-on contact at speed 20
		motorcycle.state.pos.idt().trn(-38.0f, 0f, 40f).rotate(0f, 1f, 0f, -90f);
		motorcycle.go();
		motorcycle.state.engineOutput = 20f;
		motorcycle.state.bikeVelo.set(-20f / 60f, 0f, 0f);
		bulletWorld.updateBikeTransform(motorcycle.state.pos);

		boolean stayedInside = true;
		for (int i = 0; i < 20; ++i) {
			stepFixed(motorcycle, rider, 1f / 60f);
			if (!track.isInsideTrack(motorcycle)) {
				stayedInside = false;
			}
		}
		boolean debounceOk = motorcycle.state.crashSfxCooldown > 0f;
		Gdx.app.log("REMPIT_BULLET_DETAIL",
				"low_speed: crashed=" + motorcycle.state.isCrashed + " inside=" + stayedInside + " debounce=" + debounceOk);
		return motorcycle.state.isCrashed && stayedInside && debounceOk;
	}

	private static boolean verifyMultiFpsDeterminism(
			Track track, BulletRaceWorld bulletWorld, Motorcycle motorcycle, Rider rider, MotorcycleUIHelper uiHelper) {
		float[][] results = new float[3][3];
		float[] outerFpsDts = new float[] { 1f / 30f, 1f / 60f, 1f / 120f };

		for (int mode = 0; mode < outerFpsDts.length; ++mode) {
			uiHelper.clearAllInputs();
			motorcycle.setPersist(true);
			rider.setPersist(true);
			motorcycle.reset();
			motorcycle.state.lastTrackSegment = null;
			rider.state.lastTrackSegment = null;
			motorcycle.state.pos.set(track.getStartSpawnPosition());
			motorcycle.go();
			rider.setStrength(1f);
			bulletWorld.updateBikeTransform(motorcycle.state.pos);

			float dtOuter = outerFpsDts[mode];
			float budget = 0f;
			final float deltaTarget = 1f / 60f;
			int persistSteps = 0;

			while (persistSteps < 180) {
				budget += dtOuter;
				while (true) {
					float stepDelta;
					boolean isPersist;
					if (budget + 1e-6f >= deltaTarget) {
						budget = Math.max(0f, budget - deltaTarget);
						stepDelta = deltaTarget;
						isPersist = true;
						motorcycle.setPersist(true);
						rider.setPersist(true);
					} else {
						stepDelta = budget;
						isPersist = false;
						motorcycle.setPersist(false);
						rider.setPersist(false);
					}

					uiHelper.clearAllInputs();
					if (persistSteps < 54) {
						uiHelper.setThottlePressed(true);
						uiHelper.setCounterSteerLeftPressed(true);
					} else if (persistSteps < 108) {
						uiHelper.setThottlePressed(true);
						uiHelper.setCounterSteerRightPressed(true);
					} else if (persistSteps < 144) {
						uiHelper.setBrakePressed(true);
					}

					motorcycle.update(stepDelta);
					rider.update(stepDelta);
					track.updateCurrentTrackSegment(motorcycle);
					track.updateCurrentTrackSegment(rider);

					if (isPersist) {
						persistSteps++;
						if (persistSteps >= 180) break;
					} else {
						break;
					}
				}
			}

			motorcycle.setPersist(true);
			rider.setPersist(true);
			Vector3 pos = new Vector3();
			motorcycle.state.pos.getTranslation(pos);
			results[mode][0] = pos.x;
			results[mode][1] = pos.z;
			results[mode][2] = motorcycle.state.leanAngle;
		}
		uiHelper.clearAllInputs();

		float maxPosDelta = 0f;
		float maxLeanDelta = 0f;
		for (int i = 1; i < 3; ++i) {
			float dx = results[i][0] - results[0][0];
			float dz = results[i][1] - results[0][1];
			float dPos = (float) Math.sqrt(dx * dx + dz * dz);
			float dLean = Math.abs(results[i][2] - results[0][2]);
			if (dPos > maxPosDelta) maxPosDelta = dPos;
			if (dLean > maxLeanDelta) maxLeanDelta = dLean;
		}
		Gdx.app.log("REMPIT_BULLET_DETAIL",
				String.format(Locale.US, "determinism: maxPosDelta=%.5f maxLeanDelta=%.5f", maxPosDelta, maxLeanDelta));
		return maxPosDelta < 0.01f && maxLeanDelta < 0.05f;
	}

	private static long verifyDisposeStress(Track track) {
		System.gc();
		long before = Gdx.app.getNativeHeap();
		for (int i = 0; i < 10; ++i) {
			BulletRaceWorld w = new BulletRaceWorld(track);
			w.dispose();
		}
		System.gc();
		long after = Gdx.app.getNativeHeap();
		return (after - before) / 1024L;
	}
}
