/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static net.mypapit.rempit.ConfigHelper.BikeClass.*;
import static org.junit.jupiter.api.Assertions.*;

import com.badlogic.gdx.math.Matrix4;
import net.mypapit.rempit.ConfigHelper.BikeClass;
import org.junit.jupiter.api.Test;

class BikeHandlingTest {
	// The render prediction state uses the real physics without track, sound or GL side effects.
	private static class Ride implements IMotorcycleInputMeters {
		final Motorcycle bike;
		float steer, lean, throttle;

		Ride(BikeClass type, float speed) {
			bike = new MainMotorcycle(null, this, type);
			bike.rider = new Rider(null);
			bike.setPersist(false);
			bike.go();
			bike.state.engineOutput = speed;
		}

		void tick() { bike.update(1f / 60); }
		public float getEngineAndBrakeMeter() { return throttle; }
		public float getCounterSteeringMeter() { return steer; }
		public float getLeanMeter() { return lean; }
		public void setMotorcycle(Motorcycle motorcycle) {}
	}

	@Test
	void responseIsClampedAndMonotonic() {
		checkProfile(KAPCAI_125.handling, 1.18f, 1.02f, .60f);
		checkProfile(SPORT_250.handling, 1f, 1f, .50f);
		checkProfile(SUPERBIKE_1000.handling, .92f, .84f, .43f);
	}

	private void checkProfile(BikeHandling handling, float low, float high, float lifted) {
		assertEquals(low, handling.steeringResponse(0));
		assertEquals(low, handling.steeringResponse(.4f));
		assertEquals((low + high) / 2, handling.steeringResponse(.65f), .0001f);
		assertEquals(high, handling.steeringResponse(.9f), .0001f);
		assertEquals(high, handling.steeringResponse(1.2f), .0001f);
		for (int i = 0; i < 100; i++)
			assertTrue(handling.steeringResponse(i / 100f) >= handling.steeringResponse((i + 1) / 100f));
		assertEquals(1f, handling.wheelieSteering(0));
		assertEquals(lifted, handling.wheelieSteering(32), .0001f);
		assertEquals(lifted, handling.wheelieSteering(40), .0001f);
	}

	@Test
	void fullSteeringAtSixtyKmh() {
		checkTurns(KAPCAI_125, 11, 21);
		checkTurns(SPORT_250, 13, 25);
		checkTurns(SUPERBIKE_1000, 14, 27);
	}

	private void checkTurns(BikeClass type, int entry, int reversal) {
		Ride ride = new Ride(type, 40);
		ride.steer = 1;
		int count = 0;
		while (ride.bike.state.leanAngle < 20 && count < 60) {
			ride.tick();
			count++;
		}
		assertEquals(entry, count);
		ride.steer = -1;
		count = 0;
		while (ride.bike.state.leanAngle > -20 && count < 60) {
			ride.tick();
			count++;
		}
		assertEquals(reversal, count);
		assertEquals(1f, ride.bike.state.frontTraction);
	}

	@Test
	void combinedSteeringAndLeanAreSymmetric() {
		for (BikeClass type : BikeClass.values()) {
			Ride left = new Ride(type, 40);
			Ride right = new Ride(type, 40);
			left.steer = left.lean = 1;
			right.steer = right.lean = -1;
			for (int i = 0; i < 22; i++) {
				left.tick();
				right.tick();
				assertEquals(left.bike.state.leanAngle, -right.bike.state.leanAngle, .001f);
				assertEquals(left.bike.state.frontTraction, right.bike.state.frontTraction, .001f);
				assertTrue(Math.abs(left.bike.state.leanAngle) <= 55);
			}
		}
	}

	@Test
	void superbikeNeedsTheSmallestHighSpeedCorrection() {
		float sport = tapHeading(SPORT_250);
		assertTrue(tapHeading(SUPERBIKE_1000) < sport);
		assertTrue(tapHeading(KAPCAI_125) > sport);
	}

	private float tapHeading(BikeClass type) {
		Ride ride = new Ride(type, type.maxEngineOutput * .9f);
		ride.steer = 1;
		for (int i = 0; i < 10; i++) ride.tick();
		float[] pos = ride.bike.state.pos.val;
		return (float) Math.abs(Math.atan2(pos[Matrix4.M02], pos[Matrix4.M22]));
	}

	@Test
	void liftAndRecoveryUseSelectedBike() {
		checkWheelie(KAPCAI_125, 82, 29);
		checkWheelie(SPORT_250, 70, 35);
		checkWheelie(SUPERBIKE_1000, 62, 40);
	}

	private void checkWheelie(BikeClass type, float rate, int recovery) {
		Ride ride = new Ride(type, 40);
		ride.throttle = 1;
		ride.bike.stuntButtonHeld = true;
		ride.tick();
		ride.tick();
		assertEquals(rate / 60, ride.bike.state.stuntPitch, .001f);
		ride.bike.state.stuntPitch = 32;
		ride.bike.stuntButtonHeld = false;
		int ticks = 0;
		while (ride.bike.state.stuntPitch > 0 && ticks < 60) {
			ride.tick();
			ticks++;
		}
		assertEquals(recovery, ticks);
		assertEquals(Motorcycle.STUNT_NONE, ride.bike.state.stuntType);
	}

	@Test
	void aPushMovesTheBikeWithoutTippingIt() {
		Ride ride = new Ride(SPORT_250, 80), free = new Ride(SPORT_250, 80);
		ride.bike.setPush(6, 0, 10);
		for (int i = 0; i < 60; i++) {
			ride.tick();
			free.tick();
		}
		assertEquals(6, ride.bike.state.pos.val[Matrix4.M03] - free.bike.state.pos.val[Matrix4.M03], .01f);
		assertEquals(free.bike.state.engineOutput - 10, ride.bike.state.engineOutput, .01f);
		assertEquals(free.bike.state.leanAngle, ride.bike.state.leanAngle, .01f);
	}
}
