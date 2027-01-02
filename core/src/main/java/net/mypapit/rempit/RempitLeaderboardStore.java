/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.GameMode;
import net.mypapit.rempit.ConfigHelper.OutlawLevel;
import net.mypapit.rempit.track.CircuitPreset;

/**
 * Persistent offline highscores. Each (game mode, circuit, bike) has its own top 10.
 * Time Attack ranks by finish time, Stunt Show by marks. Personal bests per seed are kept
 * separately so the race HUD can show the time to beat. Outlaw has a table for each level.
 *
 * Version 1 (a single global top 10 of marks) is migrated once into Stunt Show / Classic.
 */
public final class RempitLeaderboardStore {
	static final String PREFS_NAME = "net.mypapit.rempit.leaderboard";
	private static final String V1_KEY_COUNT = "entry_count";
	private static final String V1_KEY_ENTRY_PREFIX = "entry_";
	private static final String KEY_COUNT = "v2_count";
	private static final String KEY_ENTRY_PREFIX = "v2_entry_";
	private static final String KEY_MIGRATED = "v2_migrated";
	private static final String KEY_PB_PREFIX = "pb_";
	private static final String KEY_LAST_NAME = "last_player_name";
	public static final int MAX_ENTRIES = 10;
	/** Room for every full table: two modes plus three Outlaw levels, on each circuit and bike. */
	private static final int MAX_STORED = MAX_ENTRIES * (GameMode.values().length - 1 + OutlawLevel.values().length)
			* CircuitPreset.values().length * BikeClass.values().length;

	/** Minimal key/value storage so the store can be tested without libGDX. */
	public interface Storage {
		int getInteger(String key, int def);

		String getString(String key, String def);

		void putInteger(String key, int value);

		void putString(String key, String value);

		void remove(String key);

		void flush();
	}

	private static Storage storage;

	private RempitLeaderboardStore() {
	}

	/** Test hook: replace the backing storage (null restores libGDX Preferences). */
	static void setStorage(Storage s) {
		storage = s;
	}

	private static Storage store() {
		if (storage == null) {
			final Preferences p = Gdx.app.getPreferences(PREFS_NAME);
			storage = new Storage() {
				@Override
				public int getInteger(String key, int def) {
					return p.getInteger(key, def);
				}

				@Override
				public String getString(String key, String def) {
					return p.getString(key, def);
				}

				@Override
				public void putInteger(String key, int value) {
					p.putInteger(key, value);
				}

				@Override
				public void putString(String key, String value) {
					p.putString(key, value);
				}

				@Override
				public void remove(String key) {
					p.remove(key);
				}

				@Override
				public void flush() {
					p.flush();
				}
			};
		}
		return storage;
	}

	public static final class Entry {
		public final String name;
		/** Stunt marks, or finishing position (1–4) in Outlaw. */
		public final int marks;
		public final int seed;
		public final BikeClass bike;
		public final GameMode mode;
		public final CircuitPreset circuit;
		/** Finish time in milliseconds; 0 when the run did not finish (Stunt Show save and quit). */
		public final int timeMs;
		/** Outlaw level, or null in the other modes. */
		public final OutlawLevel level;

		/** An Outlaw run without a level counts as Easy, the only tuning before levels existed. */
		public Entry(String name, int marks, int seed, BikeClass bike, GameMode mode, CircuitPreset circuit, int timeMs) {
			this(name, marks, seed, bike, mode, circuit, timeMs, null);
		}

		public Entry(String name, int marks, int seed, BikeClass bike, GameMode mode, CircuitPreset circuit, int timeMs,
				OutlawLevel level) {
			this.name = sanitizeName(name);
			this.marks = Math.max(0, marks);
			this.seed = ConfigHelper.sanitizeSeed(seed);
			this.bike = bike != null ? bike : BikeClass.SUPERBIKE_1000;
			this.mode = mode != null ? mode : GameMode.STUNTS;
			this.circuit = circuit != null ? circuit : CircuitPreset.CLASSIC;
			this.timeMs = Math.max(0, timeMs);
			this.level = this.mode != GameMode.OUTLAW ? null : level != null ? level : OutlawLevel.EASY;
		}

		Entry withName(String newName) {
			return new Entry(newName, marks, seed, bike, mode, circuit, timeMs, level);
		}

		public String getBikeLabel() {
			return bike.displayName;
		}

		boolean sameBucket(Entry o) {
			return mode == o.mode && circuit == o.circuit && bike == o.bike && level == o.level;
		}
	}

