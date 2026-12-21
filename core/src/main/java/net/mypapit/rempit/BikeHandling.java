/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */
package net.mypapit.rempit;

/** Immutable input response and wheelie tuning. Angular rates are degrees per second. */
public enum BikeHandling {
	AGILE(1.18f, 1.02f, 82f, 68f, .60f),
	BALANCED(1f, 1f, 70f, 55f, .50f),
	STABLE(.92f, .84f, 62f, 48f, .43f);

	private final float lowSpeedResponse;
	private final float highSpeedResponse;
	public final float wheelieLiftRate;
	public final float wheelieRecoveryRate;
	private final float fullLiftSteering;

	BikeHandling(float lowSpeedResponse, float highSpeedResponse, float wheelieLiftRate,
			float wheelieRecoveryRate, float fullLiftSteering) {
		this.lowSpeedResponse = lowSpeedResponse;
		this.highSpeedResponse = highSpeedResponse;
		this.wheelieLiftRate = wheelieLiftRate;
		this.wheelieRecoveryRate = wheelieRecoveryRate;
		this.fullLiftSteering = fullLiftSteering;
	}

	/** Smoothly reduce sensitivity between 40% and 90% of the bike's top speed. */
	public float steeringResponse(float speedFraction) {
		float t = Math.max(0f, Math.min(1f, (speedFraction - .4f) / .5f));
		return lowSpeedResponse + (highSpeedResponse - lowSpeedResponse) * t * t * (3f - 2f * t);
	}

	public float wheelieSteering(float pitch) {
		float lift = Math.min(1f, Math.abs(pitch) / StuntTuning.wheelieMaxPitch);
		return 1f - (1f - fullLiftSteering) * lift;
	}
}
