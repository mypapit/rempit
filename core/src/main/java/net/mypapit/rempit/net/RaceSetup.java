/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.CircuitPreset;

/** The host's race choices. {@code revision} goes up with every change, so an old Ready never counts. */
public final class RaceSetup {
	public int revision;
	public CircuitPreset circuit = CircuitPreset.CLASSIC;
	public int seed = 1;
	public Scenery scenery = Scenery.STREET;
	public RideTime time = RideTime.DAY;
	/** Both riders use the host's bike. */
	public boolean sameBike = true;

	RaceSetup copy() {
		RaceSetup s = new RaceSetup();
		s.revision = revision;
		s.circuit = circuit;
		s.seed = seed;
		s.scenery = scenery;
		s.time = time;
		s.sameBike = sameBike;
		return s;
	}
}
