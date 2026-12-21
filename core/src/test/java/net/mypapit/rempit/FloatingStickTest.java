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
import com.badlogic.gdx.scenes.scene2d.InputListener;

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

	@Test
	void edgeTouchesAreNeutralAndOnlyTheOwnerCanMoveOrRelease() {
		FloatingStick stick = new FloatingStick();
		stick.layout(0, 0, 400, 240, 70, false);
		stick.setPedalsEnabled(false);
		InputListener listener = (InputListener)stick.getListeners().first();
		assertTrue(listener.touchDown(null, 1, 1, 0, 0));
		assertEquals(0f, stick.getSteer());
		assertFalse(listener.touchDown(null, 30, 100, 1, 0));
		listener.touchDragged(null, 180, 180, 1);
		assertEquals(0f, stick.getSteer());
		listener.touchDragged(null, 180, 180, 0);
		assertEquals(1f, stick.getSteer());
		assertFalse(stick.isThrottle());
		listener.touchUp(null, 180, 180, 1, 0);
		assertTrue(stick.isActive());
		listener.touchUp(null, 180, 180, 0, 0);
		assertFalse(stick.isActive());
		assertEquals(0f, stick.getSteer());
		stick.setPedalsEnabled(true);
		listener.touchDown(null, 399, 239, 1, 0);
		assertFalse(stick.isThrottle());
		listener.touchDragged(null, 360, 80, 1);
		assertTrue(stick.isBrake());
		stick.layout(0, 0, 400, 240, 70, true);
		assertFalse(stick.isBrake());
		assertFalse(stick.isActive());
	}

	@Test
	void releasingOneFingerKeepsOtherActionsUntilInterrupted() {
		MotorcycleUIHelper controls = new MotorcycleUIHelper();
		controls.setThottlePressed(true);
		controls.setThottlePressed(true);
		controls.setStuntPressed(true);
		controls.setThottlePressed(false);
		assertTrue(controls.isThottlePressed());
		assertTrue(controls.isStuntPressed());
		controls.setStickPedals(false,true);
		controls.clearAllInputs();
		assertFalse(controls.isThottlePressed());
		assertFalse(controls.isStickBrake());
		assertFalse(controls.isStuntPressed());
	}

	@Test
	void brakingOverridesThrottleAcrossStickAndButtons() {
		com.badlogic.gdx.Input previous = com.badlogic.gdx.Gdx.input;
		try {
			com.badlogic.gdx.Gdx.input = (com.badlogic.gdx.Input)java.lang.reflect.Proxy.newProxyInstance(
					getClass().getClassLoader(), new Class<?>[]{com.badlogic.gdx.Input.class},
					(proxy, method, args) -> {
						if ("isKeyPressed".equals(method.getName())) return false;
						throw new AssertionError(method.getName());
					});
			MotorcycleUIHelper controls = new MotorcycleUIHelper();
			MotorcycleInputMeters meter = new MotorcycleInputMeters(controls, false);
			controls.setStickPedals(true, false);
			controls.setBrakePressed(true);
			assertEquals(-1f, meter.getEngineAndBrakeMeter());
			controls.setBrakePressed(false);
			assertEquals(1f, meter.getEngineAndBrakeMeter());
			controls.setThottlePressed(true);
			controls.setStickPedals(false, true);
			assertEquals(-1f, meter.getEngineAndBrakeMeter());
			controls.clearAllInputs();
			assertEquals(0f, meter.getEngineAndBrakeMeter());
		} finally {
			com.badlogic.gdx.Gdx.input = previous;
		}
	}
}
