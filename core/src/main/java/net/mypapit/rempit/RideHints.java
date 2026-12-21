/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import net.mypapit.rempit.ConfigHelper.MotorcycleControlMode;

/** A hint only counts as seen after the rider dismisses it or sees it for three seconds. */
final class RideHints {
	private static final int STEER = 1, WHEELIE = 2, SUPERMAN = 4, WIKANG = 8;
	private final MotorcycleControlMode mode;
	private int seen, current;
	private float remaining, cooldown;
	private boolean pedals;

	RideHints(MotorcycleControlMode mode) {
		this.mode = mode;
		reload();
	}

	void reload() {
		seen = ConfigHelper.seenHints();
		pedals = ConfigHelper.stickPedals();
		current = 0;
		cooldown = .4f;
	}

	void dismiss() {
		if (current == 0) return;
		seen |= current;
		ConfigHelper.setSeenHints(seen);
		current = 0;
		cooldown = 2;
	}

	String update(float dt, Motorcycle bike, boolean busy, boolean ready) {
		if (busy || bike.state.isCrashed || bike.state.stuntType != Motorcycle.STUNT_NONE) {
			current = 0;
			return null;
		}
		cooldown -= dt;
		if (cooldown > 0) return null;
		int next = 0;
		if ((seen & STEER) == 0) next = STEER;
		else if (ready && bike.isSupermanSpeed() && (seen & SUPERMAN) == 0) next = SUPERMAN;
		else if (ready && !bike.isSupermanSpeed() && (seen & WHEELIE) == 0) next = WHEELIE;
		else if ((seen & WIKANG) == 0 && !bike.state.isStandBy && Math.abs(bike.state.leanAngle) < 5
				&& bike.state.engineOutput >= StuntTuning.wikangMinEntry(bike.getBikeClass().maxEngineOutput)
				&& bike.rider.getStrength() >= StuntTuning.wikangMinStrength) next = WIKANG;
		if (next != current) {
			current = next;
			remaining = 3;
		}
		remaining -= dt;
		if (remaining <= 0) dismiss();
		switch (current) {
		case STEER:
			if (ConfigHelper.usesTilt(mode)) return "Tilt left or right to lean";
			if (mode == MotorcycleControlMode.FloatingStick)
				return pedals ? "Slide to steer · Up for gas, down to brake" : "Slide sideways to steer · Tap GAS";
			if (mode == MotorcycleControlMode.CombinedJoystick) return "Move the stick to steer";
			return "Hold the arrows to steer";
		case WHEELIE: return "Hold Stunt while accelerating for a wheelie";
		case SUPERMAN: return "Hold Stunt now for Superman";
		case WIKANG: return "Brake hard in a straight line for Wikang";
		default: return null;
		}
	}
}
