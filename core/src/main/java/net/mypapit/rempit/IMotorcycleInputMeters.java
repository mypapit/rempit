/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

public interface IMotorcycleInputMeters {
	public float getEngineAndBrakeMeter();
	public float getCounterSteeringMeter();
	public float getLeanMeter();
	public void setMotorcycle(Motorcycle motorcycle);
}
