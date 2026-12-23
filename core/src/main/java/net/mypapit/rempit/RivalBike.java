/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;

import net.mypapit.rempit.net.RaceCourse;
import net.mypapit.rempit.net.RaceSession;
import net.mypapit.rempit.net.RaceState;
import net.mypapit.rempit.net.RivalMotion;

/** The other phone's bike and rider. It has no physics of its own: messages say where it is. */
final class RivalBike implements IMotorcycleInputMeters {
	private static final float FADE = 1.5f;

	private final RaceSession race;
	private final Track track;
	private final RivalMotion motion;
	private final Motorcycle bike;
	private final Rider rider;
	private RaceState shown;
	private float alpha = 1;

	RivalBike(RaceSession race, Track track, RaceCourse course, Matrix4 start) {
		this.race = race;
		this.track = track;
		motion = new RivalMotion(course);
		bike = new MainMotorcycle(track, this, race.peerBike());
		rider = new Rider(track);
		bike.rider = rider;
		rider.motorcycle = bike;
		motion.add(stateAt(start, -100000, course, 0));
		update(0, 0);
	}

	/** Fills in place, heading and distance from a bike position. */
	static RaceState stateAt(Matrix4 pos, int time, RaceCourse course, int segment) {
		RaceState s = new RaceState();
		s.time = time;
		s.x = pos.val[Matrix4.M03];
		s.z = pos.val[Matrix4.M23];
		s.heading = (float) Math.toDegrees(Math.atan2(pos.val[Matrix4.M02], pos.val[Matrix4.M22]));
		s.distance = course.distance(segment, s.x, s.z);
		return s;
	}

	/** @param now race time in seconds */
	void update(float now, float delta) {
		RaceState newest = race.peerState();
		if (newest != null && newest != shown) {
			shown = newest;
			motion.add(newest);
		}
		motion.update(now, delta);
		if (race.isPeerGone()) alpha = Math.max(0, alpha - delta / FADE);

		RaceState s = motion.last();
		Motorcycle.UpdateState b = bike.state;
		b.pos.setToTranslation(motion.x, 0, motion.z).rotate(0, 1, 0, motion.heading);
		b.leanAngle = motion.lean;
		b.lean.idt().rotate(0, 0, 1, motion.lean);
		b.engineOutput = motion.speed;
		b.isStandBy = s.speed == 0 && !s.is(RaceState.CRASHED);
		b.isCrashed = s.is(RaceState.CRASHED);
		b.stuntType = s.stunt;
		b.stuntPhase = s.phase;
		b.stuntPitch = motion.pitch;
		float spin = 36 * motion.speed * delta;
		b.frontWheelRot.rotate(1, 0, 0, spin);
		b.rearWheelRot.rotate(1, 0, 0, spin);
		track.updateCurrentTrackSegment(bike);
		track.updateCurrentTrackSegment(rider);
		rider.update(delta);
	}

	void render(ShaderProgram shader, Camera camera) {
		shader.setUniformf("uGhost", alpha < 1 ? alpha : 0);
		rider.render(shader, camera);
		bike.render(shader, camera);
		shader.setUniformf("uGhost", 0);
	}

	boolean isVisible() {
		return alpha > 0;
	}

	float x() {
		return motion.x;
	}

	float z() {
		return motion.z;
	}

	float distance() {
		return motion.distance;
	}

	float speed() {
		return motion.speed;
	}

	void dispose() {
		bike.dispose();
		rider.dispose();
	}

	@Override
	public float getEngineAndBrakeMeter() {
		return motion.last().is(RaceState.THROTTLE) ? 1 : 0;
	}

	@Override
	public float getCounterSteeringMeter() {
		return 0;
	}

	@Override
	public float getLeanMeter() {
		return Math.max(-1, Math.min(1, motion.lean / 40));
	}

	@Override
	public void setMotorcycle(Motorcycle motorcycle) {
	}
}
