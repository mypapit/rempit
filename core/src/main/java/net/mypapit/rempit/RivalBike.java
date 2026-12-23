/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

import games.rednblack.miniaudio.MASound;
import net.mypapit.rempit.audio.RempitAudioEngine;
import net.mypapit.rempit.net.BikeContact;
import net.mypapit.rempit.net.RaceCourse;
import net.mypapit.rempit.net.RaceSession;
import net.mypapit.rempit.net.RaceState;
import net.mypapit.rempit.net.RivalMotion;

/** The other phone's bike and rider. It has no physics of its own: messages say where it is. */
final class RivalBike implements IMotorcycleInputMeters {
	private static final float FADE = 1.5f;
	/** Against {@link RivalVoice}'s level, which is set for three Outlaw rivals and a siren at once. */
	private static final float ENGINE_GAIN = 1.9f;
	/** A thrown rider moves by a fixed distance per step, as in the game's own physics. */
	private static final float STEP = 1 / 60f;

	private final RaceSession race;
	private final Track track;
	private final RivalMotion motion;
	private final Motorcycle bike;
	private final Rider rider;
	private RaceState shown;
	private float alpha = 1, stepTime;
	private RempitAudioEngine audio;
	private RivalVoice voice;
	private MASound crash, scrape;
	private final BikeContact contact;
	private float now, untilScrape;

	RivalBike(RaceSession race, Track track, RaceCourse course, Matrix4 start) {
		this.race = race;
		this.track = track;
		motion = new RivalMotion(course);
		contact = new BikeContact(course, race.isHost());
		bike = new MainMotorcycle(track, this, race.peerBike());
		rider = new Rider(track);
		rider.outfit = race.peerOutfit();
		bike.rider = rider;
		rider.motorcycle = bike;
		motion.add(stateAt(start, -100000, course, 0));
		update(0, 0);
	}

	/** Gives the bike its engine. Without this call it is silent. */
	void initAudio(RempitAudioEngine engine) {
		if (engine == null || !engine.isInitialized()) return;
		audio = engine;
		voice = new RivalVoice(engine, race.peerBike(), race.peerBike() == race.bike() ? .95f : 1f);
		crash = engine.createWorldSound("data/crashSound.wav", false, 10f, 300f, 1f);
		scrape = engine.createWorldSound("data/kneeDraggingSound.wav", false, 10f, 100f, 1f);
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
		this.now = now;
		RaceState newest = race.peerState();
		if (newest != null && newest != shown) {
			shown = newest;
			motion.add(newest);
		}
		Motorcycle.UpdateState b = bike.state;
		boolean crashed = motion.last().is(RaceState.CRASHED);
		// Before the bike moves on: the rider flies off with the speed and direction of the last drawing.
		if (crashed && !b.isCrashed) throwRider();
		else if (!crashed && b.isCrashed) rider.attach();
		motion.update(now, delta);
		if (race.isPeerGone()) alpha = Math.max(0, alpha - delta / FADE);

		RaceState s = motion.last();
		b.pos.setToTranslation(motion.x, 0, motion.z).rotate(0, 1, 0, motion.heading);
		b.leanAngle = motion.lean;
		b.lean.idt().rotate(0, 0, 1, motion.lean);
		b.engineOutput = motion.speed;
		b.isStandBy = s.speed == 0 && !crashed;
		b.isCrashed = crashed;
		b.stuntType = s.stunt;
		b.stuntPhase = s.phase;
		b.stuntPitch = motion.pitch;
		float spin = 36 * motion.speed * delta;
		b.frontWheelRot.rotate(1, 0, 0, spin);
		b.rearWheelRot.rotate(1, 0, 0, spin);
		track.updateCurrentTrackSegment(bike);
		track.updateCurrentTrackSegment(rider);
		if (rider.state.attached) {
			rider.update(delta);
			return;
		}
		stepTime = Math.min(stepTime + delta, .25f);
		for (; stepTime >= STEP; stepTime -= STEP) rider.update(STEP);
	}

	/** Shoves the player's bike when it touches this one. Call before the player's bike moves. */
	void push(Motorcycle player, RaceState own, float delta) {
		RaceState s = motion.last();
		boolean active = race.isStarted() && !race.isPeerGone() && !player.state.isStandBy && !player.state.isCrashed
				&& !s.is(RaceState.CRASHED);
		contact.update(own, motion, now - s.time / 1000f, active, delta);
		player.setPush(contact.pushX, contact.pushZ, contact.drag);
		untilScrape -= delta;
		if (contact.depth < .15f || untilScrape > 0) return;
		untilScrape = .6f;
		float x = (own.x + motion.x) / 2, z = (own.z + motion.z) / 2;
		player.fx.addSpark(.6f, x, .8f, z);
		ConfigHelper.vibrate(30);
		if (scrape == null) return;
		scrape.stop();
		scrape.setPosition(x, 1, z);
		scrape.setVolume(.6f);
		scrape.play();
	}

	private void throwRider() {
		Motorcycle.UpdateState b = bike.state;
		b.bikeVelo.set(0, 0, motion.speed * STEP).rot(b.pos);
		// The rider's own collision sound would also buzz this phone and start the announcer.
		b.crashSfxCooldown = 1;
		stepTime = 0;
		rider.detach();
		if (crash == null) return;
		crash.stop();
		crash.setPosition(motion.x, 1, motion.z);
		crash.play();
	}

	/**
	 * @param ear listener position
	 * @param vx  player velocity, units per second
	 */
	void updateSound(Vector3 ear, float vx, float vz, float delta) {
		if (voice == null) return;
		float output = Math.min(1, motion.speed / race.peerBike().maxEngineOutput);
		voice.update(motion.x, motion.z, motion.heading, motion.speed, output, motion.last().is(RaceState.THROTTLE),
				ear, vx, vz, bike.state.isCrashed ? 0 : alpha * ENGINE_GAIN, delta);
	}

	void mute() {
		if (voice != null) voice.mute();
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
		if (voice == null) return;
		voice.dispose();
		audio.disposeSound(crash);
		audio.disposeSound(scrape);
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
