/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.List;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.track.TrackSegment;

/** Two phones that each see the other bike late and push only their own. */
class BikeContactTest {
	private static final float FRAME = 1 / 60f;
	private static final RaceCourse ROAD = straight();

	private static RaceCourse straight() {
		TrackSegment[] road = new TrackSegment[60];
		for (int i = 0; i < road.length; i++) {
			TrackSegment s = road[i] = new TrackSegment();
			s.y1 = i;
			s.y2 = i + 1;
		}
		return new RaceCourse(List.of(road), 40);
	}

	private static final class Phone {
		final BikeContact contact;
		final RivalMotion rival = new RivalMotion(ROAD);
		final ArrayDeque<RaceState> air = new ArrayDeque<>();
		float x, z, speed, sideways, mostSideways, startSpeed;

		Phone(boolean host, float x, float z, float speed) {
			contact = new BikeContact(ROAD, host);
			this.x = x;
			this.z = z;
			this.speed = startSpeed = speed;
		}

		RaceState state(float t) {
			RaceState s = new RaceState();
			s.time = Math.round(t * 1000);
			s.x = x;
			s.z = s.distance = z;
			s.speed = speed;
			s.heading = (float) Math.toDegrees(Math.atan2(sideways, speed));
			return s;
		}

		void ride(float t, int delay) {
			while (!air.isEmpty() && air.peek().time + delay <= t * 1000) rival.add(air.poll());
			if (rival.last() != null) {
				rival.update(t, FRAME);
				contact.update(state(t), rival, t - rival.last().time / 1000f, true, FRAME);
			}
			float before = x;
			x += (sideways + contact.pushX) * FRAME;
			z += (speed + contact.pushZ) * FRAME;
			speed -= contact.drag * FRAME;
			mostSideways = Math.max(mostSideways, Math.abs(x - before) / FRAME);
		}
	}

	/** Returns the smallest distance between the lines of the two bikes while they are side by side. */
	private static float ride(Phone a, Phone b, int delay, float seconds) {
		float closest = 99;
		for (int f = 0; f < seconds * 60; f++) {
			float t = f * FRAME;
			if (f % 3 == 0) {
				a.air.add(b.state(t));
				b.air.add(a.state(t));
			}
			a.ride(t, delay);
			b.ride(t, delay);
			if (Math.abs(a.z - b.z) < 2) closest = Math.min(closest, Math.abs(a.x - b.x));
		}
		return closest;
	}

	@Test
	void leaningOnTheOtherBikeMovesItAside() {
		for (int delay : new int[] { 15, 32, 50 }) {
			Phone a = new Phone(true, -5, 100, 100), b = new Phone(false, 0, 100, 100);
			a.sideways = 5;
			float closest = ride(a, b, delay, 3);
			assertTrue(closest > 1.5f, delay + " ms: middles " + closest + " apart");
			assertTrue(b.x > 3, delay + " ms: pushed to " + b.x);
			assertTrue(b.mostSideways <= 12.01f, "gentle: " + b.mostSideways);
			assertTrue(b.speed > 90, "speed " + b.speed);
		}
	}

	@Test
	void aBikeFromBehindSlowsAndSlidesPast() {
		Phone a = new Phone(true, 0, 50, 130), b = new Phone(false, 0, 100, 90);
		ride(a, b, 32, 5);
		assertTrue(a.z > b.z + 10, "still behind: " + (a.z - b.z));
		assertTrue(a.speed > 105 && a.speed < 130, "faster bike " + a.speed);
		assertTrue(b.speed > 85, "slower bike " + b.speed);
		assertTrue(a.x * b.x < 0, a.x + " and " + b.x);
	}

	@Test
	void bikesInLineArePushedApart() {
		Phone a = new Phone(true, 0, 100, 60), b = new Phone(false, 0, 100, 60);
		ride(a, b, 50, 2);
		assertTrue(Math.abs(a.x - b.x) > 2.3f, "middles " + Math.abs(a.x - b.x) + " apart");
	}

	@Test
	void nobodyIsPushedIntoTheRail() {
		Phone a = new Phone(true, 30, 100, 100), b = new Phone(false, 33, 100, 100);
		a.sideways = 4;
		ride(a, b, 32, 3);
		assertTrue(b.x < 35, "pushed to " + b.x);
	}

	@Test
	void aSlowLinkMeansNoContact() {
		Phone a = new Phone(true, 0, 100, 100), b = new Phone(false, 1, 100, 100);
		ride(a, b, 400, 2);
		assertEquals(0, a.x);
		assertEquals(1, b.x);
		assertEquals(a.startSpeed, a.speed);
	}
}
