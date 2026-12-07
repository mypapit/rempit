package net.mypapit.rempit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/** Persistent offline highscore table storing Marks, Name, Seed, and Bike class. */
public final class RempitLeaderboardStore {
	private static final String PREFS_NAME = "net.mypapit.rempit.leaderboard";
	private static final String KEY_COUNT = "entry_count";
	private static final String KEY_ENTRY_PREFIX = "entry_";
	private static final String KEY_LAST_NAME = "last_player_name";
	public static final int MAX_ENTRIES = 10;

	private RempitLeaderboardStore() {
	}

	public static final class Entry {
		public final String name;
		public final int marks;
		public final int seed;
		public final String bikeLabel;

		public Entry(String name, int marks, int seed, String bikeLabel) {
			this.name = sanitizeName(name);
			this.marks = Math.max(0, marks);
			this.seed = ConfigHelper.sanitizeSeed(seed);
			this.bikeLabel = sanitizeBike(bikeLabel);
		}
	}

	private static Preferences prefs() {
		return Gdx.app.getPreferences(PREFS_NAME);
	}

	public static String sanitizeName(String raw) {
		if (raw == null) return "Rider";
		String cleaned = raw.replace("|", " ").replace("\r", "").replace("\n", "").trim();
		if (cleaned.isEmpty()) return "Rider";
		return cleaned.length() > 14 ? cleaned.substring(0, 14) : cleaned;
	}

	private static String sanitizeBike(String raw) {
		if (raw == null) return ConfigHelper.BikeClass.SUPERBIKE_1000.displayName;
		String cleaned = raw.replace("|", " ").replace("\r", "").replace("\n", "").trim();
		return cleaned.isEmpty() ? ConfigHelper.BikeClass.SUPERBIKE_1000.displayName : cleaned;
	}

	public static String getLastPlayerName() {
		return sanitizeName(prefs().getString(KEY_LAST_NAME, "Rider"));
	}

	public static void setLastPlayerName(String name) {
		Preferences p = prefs();
		p.putString(KEY_LAST_NAME, sanitizeName(name));
		p.flush();
	}

	public static int getFinishBonus(ConfigHelper.BikeClass bikeClass) {
		float mult = bikeClass != null ? bikeClass.scoreMultiplier : 1f;
		return Math.round(500f * mult);
	}

	public static List<Entry> getEntries() {
		Preferences p = prefs();
		int count = Math.max(0, Math.min(MAX_ENTRIES, p.getInteger(KEY_COUNT, 0)));
		List<Entry> list = new ArrayList<Entry>(count);
		for (int i = 0; i < count; i++) {
			String line = p.getString(KEY_ENTRY_PREFIX + i, "");
			Entry parsed = decodeEntry(line);
			if (parsed != null) {
				list.add(parsed);
			}
		}
		sortEntries(list);
		return list;
	}

	/**
	 * Saves a run into the top-10 leaderboard and returns its 1-based rank (or -1 if outside top 10).
	 */
	public static int addEntry(String name, int marks, int seed, String bikeLabel) {
		String cleanName = sanitizeName(name);
		setLastPlayerName(cleanName);
		Entry newEntry = new Entry(cleanName, marks, seed, bikeLabel);
		List<Entry> list = getEntries();
		list.add(newEntry);
		sortEntries(list);
		if (list.size() > MAX_ENTRIES) {
			list = new ArrayList<Entry>(list.subList(0, MAX_ENTRIES));
		}
		saveAll(list);
		int idx = list.indexOf(newEntry);
		return idx >= 0 ? (idx + 1) : -1;
	}

	private static void sortEntries(List<Entry> list) {
		Collections.sort(list, new Comparator<Entry>() {
			@Override
			public int compare(Entry a, Entry b) {
				return Integer.compare(b.marks, a.marks);
			}
		});
	}

	private static void saveAll(List<Entry> list) {
		Preferences p = prefs();
		int count = Math.min(MAX_ENTRIES, list.size());
		p.putInteger(KEY_COUNT, count);
		for (int i = 0; i < MAX_ENTRIES; i++) {
			if (i < count) {
				Entry e = list.get(i);
				p.putString(KEY_ENTRY_PREFIX + i, e.marks + "|" + e.seed + "|" + e.name + "|" + e.bikeLabel);
			} else {
				p.remove(KEY_ENTRY_PREFIX + i);
			}
		}
		p.flush();
	}

	private static Entry decodeEntry(String line) {
		if (line == null || line.isEmpty()) return null;
		String[] parts = line.split("\\|", 4);
		if (parts.length < 3) return null;
		try {
			int marks = Integer.parseInt(parts[0].trim());
			int seed = Integer.parseInt(parts[1].trim());
			String name = parts[2];
			String bike = parts.length >= 4 ? parts[3] : ConfigHelper.BikeClass.SUPERBIKE_1000.displayName;
			return new Entry(name, marks, seed, bike);
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
