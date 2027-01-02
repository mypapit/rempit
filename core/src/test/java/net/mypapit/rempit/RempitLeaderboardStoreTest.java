/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.GameMode;
import net.mypapit.rempit.ConfigHelper.OutlawLevel;
import net.mypapit.rempit.RempitLeaderboardStore.Entry;
import net.mypapit.rempit.track.CircuitPreset;

class RempitLeaderboardStoreTest {
	static final class MapStorage implements RempitLeaderboardStore.Storage {
		final Map<String, Object> map = new HashMap<String, Object>();

		@Override
		public int getInteger(String key, int def) {
			Object v = map.get(key);
			return v instanceof Integer ? (Integer) v : def;
		}

		@Override
		public String getString(String key, String def) {
			Object v = map.get(key);
			return v instanceof String ? (String) v : def;
		}

		@Override
		public void putInteger(String key, int value) {
			map.put(key, value);
		}

		@Override
		public void putString(String key, String value) {
			map.put(key, value);
		}

		@Override
		public void remove(String key) {
			map.remove(key);
		}

		@Override
		public void flush() {
		}
	}

	MapStorage storage;

	@BeforeEach
	void setUp() {
		storage = new MapStorage();
		RempitLeaderboardStore.setStorage(storage);
	}

	@AfterEach
	void tearDown() {
		RempitLeaderboardStore.setStorage(null);
	}

	static Entry stunt(String name, int marks, BikeClass bike) {
		return new Entry(name, marks, 100, bike, GameMode.STUNTS, CircuitPreset.CLASSIC, 0);
	}

	static Entry time(String name, int ms, BikeClass bike, int seed) {
		return new Entry(name, 50, seed, bike, GameMode.TIME, CircuitPreset.TOUGE, ms);
	}

	@Test
	void migratesVersionOneTableIntoStuntShowClassic() {
		storage.putInteger("entry_count", 3);
		storage.putString("entry_0", "900|12345|Ali|Kapcai 150");
		storage.putString("entry_1", "1200|999939|Siti|Superbike 1000");
		storage.putString("entry_2", "garbage");

		List<Entry> all = RempitLeaderboardStore.getEntries();
		assertEquals(2, all.size());
		List<Entry> kapcai = RempitLeaderboardStore.query(GameMode.STUNTS, CircuitPreset.CLASSIC, BikeClass.KAPCAI_125, null);
		assertEquals(1, kapcai.size());
		assertEquals("Ali", kapcai.get(0).name);
		assertEquals(12345, kapcai.get(0).seed);
		// Migration runs once: a second read does not duplicate.
		assertEquals(2, RempitLeaderboardStore.getEntries().size());
	}

	@Test
	void eachBikeHasItsOwnTopTen() {
		for (int i = 0; i < 12; i++) {
			RempitLeaderboardStore.addEntry(stunt("S" + i, 100 + i, BikeClass.SUPERBIKE_1000));
		}
		int rank = RempitLeaderboardStore.addEntry(stunt("K", 5, BikeClass.KAPCAI_125));
		assertEquals(1, rank);
		assertEquals(10, RempitLeaderboardStore.query(GameMode.STUNTS, CircuitPreset.CLASSIC, BikeClass.SUPERBIKE_1000, null).size());
		assertEquals(1, RempitLeaderboardStore.query(GameMode.STUNTS, CircuitPreset.CLASSIC, BikeClass.KAPCAI_125, null).size());
		assertEquals(-1, RempitLeaderboardStore.addEntry(stunt("Low", 1, BikeClass.SUPERBIKE_1000)));
	}

	@Test
	void timeAttackRanksFastestFirstAndTracksPersonalBest() {
		assertEquals(1, RempitLeaderboardStore.addEntry(time("A", 90_000, BikeClass.SPORT_250, 7)));
		assertEquals(1, RempitLeaderboardStore.addEntry(time("B", 80_000, BikeClass.SPORT_250, 7)));
		assertEquals(3, RempitLeaderboardStore.addEntry(time("C", 95_000, BikeClass.SPORT_250, 8)));
		List<Entry> list = RempitLeaderboardStore.query(GameMode.TIME, CircuitPreset.TOUGE, null, null);
		assertEquals("B", list.get(0).name);
		assertEquals(80_000, RempitLeaderboardStore.getPersonalBestMs(CircuitPreset.TOUGE, BikeClass.SPORT_250, 7));
		assertEquals(95_000, RempitLeaderboardStore.getPersonalBestMs(CircuitPreset.TOUGE, BikeClass.SPORT_250, 8));
		assertEquals(0, RempitLeaderboardStore.getPersonalBestMs(CircuitPreset.CLASSIC, BikeClass.SPORT_250, 7));
		assertEquals(1, RempitLeaderboardStore.query(GameMode.TIME, CircuitPreset.TOUGE, null, 8).size());
	}

	@Test
	void unfinishedTimeAttackIsNotRanked() {
		assertEquals(-1, RempitLeaderboardStore.addEntry(time("DNF", 0, BikeClass.SPORT_250, 7)));
		assertTrue(RempitLeaderboardStore.query(GameMode.TIME, CircuitPreset.TOUGE, null, null).isEmpty());
	}

