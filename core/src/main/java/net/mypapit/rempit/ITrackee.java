package net.mypapit.rempit;

import com.badlogic.gdx.math.Vector3;
import net.mypapit.rempit.track.TrackSegment;

public interface ITrackee {
	public void getTrackeePos(Vector3 vec);
	public void setLastTrackSegment(TrackSegment ts);
	public TrackSegment getLastTrackSegment();
}
