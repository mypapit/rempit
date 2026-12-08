/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.math.Vector3;
import net.mypapit.rempit.track.TrackSegment;

public interface ITrackee {
	public void getTrackeePos(Vector3 vec);
	public void setLastTrackSegment(TrackSegment ts);
	public TrackSegment getLastTrackSegment();
}
