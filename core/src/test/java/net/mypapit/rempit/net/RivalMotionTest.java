/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.track.CircuitPreset;

/** Rides a bike along real circuits and sends it through links as slow as the ones measured on two phones. */
class RivalMotionTest {
	private static final float SCALE = 40, FRAME = 1 / 60f;

	private static RaceCourse course(CircuitPreset circuit) {
		return new RaceCourse(circuit.createDuelGenerator(5).generate().trackSegments, SCALE);
	}

	/** A superbike that brakes and accelerates hard and moves across the road. */
	private static RaceState truth(RaceCourse c, float t) {
		RaceState s = new RaceState();
		s.time = Math.round(t * 1000);
		s.speed = 140 + 50 * (float) Math.sin(.7f * t);
		s.distance = 100 + 140 * t - 50 / .7f * ((float) Math.cos(.7f * t) - 1);
		float side = 12 * (float) Math.sin(.9f * t), sideways = 12 * .9f * (float) Math.cos(.9f * t);
		c.at(s.distance, side);
		s.x = c.outX;
		s.z = c.outZ;
		s.heading = (float) Math.toDegrees(c.outHeading + Math.atan2(sideways, s.speed));
		return s;
	}

	private record Sent(float arrives, RaceState state) {
	}

	/** Returns the median and 95th percentile error, and the largest jump of the error between frames. */
	private static float[] ride(CircuitPreset circuit, int typical, int worst) {
		RaceCourse c = course(circuit);
		RivalMotion m = new RivalMotion(c);
		Random random = new Random(11);
		ArrayDeque<Sent> air = new ArrayDeque<>();
		int frames = 40 * 60, n = 0;
		float[] errors = new float[frames];
		float lastArrival = 0, jump = 0, beforeX = 0, beforeZ = 0;
		for (int f = 0; f < frames; f++) {
			float t = f * FRAME;
			RaceState now = truth(c, t);
			if (f % 3 == 0) {
				// Half the messages near the typical delay, the rest spread up to the worst.
				float delay = typical + (random.nextBoolean() ? 0 : random.nextFloat() * (worst - typical));
				lastArrival = Math.max(lastArrival, t + delay / 1000);
				air.add(new Sent(lastArrival, now));
			}
			while (!air.isEmpty() && air.peek().arrives <= t) m.add(air.poll().state);
			if (m.last() == null) continue;
			m.update(t, FRAME);
			float ex = m.x - now.x, ez = m.z - now.z;
			if (t > 2) {
				errors[n++] = (float) Math.hypot(ex, ez);
				jump = Math.max(jump, (float) Math.hypot(ex - beforeX, ez - beforeZ));
			}
			beforeX = ex;
			beforeZ = ez;
		}
		errors = Arrays.copyOf(errors, n);
		Arrays.sort(errors);
		System.out.printf("%s %d/%d ms: error median %.2f, 95%% %.2f, largest %.2f, jump %.2f%n", circuit, typical, worst,
				errors[n / 2], errors[n * 95 / 100], errors[n - 1], jump);
		return new float[] { errors[n / 2], errors[n * 95 / 100], jump };
	}

	/** A bike is about 5 units long and a superbike covers more than 3 units in a frame. */
	@Test
	void theRivalStaysCloseToTheTruthAtEveryMeasuredDistance() {
		for (CircuitPreset circuit : CircuitPreset.values()) {
			float[] near = ride(circuit, 15, 20), room = ride(circuit, 32, 50), far = ride(circuit, 200, 350);
			assertTrue(near[1] < .5f && near[2] < .5f, "1 m: " + Arrays.toString(near));
			assertTrue(room[1] < 1 && room[2] < .5f, "5 m: " + Arrays.toString(room));
			assertTrue(far[0] < 5 && far[1] < 10 && far[2] < 2.5f, "10 m: " + Arrays.toString(far));
		}
	}

	@Test
	void aSilentRivalEasesToAStop() {
		RaceCourse c = course(CircuitPreset.HIGHWAY);
		RivalMotion m = new RivalMotion(c);
		RaceState s = truth(c, 1);
		m.add(s);
		float before = 0;
		for (float t = 1; t < 6; t += FRAME) {
			before = m.distance;
			m.update(t, FRAME);
		}
		assertEquals(before, m.distance, .01f);
		assertTrue(m.distance - s.distance < s.speed * .76f);
	}

	@Test
	void aRecoveredBikeJumpsInsteadOfGlidingBack() {
		RaceCourse c = course(CircuitPreset.CLASSIC);
		RivalMotion m = new RivalMotion(c);
		RaceState crashed = truth(c, 1);
		crashed.flags = RaceState.CRASHED;
		m.add(crashed);
		m.update(1, FRAME);
		assertEquals(crashed.x, m.x, .001f);
		RaceState back = truth(c, 1.2f);
		back.time = 3000;
		back.speed = 0;
		m.add(back);
		m.update(3, FRAME);
		assertEquals(back.x, m.x, .001f);
		assertEquals(back.z, m.z, .001f);
	}

	/** A bike that falls at one second, bounces sideways and slides on, with a fixed delay. */
	private static float slideError(int delay) {
		RivalMotion m = new RivalMotion(course(CircuitPreset.CLASSIC));
		List<RaceState> sent = new ArrayList<>();
		float worst = 0;
		int next = 0;
		for (int frame = 0; frame < 150; frame++) {
			float t = frame * FRAME, slid = 40 * (1 - (float) Math.exp(-Math.max(0, t - 1)));
			RaceState now = new RaceState();
			now.time = Math.round(t * 1000);
			now.x = 500 + slid;
			now.z = 500 - 2 * slid;
			now.flags = t >= 1 ? RaceState.CRASHED : 0;
			if (frame % 3 == 0) sent.add(now);
			while (next < sent.size() && sent.get(next).time + delay <= now.time) m.add(sent.get(next++));
			m.update(t, FRAME);
			if (t > 1.6f) worst = Math.max(worst, (float) Math.hypot(m.x - now.x, m.z - now.z));
		}
		return worst;
	}

	@Test
	void aFallenBikeKeepsSliding() {
		assertTrue(slideError(32) < 1, "5 m: " + slideError(32));
		assertTrue(slideError(200) < 3, "10 m: " + slideError(200));
	}

	@Test
	void anOlderMessageIsIgnored() {
		RaceCourse c = course(CircuitPreset.CLASSIC);
		RivalMotion m = new RivalMotion(c);
		RaceState newer = truth(c, 2);
		m.add(newer);
		m.add(truth(c, 1));
		assertEquals(newer, m.last());
	}

	@Test
	void progressIsMeasuredAlongTheRoad() {
		RaceCourse c = course(CircuitPreset.CLASSIC);
		c.at(850, 5);
		assertEquals(850, c.distance(10, c.outX, c.outZ), 3);
		assertEquals(5, c.side(850, c.outX, c.outZ), .01f);
	}
}