	@Test
	void encodeDecodeRoundTripAndRejectsBadLines() {
		Entry e = new Entry("Ah|Chong", 321, 555, BikeClass.KAPCAI_125, GameMode.TIME, CircuitPreset.HIGHWAY, 61_230);
		Entry d = RempitLeaderboardStore.decodeEntry(RempitLeaderboardStore.encodeEntry(e));
		assertEquals("Ah Chong", d.name);
		assertEquals(321, d.marks);
		assertEquals(555, d.seed);
		assertEquals(BikeClass.KAPCAI_125, d.bike);
		assertEquals(GameMode.TIME, d.mode);
		assertEquals(CircuitPreset.HIGHWAY, d.circuit);
		assertEquals(61_230, d.timeMs);
		assertNull(RempitLeaderboardStore.decodeEntry("2|NOPE|CLASSIC|SPORT_250|1|1|1|x"));
		assertNull(RempitLeaderboardStore.decodeEntry("1|2|3"));
	}

	@Test
	void formatsRaceTimes() {
		assertEquals("1:01.23", RempitLeaderboardStore.formatTime(61_230));
		assertEquals("0:09.05", RempitLeaderboardStore.formatTime(9_050));
		assertEquals("--:--.--", RempitLeaderboardStore.formatTime(0));
	}

	@Test
	void outlawRanksByPlaceThenElapsedTimeWithoutWritingTimeAttackBests() {
		for (int i : new int[]{2,1,1}) {
			int ms = i == 2 ? 40000 : 60000;
			RempitLeaderboardStore.addEntry(new Entry("A", i, 100, BikeClass.SPORT_250, GameMode.OUTLAW, CircuitPreset.CITY, ms));
		}
		RempitLeaderboardStore.addEntry(new Entry("B", 1, 100, BikeClass.SPORT_250, GameMode.OUTLAW, CircuitPreset.CITY, 50000));
		var list = RempitLeaderboardStore.query(GameMode.OUTLAW, CircuitPreset.CITY, BikeClass.SPORT_250, 100);
		assertEquals("B", list.get(0).name);
		assertEquals(2, list.get(list.size()-1).marks);
		assertEquals(0, RempitLeaderboardStore.getPersonalBestMs(CircuitPreset.CITY, BikeClass.SPORT_250, 100));
	}

	private static Entry outlaw(String name, int place, int ms, OutlawLevel level) {
		return new Entry(name, place, 100, BikeClass.SPORT_250, GameMode.OUTLAW, CircuitPreset.CITY, ms, level);
	}

	@Test
	void eachOutlawLevelHasItsOwnTable() {
		for (int i = 0; i < 10; i++) RempitLeaderboardStore.addEntry(outlaw("E" + i, 1, 40_000 + i, OutlawLevel.EASY));
		assertEquals(1, RempitLeaderboardStore.addEntry(outlaw("H", 4, 90_000, OutlawLevel.HARD)));
		var hard = RempitLeaderboardStore.query(GameMode.OUTLAW, OutlawLevel.HARD, CircuitPreset.CITY, null, null);
		assertEquals(1, hard.size());
		assertEquals("H", hard.get(0).name);
		assertEquals(OutlawLevel.HARD, hard.get(0).level);
		assertEquals(10, RempitLeaderboardStore.query(GameMode.OUTLAW, OutlawLevel.EASY, CircuitPreset.CITY, null, null).size());
		assertTrue(RempitLeaderboardStore.query(GameMode.OUTLAW, OutlawLevel.NORMAL, CircuitPreset.CITY, null, null).isEmpty());
	}

	@Test
	void outlawRunsSavedBeforeLevelsCountAsEasy() {
		Entry old = RempitLeaderboardStore.decodeEntry("2|OUTLAW|CITY|SPORT_250|100|1|50000|Ali");
		assertEquals(OutlawLevel.EASY, old.level);
		Entry hard = RempitLeaderboardStore.decodeEntry(RempitLeaderboardStore.encodeEntry(outlaw("Siti", 2, 61_000, OutlawLevel.HARD)));
		assertEquals(OutlawLevel.HARD, hard.level);
		assertEquals("Siti", hard.name);
		assertEquals(61_000, hard.timeMs);
		assertNull(RempitLeaderboardStore.decodeEntry("3|BRUTAL|OUTLAW|CITY|SPORT_250|100|1|50000|Ali"));
		assertNull(RempitLeaderboardStore.decodeEntry("3|HARD"));
		assertNull(time("A", 90_000, BikeClass.SPORT_250, 7).level);
	}

	@Test
	void personalBestIsKeptForARunThatIsNotSaved() {
		RempitLeaderboardStore.recordPersonalBest(time("A", 80_000, BikeClass.SPORT_250, 7));
		RempitLeaderboardStore.recordPersonalBest(time("A", 85_000, BikeClass.SPORT_250, 7));
		RempitLeaderboardStore.recordPersonalBest(outlaw("A", 1, 10_000, OutlawLevel.EASY));
		assertEquals(80_000, RempitLeaderboardStore.getPersonalBestMs(CircuitPreset.TOUGE, BikeClass.SPORT_250, 7));
		assertEquals(0, RempitLeaderboardStore.getPersonalBestMs(CircuitPreset.CITY, BikeClass.SPORT_250, 100));
		assertTrue(RempitLeaderboardStore.getEntries().isEmpty());
	}

	@Test
	void storeHoldsEveryFullTable() {
		int seed = 1;
		for (CircuitPreset circuit : CircuitPreset.values()) for (BikeClass bike : BikeClass.values())
			for (GameMode mode : GameMode.values()) for (OutlawLevel level : OutlawLevel.values())
				for (int i = 0; i < 10 && (mode == GameMode.OUTLAW || level == OutlawLevel.EASY); i++)
					RempitLeaderboardStore.addEntry(new Entry("A", 1, seed++, bike, mode, circuit, 50_000, level));
		assertEquals(6 * 3 * 5 * 10, RempitLeaderboardStore.getEntries().size());
	}
}
