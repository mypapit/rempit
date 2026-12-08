/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

/**
 * Tunable thresholds for the three Rempit! stunts. Engine output units are the
 * same units used by {@link Motorcycle} (20 = idle crawl, 200 = top speed).
 * The HUD shows speed as engineOutput * {@link #KMH_PER_OUTPUT} km/h.
 */
public final class StuntTuning {
	private StuntTuning() {
	}

	public static final float KMH_PER_OUTPUT = 1.5f;

	/** Stunt button: Wheelie below this engine output, Superman at or above it. */
	public static float speedThreshold = 110f;

	// Wheelie: stunt button + sudden acceleration below speedThreshold.
	public static float wheelieMinThrottle = 0.5f;
	public static float wheelieMaxLean = 15f;
	public static float wheelieMinStrength = 0.25f;
	public static float wheelieMaxPitch = 32f;
	public static float wheeliePitchUpRate = 70f;
	public static float wheeliePitchDownRate = 55f;
	public static float wheelieSteeringScale = 0.5f;
	public static float wheelieStrengthDrain = 0.10f;
	public static float wheelieScoreRate = 40f;

	// Superman: stunt button at or above speedThreshold.
	public static float supermanMaxLean = 25f;
	public static float supermanMinStrength = 0.4f;
	public static float supermanAutoReturnStrength = 0.08f;
	public static float supermanPoseInTime = 0.3f;
	public static float supermanPoseOutTime = 0.35f;
	public static float supermanSteeringScale = 0.5f;
	public static float supermanStrengthDrain = 0.14f;
	public static float supermanScoreRate = 90f;

	// Wikang (stoppie): hard brake from speed down to a complete stop.
	public static float wikangMaxBrake = -0.5f;
	public static float wikangAbortBrake = -0.25f;
	public static float wikangMinEntrySpeed = 70f;
	/**
	 * Lowest wikang entry speed for any bike (45 = 67.5 km/h). Scaling the entry speed by top
	 * speed alone put the Kapcai 125 (top output 72) at 25 (38 km/h), so a normal brake after a
	 * short pull-away became a wikang that stopped the bike dead.
	 */
	public static float wikangMinEntryFloor = 45f;
	public static float wikangMaxLean = 20f;
	public static float wikangMinStrength = 0.2f;
	public static float wikangExtraDecel = 60f;
	public static float wikangMaxPitch = 18f;
	public static float wikangPitchRate = 60f;
	public static float wikangStrengthCost = 0.12f;
	public static float wikangBaseScore = 150f;

	/**
	 * Engine output a bike must be at when the hard brake starts for a wikang: the base entry
	 * speed scaled to the bike's top output, but never below {@link #wikangMinEntryFloor}.
	 */
	public static float wikangMinEntry(float maxEngineOutput) {
		return Math.max(wikangMinEntryFloor, wikangMinEntrySpeed * (maxEngineOutput / 200f));
	}

	/** Stunt score multiplier: low strength gives fewer points. */
	public static float strengthScoreFactor(float strength) {
		return 0.5f + strength;
	}
}
