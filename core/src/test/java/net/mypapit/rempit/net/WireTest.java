/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.RiderOutfit;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.CircuitPreset;

class WireTest {
	private static final class Log implements Wire.Handler {
		String last = "";

		@Override
		public void onHello(int protocol, String app, String name) {
			last = "hello " + protocol + " " + app + " " + name;
		}

		@Override
		public void onSetup(RaceSetup s) {
			last = "setup " + s.revision + " " + s.circuit + " " + s.seed + " " + s.scenery + " " + s.time + " " + s.sameBike;
		}

		@Override
		public void onRider(int revision, BikeClass bike, RiderOutfit outfit, boolean ready) {
			last = "rider " + revision + " " + bike + " " + Integer.toHexString(outfit.pack()) + " " + ready;
		}

		@Override
		public void onPing(long t0) {
			last = "ping " + t0;
		}

		@Override
		public void onPong(long t0, long t1, long t2) {
			last = "pong " + t0 + " " + t1 + " " + t2;
		}

		@Override
		public void onBye() {
			last = "bye";
		}

		@Override
		public void onTrack(BikeClass hostBike, BikeClass guestBike, float[] geometry) {
			last = "track " + hostBike + " " + guestBike + " " + Arrays.toString(geometry);
		}

		@Override
		public void onLoaded(int checksum) {
			last = "loaded " + checksum;
		}

		@Override
		public void onGo(long start) {
			last = "go " + start;
		}

		@Override
		public void onState(RaceState s) {
			last = "state " + s.time + " " + s.x + " " + s.z + " " + s.heading + " " + s.distance + " " + s.speed + " "
					+ s.lean + " " + s.pitch + " " + s.stunt + " " + s.phase + " " + s.flags;
		}

		@Override
		public void onFinish(int raceMs) {
			last = "finish " + raceMs;
		}
	}

	private static RaceSetup setup() {
		RaceSetup s = new RaceSetup();
		s.revision = 7;
		s.circuit = CircuitPreset.CITY;
		s.seed = 999999999;
		s.scenery = Scenery.FLYOVER_KL;
		s.time = RideTime.NIGHT;
		s.sameBike = false;
		return s;
	}

	private static float[] geometry() {
		float[] g = new float[2 * Wire.SEGMENT_FLOATS];
		for (int i = 0; i < g.length; i++) g[i] = i / 3f - 2;
		return g;
	}

	private static RaceState state() {
		RaceState s = new RaceState();
		s.time = -1200;
		s.x = 1.5f;
		s.z = -20.25f;
		s.heading = 270;
		s.distance = 99.5f;
		s.speed = 200;
		s.lean = -54.25f;
		s.pitch = 35.5f;
		s.stunt = 3;
		s.phase = 1;
		s.flags = RaceState.THROTTLE | RaceState.FINISHED;
		return s;
	}

	private static final byte[][] ALL = {
			Wire.hello("1.0.5", "Hafiz é"), Wire.setup(setup()), Wire.rider(7, BikeClass.SPORT_250, RiderOutfit.unpack(0x9871), true),
			Wire.ping(Long.MAX_VALUE), Wire.pong(-1, 2, 3), Wire.bye(),
			Wire.track(BikeClass.SPORT_250, BikeClass.KAPCAI_125, geometry()), Wire.loaded(-5), Wire.go(Long.MIN_VALUE + 1),
			Wire.state(state()), Wire.finish(83450) };

	@Test
	void everyMessageArrivesUnchanged() {
		String[] expected = {
				"hello " + Wire.PROTOCOL + " 1.0.5 Hafiz é", "setup 7 CITY 999999999 FLYOVER_KL NIGHT false",
				"rider 7 SPORT_250 9871 true", "ping " + Long.MAX_VALUE, "pong -1 2 3", "bye",
				"track SPORT_250 KAPCAI_125 " + Arrays.toString(geometry()), "loaded -5", "go " + (Long.MIN_VALUE + 1),
				"state -1200 1.5 -20.25 270.0 99.5 200.0 -54.25 35.5 3 1 5", "finish 83450" };
		for (int i = 0; i < ALL.length; i++) {
			Log log = new Log();
			assertTrue(Wire.read(ALL[i], log));
			assertEquals(expected[i], log.last);
		}
	}

	@Test
	void cutOrPaddedMessagesAreDropped() {
		for (byte[] m : ALL) {
			for (int n = 0; n < m.length; n++) {
				Log log = new Log();
				assertFalse(Wire.read(Arrays.copyOf(m, n), log), "type " + m[0] + " cut to " + n);
				assertEquals("", log.last);
			}
			assertFalse(Wire.read(Arrays.copyOf(m, m.length + 1), new Log()));
		}
		assertFalse(Wire.read(null, new Log()));
	}

	@Test
	void randomBytesNeverThrow() {
		Random random = new Random(1);
		for (int i = 0; i < 10000; i++) {
			byte[] junk = new byte[random.nextInt(60)];
			random.nextBytes(junk);
			if (junk.length > 0) junk[0] = (byte) random.nextInt(13);
			Wire.read(junk, new Log());
		}
	}

	@Test
	void unknownChoicesAndBadCodesAreDropped() {
		byte[] rider = Wire.rider(1, BikeClass.KAPCAI_125, RiderOutfit.STOCK, true);
		rider[5] = (byte) BikeClass.values().length;
		assertFalse(Wire.read(rider, new Log()));
		rider[5] = -1;
		assertFalse(Wire.read(rider, new Log()));
		RaceSetup s = setup();
		s.seed = 0;
		assertFalse(Wire.read(Wire.setup(s), new Log()));
	}

	@Test
	void impossiblePositionsAndTracksAreDropped() {
		for (float bad : new float[] { Float.NaN, Float.POSITIVE_INFINITY, 2e6f }) {
			RaceState s = state();
			s.x = bad;
			assertFalse(Wire.read(Wire.state(s), new Log()));
			s = state();
			s.speed = bad;
			assertFalse(Wire.read(Wire.state(s), new Log()));
			float[] g = geometry();
			g[13] = bad;
			assertFalse(Wire.read(Wire.track(BikeClass.KAPCAI_125, BikeClass.KAPCAI_125, g), new Log()));
		}
		RaceState s = state();
		s.speed = -1;
		assertFalse(Wire.read(Wire.state(s), new Log()));
		assertFalse(Wire.read(Wire.finish(-1), new Log()));
		float[] tooLong = new float[(Wire.MAX_SEGMENTS + 1) * Wire.SEGMENT_FLOATS];
		assertFalse(Wire.read(Wire.track(BikeClass.KAPCAI_125, BikeClass.KAPCAI_125, tooLong), new Log()));
	}

	@Test
	void aNewerVersionCanStillBeRecognised() {
		byte[] hello = Wire.hello(Wire.PROTOCOL + 1, "2.0", "Aiman");
		Log log = new Log();
		assertTrue(Wire.read(Arrays.copyOf(hello, hello.length + 9), log));
		assertEquals("hello " + (Wire.PROTOCOL + 1) + " 2.0 Aiman", log.last);
	}

	@Test
	void namesAreTrimmedToWhatTheFontsCanShow() {
		assertEquals("Hafiz", Wire.cleanName("  Hafiz\n"));
		assertEquals("Rider", Wire.cleanName("\uD83C\uDFCD"));
		assertEquals("Rider", Wire.cleanName(null));
		assertEquals(Wire.MAX_NAME, Wire.cleanName("abcdefghijklmnopqrstuvwxyz").length());
	}
}
