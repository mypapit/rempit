/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

/**
 * Player-facing presentation of track seeds. A seed is shown as a memorable track name
 * ("Midnight Harimau") plus a grouped code ("228-309") that players can share and type in.
 */
public final class RempitSeedCodes {
	private RempitSeedCodes() {
	}

	private static final String[] ADJECTIVES = {
			"Neon", "Midnight", "Thunder", "Turbo", "Shadow", "Blazing", "Electric", "Crimson",
			"Phantom", "Rapid", "Savage", "Golden", "Monsoon", "Kilat", "Rogue", "Wild",
			"Chrome", "Nitro", "Velvet", "Toxic", "Solar", "Lunar", "Iron", "Hyper" };
	private static final String[] NOUNS = {
			"Cobra", "Harimau", "Helang", "Viper", "Comet", "Falcon", "Panther", "Naga",
			"Typhoon", "Scorpion", "Mamba", "Kancil", "Jebat", "Phoenix", "Hornet", "Badai",
			"Lancer", "Wraith", "Rocket", "Serpent", "Storm", "Blade", "Fury", "Spectre" };

	/** "228-309" style code: digits grouped in threes from the right. */
	public static String format(int seed) {
		String digits = Integer.toString(Math.max(0, seed));
		StringBuilder sb = new StringBuilder();
		int lead = digits.length() % 3;
		if (lead == 0) lead = 3;
		sb.append(digits, 0, Math.min(lead, digits.length()));
		for (int i = lead; i < digits.length(); i += 3) {
			sb.append('-').append(digits, i, i + 3);
		}
		return sb.toString();
	}

	/** Parses a typed code, ignoring spaces, dashes and other separators. Returns -1 if invalid. */
	public static int parse(String text) {
		if (text == null) return -1;
		StringBuilder digits = new StringBuilder();
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c >= '0' && c <= '9') digits.append(c);
		}
		if (digits.length() == 0 || digits.length() > 9) return -1;
		int v = Integer.parseInt(digits.toString());
		return v > 0 ? v : -1;
	}

	/** Deterministic display name for a seed, for example "Midnight Harimau". */
	public static String name(int seed) {
		int h = mix(seed);
		int a = Math.floorMod(h, ADJECTIVES.length);
		int n = Math.floorMod(h >>> 8, NOUNS.length);
		return ADJECTIVES[a] + " " + NOUNS[n];
	}

	private static int mix(int x) {
		x ^= x >>> 16;
		x *= 0x7feb352d;
		x ^= x >>> 15;
		x *= 0x846ca68b;
		x ^= x >>> 16;
		return x;
	}
}