	public static String sanitizeName(String raw) {
		if (raw == null) return "Rider";
		String cleaned = raw.replace("|", " ").replace("\r", "").replace("\n", "").trim();
		if (cleaned.isEmpty()) return "Rider";
		return cleaned.length() > 14 ? cleaned.substring(0, 14) : cleaned;
	}

	public static String getLastPlayerName() {
		return sanitizeName(store().getString(KEY_LAST_NAME, "Rider"));
	}

	public static void setLastPlayerName(String name) {
		Storage s = store();
		s.putString(KEY_LAST_NAME, sanitizeName(name));
		s.flush();
	}

	public static int getFinishBonus(BikeClass bikeClass) {
		float mult = bikeClass != null ? bikeClass.scoreMultiplier : 1f;
		return Math.round(500f * mult);
	}

	/** Formats milliseconds as m:ss.cc for race times. */
	public static String formatTime(int ms) {
		if (ms <= 0) return "--:--.--";
		int cs = (ms / 10) % 100;
		int sec = (ms / 1000) % 60;
		int min = ms / 60000;
		return String.format(Locale.US, "%d:%02d.%02d", min, sec, cs);
	}

	/** All stored entries (any mode, circuit and bike), migrating version 1 data first. */
	public static List<Entry> getEntries() {
		migrateIfNeeded();
		Storage s = store();
		int count = Math.max(0, Math.min(MAX_STORED, s.getInteger(KEY_COUNT, 0)));
		List<Entry> list = new ArrayList<Entry>(count);
		for (int i = 0; i < count; i++) {
			Entry parsed = decodeEntry(s.getString(KEY_ENTRY_PREFIX + i, ""));
			if (parsed != null) list.add(parsed);
		}
		return list;
	}

	/**
	 * Ranked entries for one mode and circuit. A null bike merges all bikes; a null seed
	 * means any seed. At most {@link #MAX_ENTRIES} are returned.
	 */
	public static List<Entry> query(GameMode mode, CircuitPreset circuit, BikeClass bike, Integer seed) {
		return query(mode, null, circuit, bike, seed);
	}

	/** As above, for one Outlaw level. A null level merges all levels. */
	public static List<Entry> query(GameMode mode, OutlawLevel level, CircuitPreset circuit, BikeClass bike, Integer seed) {
		List<Entry> out = new ArrayList<Entry>();
		for (Entry e : getEntries()) {
			if (e.mode != mode || e.circuit != circuit) continue;
			if (bike != null && e.bike != bike) continue;
			if (mode == GameMode.OUTLAW && level != null && e.level != level) continue;
			if (seed != null && e.seed != seed.intValue()) continue;
			if (mode != GameMode.STUNTS && e.timeMs <= 0) continue;
			out.add(e);
		}
		sort(out, mode);
		return out.size() > MAX_ENTRIES ? new ArrayList<Entry>(out.subList(0, MAX_ENTRIES)) : out;
	}

	/**
	 * Saves a run and returns its 1-based rank in its (mode, circuit, bike) table,
	 * or -1 when it did not make the top 10.
	 */
	public static int addEntry(Entry newEntry) {
		setLastPlayerName(newEntry.name);
		recordPersonalBest(newEntry);
		if (newEntry.mode != GameMode.STUNTS && newEntry.timeMs <= 0) {
			return -1;
		}
		List<Entry> all = getEntries();
		List<Entry> bucket = new ArrayList<Entry>();
		List<Entry> others = new ArrayList<Entry>();
		for (Entry e : all) {
			(e.sameBucket(newEntry) ? bucket : others).add(e);
		}
		bucket.add(newEntry);
		sort(bucket, newEntry.mode);
		if (bucket.size() > MAX_ENTRIES) {
			bucket = new ArrayList<Entry>(bucket.subList(0, MAX_ENTRIES));
		}
		int idx = bucket.indexOf(newEntry);
		others.addAll(bucket);
		saveAll(others);
		return idx >= 0 ? (idx + 1) : -1;
	}

	/** Best Time Attack time on this exact seed, circuit and bike, or 0 if none. */
	public static int getPersonalBestMs(CircuitPreset circuit, BikeClass bike, int seed) {
		return Math.max(0, store().getInteger(pbKey(circuit, bike, seed), 0));
	}

