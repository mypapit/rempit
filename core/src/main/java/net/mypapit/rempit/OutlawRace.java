package net.mypapit.rempit;

import java.util.List;
import net.mypapit.rempit.track.TrackSegment;

/** Fixed-step, non-contact sprint. Distances follow the course, not straight-line proximity. */
final class OutlawRace {
	static final class Rival {
		final float lane, pace;
		final int livery;
		float distance, speed, x, z, yaw, lean;
		boolean finished;

		Rival(float lane, float pace, int livery) {
			this.lane = lane;
			this.pace = pace;
			this.livery = livery;
		}
	}

	final Rival[] grid = {
		new Rival(-7, .94f, 3), // police
		new Rival(12, .81f, 4),
		new Rival(-23, .79f, 5)
	};
	private final float[] x, z, heading, bend;
	private final float length, finish, maxSpeed, acceleration;
	private boolean done;
	int place;

	OutlawRace(List<TrackSegment> road, float scale, ConfigHelper.BikeClass bike) {
		int n = road.size();
		x = new float[n];
		z = new float[n];
		heading = new float[n];
		bend = new float[n];
		for (int i = 0; i < n; i++) {
			TrackSegment s = road.get(i);
			x[i] = s.x1 * scale;
			z[i] = s.y1 * scale;
			heading[i] = (float)Math.atan2(s.x2-s.x1, s.y2-s.y1);
			if (i > 0) bend[i] = angle(heading[i]-heading[i-1]);
		}
		// All circuit generators use equal-length segments. Entering the last one finishes.
		length = (float)Math.hypot(x[1]-x[0],z[1]-z[0]);
		finish = (n-1)*length;
		maxSpeed = bike.maxEngineOutput;
		acceleration = bike.accelRate;
		reset();
	}

	void reset() {
		done = false;
		place = grid.length+1;
		for (int i = 0; i < grid.length; i++) {
			Rival r = grid[i];
			r.distance = length*.5f+18+i*10;
			r.speed = 0;
			r.finished = false;
			pose(r);
		}
	}

	private static float angle(float a) {
		return (float)Math.atan2(Math.sin(a),Math.cos(a));
	}

	private int segment(float distance) {
		return Math.min((int)(distance/length),x.length-2);
	}

	private void pose(Rival r) {
		int i = segment(r.distance);
		float t = r.distance/length-i;
		float turn = (1-t)*bend[i]+t*bend[i+1];
		float yaw = heading[i]+(t < .5f ? (t-.5f)*bend[i] : (t-.5f)*bend[i+1]);
		r.x = x[i]+(x[i+1]-x[i])*t+r.lane*(float)Math.cos(yaw);
		r.z = z[i]+(z[i+1]-z[i])*t-r.lane*(float)Math.sin(yaw);
		r.yaw = (float)Math.toDegrees(yaw);
		r.lean = Math.max(-38, Math.min(38,-turn*55*r.speed/maxSpeed));
	}

	void step(float dt, int playerSegment, float px, float pz) {
		if (done) return;
		float along = (px-x[playerSegment])*(float)Math.sin(heading[playerSegment])
				+ (pz-z[playerSegment])*(float)Math.cos(heading[playerSegment]);
		float player = playerSegment*length+Math.max(0,Math.min(length,along));
		place = 1;
		for (Rival r : grid) {
			if (!r.finished) {
				int i = segment(r.distance);
				// Brake before a tight bend and accelerate again on exit.
				float curve = Math.max(Math.abs(bend[i+1]),Math.abs(bend[i])*.6f);
				if (i+2 < bend.length) curve = Math.max(curve,.55f*Math.abs(bend[i+2]));
				float gap = player-r.distance;
				float chase = Math.max(-.19f,Math.min(.1f,gap/1200));
				float target = maxSpeed*(r.pace+chase)/(1+curve*1.35f);
				r.speed += Math.max(-dt*maxSpeed, Math.min(target-r.speed,dt*acceleration*(r.pace+.055f)));
				r.distance += dt*r.speed;
				r.finished = r.distance >= finish;
				pose(r);
			}
			if (r.finished || r.distance > player) place++;
		}
	}

	void finish() {
		if (done) return;
		done = true;
		place = 1;
		for (Rival r : grid) if (r.finished) place++;
	}
}
