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
		public void onRider(int revision, BikeClass bike, boolean ready) {
			last = "rider " + revision + " " + bike + " " + ready;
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

	private static final byte[][] ALL = {
			Wire.hello("1.0.5", "Hafiz é"), Wire.setup(setup()), Wire.rider(7, BikeClass.SPORT_250, true),
			Wire.ping(Long.MAX_VALUE), Wire.pong(-1, 2, 3), Wire.bye() };

	@Test
	void everyMessageArrivesUnchanged() {
		String[] expected = {
				"hello " + Wire.PROTOCOL + " 1.0.5 Hafiz é", "setup 7 CITY 999999999 FLYOVER_KL NIGHT false",
				"rider 7 SPORT_250 true", "ping " + Long.MAX_VALUE, "pong -1 2 3", "bye" };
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
			if (junk.length > 0) junk[0] = (byte) random.nextInt(8);
			Wire.read(junk, new Log());
		}
	}

	@Test
	void unknownChoicesAndBadCodesAreDropped() {
		byte[] rider = Wire.rider(1, BikeClass.KAPCAI_125, true);
		rider[5] = (byte) BikeClass.values().length;
		assertFalse(Wire.read(rider, new Log()));
		rider[5] = -1;
		assertFalse(Wire.read(rider, new Log()));
		RaceSetup s = setup();
		s.seed = 0;
		assertFalse(Wire.read(Wire.setup(s), new Log()));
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