	/** Keeps the time of a finished Time Attack run if it is the best one, whether or not the run is saved as a highscore. */
	static void recordPersonalBest(Entry e) {
		if (e.mode != GameMode.TIME || e.timeMs <= 0) return;
		String key = pbKey(e.circuit, e.bike, e.seed);
		Storage s = store();
		int prev = s.getInteger(key, 0);
		if (prev <= 0 || e.timeMs < prev) {
			s.putInteger(key, e.timeMs);
			s.flush();
		}
	}

	private static String pbKey(CircuitPreset circuit, BikeClass bike, int seed) {
		return KEY_PB_PREFIX + circuit.name() + "_" + bike.name() + "_" + seed;
	}

	static void sort(List<Entry> list, final GameMode mode) {
		Collections.sort(list, new Comparator<Entry>() {
			@Override
			public int compare(Entry a, Entry b) {
				if (mode == GameMode.OUTLAW) {
					int place = Integer.compare(a.marks, b.marks);
					return place != 0 ? place : Integer.compare(a.timeMs, b.timeMs);
				}
				if (mode == GameMode.TIME) {
					int c = Integer.compare(a.timeMs, b.timeMs);
					if (c != 0) return c;
				}
				return Integer.compare(b.marks, a.marks);
			}
		});
	}

	private static void saveAll(List<Entry> list) {
		Storage s = store();
		int oldCount = s.getInteger(KEY_COUNT, 0);
		int count = Math.min(MAX_STORED, list.size());
		s.putInteger(KEY_COUNT, count);
		for (int i = 0; i < count; i++) {
			s.putString(KEY_ENTRY_PREFIX + i, encodeEntry(list.get(i)));
		}
		for (int i = count; i < oldCount; i++) {
			s.remove(KEY_ENTRY_PREFIX + i);
		}
		s.flush();
	}

	static String encodeEntry(Entry e) {
		// Version 3 adds the Outlaw level. Other modes keep the version 2 line.
		return (e.level != null ? "3|" + e.level.name() : "2") + "|" + e.mode.name() + "|" + e.circuit.name() + "|" + e.bike.name() + "|" + e.seed + "|"
				+ e.marks + "|" + e.timeMs + "|" + e.name;
	}

	static Entry decodeEntry(String line) {
		if (line == null || line.isEmpty()) return null;
		OutlawLevel level = null;
		if (line.startsWith("3|")) {
			String[] v3 = line.split("\\|", 3);
			level = v3.length == 3 ? OutlawLevel.fromStoredName(v3[1]) : null;
			if (level == null) return null;
			line = "2|" + v3[2];
		}
		String[] p = line.split("\\|", 8);
		if (p.length < 8 || !"2".equals(p[0])) return null;
		try {
			GameMode mode = GameMode.fromStoredName(p[1]);
			CircuitPreset circuit = CircuitPreset.fromStoredName(p[2]);
			BikeClass bike = BikeClass.fromStoredName(p[3]);
			if (mode == null || circuit == null || bike == null) return null;
			return new Entry(p[7], Integer.parseInt(p[5].trim()), Integer.parseInt(p[4].trim()), bike, mode, circuit,
					Integer.parseInt(p[6].trim()), level);
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	/** Version 1 line: marks|seed|name|bikeLabel. */
	static Entry decodeV1Entry(String line) {
		if (line == null || line.isEmpty()) return null;
		String[] parts = line.split("\\|", 4);
		if (parts.length < 3) return null;
		try {
			int marks = Integer.parseInt(parts[0].trim());
			int seed = Integer.parseInt(parts[1].trim());
			BikeClass bike = parts.length >= 4 ? BikeClass.fromStoredName(parts[3]) : null;
			return new Entry(parts[2], marks, seed, bike != null ? bike : BikeClass.SUPERBIKE_1000,
					GameMode.STUNTS, CircuitPreset.CLASSIC, 0);
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private static void migrateIfNeeded() {
		Storage s = store();
		if (s.getInteger(KEY_MIGRATED, 0) == 1) return;
		int v1Count = Math.max(0, Math.min(MAX_ENTRIES, s.getInteger(V1_KEY_COUNT, 0)));
		List<Entry> migrated = new ArrayList<Entry>();
		for (int i = 0; i < v1Count; i++) {
			Entry e = decodeV1Entry(s.getString(V1_KEY_ENTRY_PREFIX + i, ""));
			if (e != null) migrated.add(e);
		}
		// Version 1 keys are left in place so an older build still reads its own table.
		s.putInteger(KEY_MIGRATED, 1);
		if (!migrated.isEmpty() && s.getInteger(KEY_COUNT, 0) == 0) {
			saveAll(migrated);
		}
		s.flush();
	}
}
