/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FloatingStickTest {
	private final FloatingStick.Reading r = new FloatingStick.Reading();

	@Test
	void deadZoneIgnoresSmallThumbWobble() {
		r.set(10f, 0f, 100f);
		assertEquals(0f, r.x);
		assertEquals(0f, r.y);
	}

	@Test
	void fullDeflectionReachesOneAndClamps() {
		r.set(100f, 0f, 100f);
		assertEquals(1f, r.x, 1e-5f);
		r.set(-250f, 0f, 100f);
		assertEquals(-1f, r.x, 1e-5f);
	}

	@Test
	void halfDeflectionIsRescaledPastDeadZone() {
		r.set(56f, 0f, 100f);
		assertEquals(0.5f, r.x, 1e-3f);
	}

	@Test
	void upIsThrottleDownIsBrakeSidewaysIsNeither() {
		r.set(0f, 80f, 100f);
		assertTrue(r.throttle());
		assertFalse(r.brake());
		r.set(0f, -80f, 100f);
		assertTrue(r.brake());
		assertFalse(r.throttle());
		r.set(90f, 20f, 100f);
		assertFalse(r.throttle());
		assertFalse(r.brake());
	}

	@Test
	void lowerSensitivityGivesGentlerSteeringButSameFullLock() {
		FloatingStick.Reading gentle = new FloatingStick.Reading();
		gentle.steerExpo = FloatingStick.expoFor(1);
		FloatingStick.Reading sharp = new FloatingStick.Reading();
		sharp.steerExpo = FloatingStick.expoFor(10);
		gentle.set(56f, 0f, 100f);
		sharp.set(56f, 0f, 100f);
		assertTrue(gentle.x < sharp.x, "half push should steer less at low sensitivity");
		assertEquals(0.5f, sharp.x, 1e-3f);
		gentle.set(-100f, 0f, 100f);
		assertEquals(-1f, gentle.x, 1e-5f);
	}

	@Test
	void defaultSensitivityIsGentlerThanLinear() {
		assertTrue(FloatingStick.expoFor(ConfigHelper.STICK_SENSITIVITY_DEFAULT) > 1.3f);
		assertTrue(FloatingStick.radiusScaleFor(ConfigHelper.STICK_SENSITIVITY_DEFAULT) > 1f);
		assertEquals(ConfigHelper.STICK_SENSITIVITY_MAX, ConfigHelper.clampStickSensitivity(99));
		assertEquals(ConfigHelper.STICK_SENSITIVITY_MIN, ConfigHelper.clampStickSensitivity(-3));
	}
}
