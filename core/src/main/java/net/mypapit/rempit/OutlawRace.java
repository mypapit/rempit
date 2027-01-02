package net.mypapit.rempit;

import java.util.List;
import net.mypapit.rempit.track.TrackSegment;

/**
 * Fixed-step, non-contact sprint. Distances follow the course, not straight-line proximity.
 * Call {@link #present} once per drawn frame to place the rivals between steps.
 */
final class OutlawRace {
	static final class Rival {
		final float lane, pace;
		final int livery;
		float distance, speed, x, z, yaw, lean;
		/** Sideways move away from the player, added to the lane. */
		float shift;
		private float runOffBrake;
		boolean finished;
		/** False while braking, for the engine sound. */
		boolean throttle;

		Rival(float lane, float pace, int livery) {
			this.lane = lane;
			this.pace = pace;
			this.livery = livery;
		}
	}

	/** Share of the top speed each rival aims for: police, Jebat, Kilat. Easy is the tuning from before levels existed. */
	private static final float[][] PACE = {{.94f,.81f,.79f}, {.95f,.90f,.86f}, {.98f,.95f,.92f}};
	/** Extra pace for a rival that is far behind the player. */
	private static final float[] CATCH_UP = {.1f,.05f,.08f};
	/** Pace given up by a rival that is far ahead of the player. */
	private static final float[] EASE_OFF = {.19f,.19f,.12f};
	/** How much rivals slow for bends. Easy rivals brake so much that they are no match on twisty circuits. */
	private static final float[] BEND_CARE = {1.35f,.25f,.1f};

	final Rival[] grid;
	private final float catchUp, easeOff, bendCare;
	/** Rivals keep this far to the side of the player when they share a lane. */
	private static final float CLEARANCE = 5;
	private static final float SHIFT_SPEED = 10;
	/** Segments used to stop after the line. The road is drawn for six. */
	private static final float RUN_OFF = 4;

	private final float[] x, z, heading, bend;
	private final float length, finish, maxSpeed, acceleration;
	private boolean done;
	int place;

	OutlawRace(List<TrackSegment> road, float scale, ConfigHelper.BikeClass bike, ConfigHelper.OutlawLevel level) {
		float[] pace = PACE[level.ordinal()];
		grid = new Rival[]{
			new Rival(-7, pace[0], 3), // police
			new Rival(12, pace[1], 4),
			new Rival(-23, pace[2], 5)
		};
		catchUp = CATCH_UP[level.ordinal()];
		easeOff = EASE_OFF[level.ordinal()];
		bendCare = BEND_CARE[level.ordinal()];
		int n = road.size();
		// One extra point closes the last segment, so rivals can roll on past the line.
		x = new float[n+1];
		z = new float[n+1];
		heading = new float[n];
		bend = new float[n+1];
		for (int i = 0; i < n; i++) {
			TrackSegment s = road.get(i);
			x[i] = s.x1 * scale;
			z[i] = s.y1 * scale;
			heading[i] = (float)Math.atan2(s.x2-s.x1, s.y2-s.y1);
			if (i > 0) bend[i] = angle(heading[i]-heading[i-1]);
		}
		TrackSegment last = road.get(n-1);
		x[n] = last.x2 * scale;
		z[n] = last.y2 * scale;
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
			r.shift = 0;
			r.finished = false;
			r.throttle = false;
		}
		present(0);
	}

	/** Speed as a share of the top speed, 0..1. */
	float output(Rival r) {
		return Math.min(1,r.speed/maxSpeed);
	}

	private static float angle(float a) {
		return (float)Math.atan2(Math.sin(a),Math.cos(a));
	}

	private int segment(float distance) {
		return Math.min((int)(distance/length),heading.length-1);
	}

	/** Places every rival {@code ahead} seconds after the last step. */
	void present(float ahead) {
		for (Rival r : grid) pose(r,ahead);
	}

	private void pose(Rival r, float ahead) {
		float distance = r.distance+r.speed*ahead;
		int i = segment(distance);
		float t = distance/length-i;
		float lane = r.lane+r.shift;
		float turn = (1-t)*bend[i]+t*bend[i+1];
		float yaw = heading[i]+(t < .5f ? (t-.5f)*bend[i] : (t-.5f)*bend[i+1]);
		r.x = x[i]+(x[i+1]-x[i])*t+lane*(float)Math.cos(yaw);
		r.z = z[i]+(z[i+1]-z[i])*t-lane*(float)Math.sin(yaw);
		r.yaw = (float)Math.toDegrees(yaw);
		r.lean = Math.max(-38, Math.min(38,-turn*55*r.speed/maxSpeed));
	}

	void step(float dt, int playerSegment, float px, float pz) {
		float dx = px-x[playerSegment], dz = pz-z[playerSegment];
		float sin = (float)Math.sin(heading[playerSegment]), cos = (float)Math.cos(heading[playerSegment]);
		float along = dx*sin+dz*cos, side = dx*cos-dz*sin;
		float player = playerSegment*length+Math.max(0,Math.min(length,along));
		int position = 1;
		for (Rival r : grid) {
			if (r.finished) {
				r.throttle = false;
				r.speed = Math.max(0,r.speed-dt*r.runOffBrake);
				r.distance += dt*r.speed;
			} else {
				int i = segment(r.distance);
				// Brake before a tight bend and accelerate again on exit.
				float curve = Math.max(Math.abs(bend[i+1]),Math.abs(bend[i])*.6f);
				if (i+2 < bend.length) curve = Math.max(curve,.55f*Math.abs(bend[i+2]));
				float gap = player-r.distance;
				float chase = Math.max(-easeOff,Math.min(catchUp,gap/1200));
				float target = maxSpeed*(r.pace+chase)/(1+curve*bendCare);
				r.throttle = target > r.speed-maxSpeed*.02f;
				r.speed += Math.max(-dt*maxSpeed, Math.min(target-r.speed,dt*acceleration*(r.pace+.055f)));
				r.distance += dt*r.speed;
				r.finished = r.distance >= finish;
				r.runOffBrake = r.speed*r.speed/(2*RUN_OFF*length);
			}
			float dodge = 0;
			if (Math.abs(player-r.distance) < 15+r.speed*.5f && Math.abs(side-r.lane) < CLEARANCE)
				dodge = side+Math.copySign(CLEARANCE,r.lane+r.shift-side)-r.lane;
			r.shift += Math.max(-dt*SHIFT_SPEED,Math.min(dt*SHIFT_SPEED,dodge-r.shift));
			if (r.finished || r.distance > player) position++;
		}
		// The rivals keep riding after the player finishes, but the result stands.
		if (!done) place = position;
	}

	void finish() {
		if (done) return;
		done = true;
		place = 1;
		for (Rival r : grid) if (r.finished) place++;
	}
}
