/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.track;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class TrackGeneratorTest {

	/** Same parameters as MotomanGame.createTrackGenerator. */
	static TrackGenerator raceGenerator(int seed) {
		TrackGenerator tg = new TrackGenerator();
		tg.random = new BasicRandom(seed);
		tg.trackDataRandomSeed = seed;
		tg.trackLen = 500;
		tg.turnAngleZeroFactor = 0.3f;
		tg.segLen = 2;
		tg.segWidth = 1;
		tg.segPad = 0.5f;
		return tg;
	}

	static String fingerprint(TrackData td) {
		long h = 1125899906842597L;
		for (TrackSegment t : td.trackSegments) {
			float[] f = { t.x1, t.y1, t.x2, t.y2, t.l1, t.r1, t.w1, t.l2, t.r2, t.w2 };
			for (float v : f) h = 31 * h + Float.floatToIntBits(v);
		}
		return Long.toHexString(h) + "/" + td.trackSegments.size();
	}

	@Test
	void sameSeedGivesSameTrack() {
		String a = fingerprint(raceGenerator(999939).generate());
		String b = fingerprint(raceGenerator(999939).generate());
		assertEquals(a, b);
	}

	/**
	 * Fingerprints recorded from the original (pre-optimisation) generator. Seeds that finish
	 * inside the iteration budget must keep their exact layout.
	 */
	@Test
	void normalSeedsKeepOriginalLayout() {
		assertEquals("6dafea1659b7a71d/250", fingerprint(raceGenerator(1).generate()));
		assertEquals("48340dd18533dd23/250", fingerprint(raceGenerator(7).generate()));
		assertEquals("cd387d67b54c9d92/250", fingerprint(raceGenerator(68).generate()));
	}

	@Test
	void pathologicalSeedFinishesQuickly() {
		assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
			TrackGenerator tg = raceGenerator(228309);
			TrackData td = tg.generate();
			assertNotNull(td);
			assertTrue(tg.getLastAttemptCount() >= 1);
		});
	}

	@Test
	void everySeedInRangeIsBoundedAndComplete() {
		assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
			for (int seed = 0; seed < 300; seed++) {
				long t0 = System.nanoTime();
				TrackGenerator tg = raceGenerator(seed);
				TrackData td = tg.generate();
				long ms = (System.nanoTime() - t0) / 1_000_000;
				assertTrue(ms < 1500, "seed " + seed + " took " + ms + " ms");
				assertNotNull(td, "seed " + seed);
				assertEquals(seed, td.randomSeed);
				assertTrackIsContiguous(td, tg.trackLen, seed);
			}
		});
	}

	@Test
	void classicPresetMatchesOriginalRaceParameters() {
		assertEquals(fingerprint(raceGenerator(7).generate()),
				fingerprint(CircuitPreset.CLASSIC.createGenerator(7).generate()));
	}

	@Test
	void everyCircuitPresetIsBoundedAndComplete() {
		assertTimeoutPreemptively(Duration.ofSeconds(120), () -> {
			for (CircuitPreset preset : CircuitPreset.values()) {
				long worst = 0;
				for (int seed = 0; seed < 200; seed++) {
					long t0 = System.nanoTime();
					TrackGenerator tg = preset.createGenerator(seed);
					TrackData td = tg.generate();
					long ms = (System.nanoTime() - t0) / 1_000_000;
					worst = Math.max(worst, ms);
					assertTrue(ms < 1500, preset + " seed " + seed + " took " + ms + " ms");
					assertTrackIsContiguous(td, tg.trackLen, seed);
				}
				System.out.println(preset + " worst ms=" + worst);
			}
		});
	}

	@Test
	void stuntShowRunsForAQuarterOfEachCircuit() {
		for (CircuitPreset preset : CircuitPreset.values()) {
			for (int seed = 0; seed < 30; seed++) {
				TrackGenerator tg = preset.createStuntGenerator(seed);
				assertEquals(preset.createGenerator(seed).trackLen / 4f, tg.trackLen);
				TrackData td = tg.generate();
				assertTrackIsContiguous(td, tg.trackLen, seed);
				assertTrue(td.trackSegments.size() <= Math.ceil(tg.trackLen / tg.segLen) + 1, preset.name());
			}
		}
	}

	@Test
	void presetsProduceDifferentLayoutsForSameSeed() {
		java.util.Set<String> prints = new java.util.HashSet<String>();
		for (CircuitPreset preset : CircuitPreset.values()) {
			prints.add(fingerprint(preset.createGenerator(4242).generate()));
		}
		assertEquals(CircuitPreset.values().length, prints.size());
	}

	@Test
	void cityBlocksHaveGentleBendsAndStraightApproaches() {
		for (int seed = 0; seed < 100; seed++) {
			CircuitPreset city = CircuitPreset.CITY;
			for (TrackGenerator tg : new TrackGenerator[] { city.createGenerator(seed),
					city.createStuntGenerator(seed), city.createPreviewGenerator(seed) }) {
				TrackData td = tg.generate();
				assertFalse(tg.isLastUsedSafeMode());
				double previous = 0;
				int straight = 0;
				for (TrackSegment ts : td.trackSegments) {
					double heading = Math.toDegrees(Math.atan2(ts.x2 - ts.x1, ts.y2 - ts.y1));
					double change = Math.abs(heading - previous);
					assertTrue(change <= 12.01, "seed " + seed + " turn " + change);
					assertTrue(Math.abs(heading) <= 60.01);
					if (change < 0.1) straight++;
					previous = heading;
				}
				assertTrue(straight >= td.trackSegments.size() / 2);
				assertTrue(straight < td.trackSegments.size());
			}
		}
	}

	/** GP Circuit must read like a race track: long straights, few small wiggles, no safe-mode fallback. */
	@Test
	void grandPrixHasStraightsAndProperCorners() {
		int safe = 0;
		for (int seed = 0; seed < 100; seed++) {
			TrackGenerator tg = CircuitPreset.GRAND_PRIX.createGenerator(seed);
			TrackData td = tg.generate();
			if (tg.isLastUsedSafeMode()) safe++;
			int straight = 0, turning = 0;
			float bigTurnSum = 0;
			TrackSegment prev = null;
			for (TrackSegment ts : td.trackSegments) {
				if (prev != null) {
					double a = Math.toDegrees(Math.atan2(prev.y2 - prev.y1, prev.x2 - prev.x1));
					double b = Math.toDegrees(Math.atan2(ts.y2 - ts.y1, ts.x2 - ts.x1));
					double d = Math.abs(((b - a) + 540) % 360 - 180);
					if (d < 0.5) straight++;
					else turning++;
					if (d >= 20) bigTurnSum += d;
				}
				prev = ts;
			}
			float straightShare = straight / (float) (straight + turning);
			assertTrue(straightShare > 0.45f, "seed " + seed + " straight share " + straightShare);
			assertTrue(bigTurnSum >= 270f, "seed " + seed + " has too few real corners: " + bigTurnSum);
		}
		assertTrue(safe <= 5, "GP circuit fell back to safe mode " + safe + "/100 times");
	}

	@Test
	void generatorRestoresCallerRandomAfterReseeding() {
		TrackGenerator tg = raceGenerator(2);
		IRandom original = tg.random;
		tg.generate();
		assertTrue(tg.random == original);
	}

	private static void assertTrackIsContiguous(TrackData td, float trackLen, int seed) {
		float total = 0;
		TrackSegment prev = null;
		for (TrackSegment ts : td.trackSegments) {
			if (prev != null) {
				assertEquals(prev.x2, ts.x1, 1e-4f, "seed " + seed);
				assertEquals(prev.y2, ts.y1, 1e-4f, "seed " + seed);
				assertTrue(prev.next == ts && ts.prev == prev, "seed " + seed);
			}
			assertFalse(Float.isNaN(ts.x2) || Float.isNaN(ts.y2), "seed " + seed);
			assertTrue(ts.attributes.get("lines") != null, "seed " + seed);
			total += (float) Math.hypot(ts.x2 - ts.x1, ts.y2 - ts.y1);
			prev = ts;
		}
		assertTrue(total >= trackLen - 1e-3f, "seed " + seed + " length " + total);
	}
}
