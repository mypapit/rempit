/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Peripheral;
import com.badlogic.gdx.math.Vector3;

public class MotorcycleUIHelper {
	private int counterSteerLeftPressed = 0;
	private int counterSteerRightPressed = 0;
	private int leanLeftPressed = 0;
	private int leanRightPressed = 0;
	private int thottlePressed = 0;
	private int brakePressed = 0;
	private int stuntPressed = 0;
	private float counterSteerLeftJoystickReading = 0;
	private boolean stickThrottle = false;
	private boolean stickBrake = false;

	public void clearAllInputs() {
		counterSteerLeftPressed = 0;
		counterSteerRightPressed = 0;
		leanLeftPressed = 0;
		leanRightPressed = 0;
		thottlePressed = 0;
		brakePressed = 0;
		stuntPressed = 0;
		counterSteerLeftJoystickReading = 0;
		stickThrottle = false;
		stickBrake = false;
	}

	/** Throttle and brake from the floating stick's vertical axis. */
	public void setStickPedals(boolean throttle, boolean brake) {
		this.stickThrottle = throttle;
		this.stickBrake = brake;
	}

	public boolean isStickThrottle() {
		return stickThrottle;
	}

	public boolean isStickBrake() {
		return stickBrake;
	}

	public boolean isCounterSteerLeftPressed() {
		return counterSteerLeftPressed > 0;
	}

	public void setCounterSteerLeftPressed(boolean counterSteerLeftPressed) {
		if (counterSteerLeftPressed)
			++this.counterSteerLeftPressed;
		else if (this.counterSteerLeftPressed > 0)
			--this.counterSteerLeftPressed;
	}

	public boolean isCounterSteerRightPressed() {
		return counterSteerRightPressed > 0;
	}

	public void setCounterSteerRightPressed(boolean counterSteerRightPressed) {
		if (counterSteerRightPressed)
			++this.counterSteerRightPressed;
		else if (this.counterSteerRightPressed > 0)
			--this.counterSteerRightPressed;
	}

	public boolean isLeanLeftPressed() {
		return leanLeftPressed > 0;
	}

	public void setLeanLeftPressed(boolean leanLeftPressed) {
		if (leanLeftPressed)
			++this.leanLeftPressed;
		else if (this.leanLeftPressed > 0)
			--this.leanLeftPressed;
	}

	public boolean isLeanRightPressed() {
		return leanRightPressed > 0;
	}

	public void setLeanRightPressed(boolean leanRightPressed) {
		if (leanRightPressed)
			++this.leanRightPressed;
		else if (this.leanRightPressed > 0)
			--this.leanRightPressed;
	}

	public boolean isThottlePressed() {
		return thottlePressed > 0;
	}

	public void setThottlePressed(boolean thottlePressed) {
		if (thottlePressed)
			++this.thottlePressed;
		else if (this.thottlePressed > 0)
			--this.thottlePressed;
	}

	public boolean isBrakePressed() {
		return brakePressed > 0;
	}

	public void setBrakePressed(boolean brakePressed) {
		if (brakePressed)
			++this.brakePressed;
		else if (this.brakePressed > 0)
			--this.brakePressed;
	}

	public boolean isStuntPressed() {
		return stuntPressed > 0;
	}

	public void setStuntPressed(boolean pressed) {
		if (pressed)
			++this.stuntPressed;
		else if (this.stuntPressed > 0)
			--this.stuntPressed;
	}

	public float getCounterSteeringJoystickReading() {
		return this.counterSteerLeftJoystickReading;
	}

	public void setCounterSteeringJoystickReading(float reading) {
		this.counterSteerLeftJoystickReading = reading;
	}

	private final Vector3 tmpVec = new Vector3();

	private float getDeviceRotationInternal() {
		float gLen = tmpVec.set(Gdx.input.getAccelerometerX(), Gdx.input.getAccelerometerY(), Gdx.input.getAccelerometerZ()).len();
		if (gLen <= 0.0001f) return 0;
		float normalizedY = Math.max(-1f, Math.min(1f, Gdx.input.getAccelerometerY() / gLen));
		return (float) (Math.asin(normalizedY) * (180 / Math.PI));
	}

	private float lastDeviceRotation = 0;

	public float getDeviceRotation() {
		if (!Gdx.input.isPeripheralAvailable(Peripheral.Accelerometer)) return 0;
		float rCurrent = getDeviceRotationInternal() * 0.1f + 0.9f * lastDeviceRotation;
		lastDeviceRotation = rCurrent;
		return rCurrent;
	}

	public CharSequence formatDuration(float d) {
		StringBuilder sb = new StringBuilder();
		String min = Integer.toString((int) Math.floor(d / 60));
		d = d % 60;
		for (int i = 0; i < 2 - min.length(); ++i) sb.append('0');
		sb.append(min);
		sb.append(':');
		String sec = Integer.toString((int) Math.floor(d));
		d = d % 1;
		for (int i = 0; i < 2 - sec.length(); ++i) sb.append('0');
		sb.append(sec);
		sb.append(':');
		String mill = Integer.toString((int) Math.floor(d * 1000));
		for (int i = 0; i < 3 - mill.length(); ++i) sb.append('0');
		sb.append(mill);
		return sb;
	}
}
