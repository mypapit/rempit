/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.ghost;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.track.CircuitPreset;

/** Saves one best ghost per circuit, bike and track code in the app's private storage. */
public final class GhostStore {
	private GhostStore() {
	}

	static String fileName(CircuitPreset circuit, BikeClass bike, int seed) {
		return "ghosts/" + circuit.name() + "_" + bike.name() + "_" + seed + ".ghost";
	}

	private static FileHandle file(CircuitPreset circuit, BikeClass bike, int seed) {
		return Gdx.files.local(fileName(circuit, bike, seed));
	}

	public static GhostTrack load(CircuitPreset circuit, BikeClass bike, int seed) {
		try {
			FileHandle f = file(circuit, bike, seed);
			if (!f.exists()) return null;
			return GhostTrack.read(f.read());
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Writes the ghost; failures are ignored because a ghost is a nice-to-have. */
	public static void save(CircuitPreset circuit, BikeClass bike, int seed, GhostTrack ghost) {
		try {
			FileHandle f = file(circuit, bike, seed);
			FileHandle tmp = f.sibling(f.name() + ".tmp");
			ghost.write(tmp.write(false));
			tmp.moveTo(f);
		} catch (Exception e) {
			Gdx.app.error("REMPIT_GHOST", "save failed", e);
		}
	}
}
