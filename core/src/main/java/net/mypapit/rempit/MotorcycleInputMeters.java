/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

public class MotorcycleInputMeters implements IMotorcycleInputMeters {
	private final MotorcycleUIHelper uiHelper;
	private final boolean useLeanDeviceRot;

	public MotorcycleInputMeters(MotorcycleUIHelper uiHelper,
			boolean useLeanDeviceRot) {
		this.uiHelper = uiHelper;
		this.useLeanDeviceRot = useLeanDeviceRot;
	}

	@Override
	public float getEngineAndBrakeMeter() {
		if (Gdx.input.isKeyPressed(Input.Keys.S) ||
			uiHelper.isBrakePressed() || uiHelper.isStickBrake())
			return -1;
		if (Gdx.input.isKeyPressed(Input.Keys.W) ||
			uiHelper.isThottlePressed() || uiHelper.isStickThrottle())
			return 1;
		return 0;
	}

	@Override
	public float getCounterSteeringMeter() {
		float counterSteeringMeter = 0;
		if (Gdx.input.isKeyPressed(Input.Keys.Q)) counterSteeringMeter = -1;
		if (Gdx.input.isKeyPressed(Input.Keys.E)) counterSteeringMeter = 1;
		if (!(uiHelper.isCounterSteerLeftPressed() &&
				uiHelper.isCounterSteerRightPressed())) {
			if (uiHelper.isCounterSteerLeftPressed()) counterSteeringMeter = -1;
			if (uiHelper.isCounterSteerRightPressed()) counterSteeringMeter = 1;
		}
		if (counterSteeringMeter == 0)
			counterSteeringMeter = uiHelper.getCounterSteeringJoystickReading();
		return counterSteeringMeter;
	}

	@Override
	public float getLeanMeter() {
		float leanMeter = 0;
		if (Gdx.input.isKeyPressed(Input.Keys.A)) leanMeter = -1;
		if (Gdx.input.isKeyPressed(Input.Keys.D)) leanMeter = 1;
		if (!(uiHelper.isLeanLeftPressed() &&
				uiHelper.isLeanRightPressed())) {
			if (uiHelper.isLeanLeftPressed()) leanMeter = -1;
			if (uiHelper.isLeanRightPressed()) leanMeter = 1;
		}
		if (useLeanDeviceRot && leanMeter == 0) return uiHelper.tiltSteering();
		return leanMeter;
	}

	@Override
	public void setMotorcycle(Motorcycle motorcycle) {
	}
}
