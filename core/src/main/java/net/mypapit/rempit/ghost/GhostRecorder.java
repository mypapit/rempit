/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.ghost;

import com.badlogic.gdx.math.Matrix4;

/**
 * Samples the player's bike every {@link GhostTrack#SAMPLE_DT} seconds of race clock.
 * The race clock starts when the bike first pulls away and keeps running through crashes,
 * so a replay shows the run exactly as it happened.
 */
public class GhostRecorder {
	private GhostTrack track = new GhostTrack();
	private int nextSample = 0;
	private boolean recording = false;

	public void start() {
		track = new GhostTrack();
		nextSample = 0;
		recording = true;
	}

	public void stop() {
		recording = false;
	}

	public boolean isRecording() {
		return recording;
	}

	/** Call every update step with the race clock and the bike body transform. */
	public void update(float raceClock, Matrix4 bodyTransform) {
		if (!recording) return;
		// Index-based so float drift over a long run cannot skip or double a sample.
		while (raceClock + 1e-3f >= nextSample * GhostTrack.SAMPLE_DT) {
			track.add(bodyTransform);
			nextSample++;
		}
	}

	/** Ends the recording with the official finish time and returns the run. */
	public GhostTrack finish(int finishMs) {
		recording = false;
		track.setFinishMs(finishMs);
		return track;
	}

	/** True when a new run should replace the saved ghost. */
	public static boolean isBetter(GhostTrack candidate, GhostTrack saved) {
		if (candidate == null || candidate.getSampleCount() < 2 || candidate.getFinishMs() <= 0) return false;
		return saved == null || saved.getFinishMs() <= 0 || candidate.getFinishMs() < saved.getFinishMs();
	}
}
