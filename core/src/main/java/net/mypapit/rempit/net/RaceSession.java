/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.RiderOutfit;
import net.mypapit.rempit.track.TrackData;
import net.mypapit.rempit.track.TrackSegment;

/**
 * One race between the two phones: sends the track, starts both on the same clock, exchanges
 * bike states and compares the finish times. It outlives the connection, so a rider whose
 * opponent has left can still finish.
 */
public final class RaceSession {
	public enum Result {
		/** Still riding, or waiting for the other rider's time. */
		OPEN, WON, LOST, DRAW,
		/** Finished, but the connection was lost before the other rider's time arrived. */
		UNKNOWN
	}

	/** From both phones ready to the start. Leaves time for a slow message before 3-2-1. */
	static final int COUNTDOWN = 4500;
	static final int STATE_EVERY = 50, PING_EVERY = 1000;
	/** With this many messages stuck, states slow down so that the link does not fall further behind. */
	static final int MAX_PENDING = 4, BLOCKED_EVERY = 250;
	static final int SILENCE = 5000, LOAD_SILENCE = 45000;
	private static final long NEVER = Long.MIN_VALUE;

	private final RaceLink link;
	private final LongSupplier clock;
	private final ClockSync sync;
	private final boolean host;
	private final RaceSetup setup;
	private final String name, peerName;
	private final BikeClass bike, peerBike;
	private final RiderOutfit outfit, peerOutfit;

	private TrackData track;
	private int checksum;
	private boolean loaded, peerLoaded, peerGone, peerLeft;
	private long startAt = NEVER, loadedAt, lastState = NEVER;
	private int ownMs = -1, peerMs = -1;
	private RaceState peer;

	RaceSession(RaceLink link, LongSupplier clock, ClockSync sync, boolean host, RaceSetup setup,
			String name, String peerName, BikeClass bike, BikeClass peerBike,
			RiderOutfit outfit, RiderOutfit peerOutfit) {
		this.link = link;
		this.clock = clock;
		this.sync = sync;
		this.host = host;
		this.setup = setup;
		this.name = name;
		this.peerName = peerName;
		this.bike = bike;
		this.peerBike = peerBike;
		this.outfit = outfit;
		this.peerOutfit = peerOutfit;
	}

	/** Host only: the generated track, which also goes to the other phone. */
	public void provideTrack(TrackData data) {
		if (track != null) return;
		float[] geometry = pack(data);
		track = data;
		checksum = Wire.checksum(geometry);
		if (!peerGone) link.send(Wire.track(bike, peerBike, geometry));
	}

	void receiveTrack(float[] geometry) {
		track = unpack(setup, geometry);
		checksum = Wire.checksum(geometry);
	}

	static float[] pack(TrackData data) {
		float[] out = new float[data.trackSegments.size() * Wire.SEGMENT_FLOATS];
		int i = 0;
		for (TrackSegment s : data.trackSegments) {
			for (float f : new float[] { s.x1, s.y1, s.l1, s.r1, s.w1, s.x2, s.y2, s.l2, s.r2, s.w2 }) out[i++] = f;
		}
		return out;
	}

	static TrackData unpack(RaceSetup setup, float[] g) {
		List<TrackSegment> road = new ArrayList<>();
		for (int i = 0; i < g.length;) {
			TrackSegment s = new TrackSegment();
			s.x1 = g[i++];
			s.y1 = g[i++];
			s.l1 = g[i++];
			s.r1 = g[i++];
			s.w1 = g[i++];
			s.x2 = g[i++];
			s.y2 = g[i++];
			s.l2 = g[i++];
			s.r2 = g[i++];
			s.w2 = g[i++];
			road.add(s);
		}
		return setup.circuit.createDuelGenerator(setup.seed).link(road);
	}

	/** Call once the race screen is ready to ride. */
	public void loaded() {
		if (loaded) return;
		loaded = true;
		loadedAt = clock.getAsLong();
		if (!peerGone) link.send(Wire.loaded(checksum));
		startWhenReady();
	}

	/** Returns false when the other phone built a different track. */
	boolean peerLoaded(int peerChecksum) {
		peerLoaded = true;
		if (peerChecksum != checksum) return false;
		startWhenReady();
		return true;
	}

	private void startWhenReady() {
		if (!host || !loaded || !peerLoaded || startAt != NEVER || peerGone) return;
		startAt = clock.getAsLong() + COUNTDOWN;
		link.send(Wire.go(startAt));
	}

	void go(long hostStart) {
		if (!host && startAt == NEVER) startAt = hostStart - sync.offset();
	}

	/** True once both phones know when the race starts. */
	public boolean isScheduled() {
		return startAt != NEVER;
	}

	public boolean isStarted() {
		return isScheduled() && raceMs() >= 0;
	}

	/** Milliseconds since the start; negative during the countdown. */
	public int raceMs() {
		return startAt == NEVER ? -COUNTDOWN : (int) (clock.getAsLong() - startAt);
	}

	/** Sends the own bike's state when the next one is due. The caller may reuse the object. */
	public void report(RaceState own) {
		if (peerGone || !isScheduled()) return;
		long now = clock.getAsLong();
		int wait = link.pending() < MAX_PENDING ? STATE_EVERY : BLOCKED_EVERY;
		if (lastState != NEVER && now - lastState < wait) return;
		// Keeps 20 a second when frames do not divide evenly into 50 ms.
		lastState = lastState == NEVER || now - lastState > 2 * STATE_EVERY ? now : lastState + STATE_EVERY;
		link.send(Wire.state(own));
	}

	void peerState(RaceState s) {
		peer = s;
	}

	/** The other bike's newest state, or null. */
	public RaceState peerState() {
		return peer;
	}

	public void finish(int raceMs) {
		if (ownMs >= 0) return;
		ownMs = Math.max(0, raceMs);
		if (!peerGone) link.send(Wire.finish(ownMs));
	}

	void peerFinish(int raceMs) {
		if (peerMs < 0) peerMs = raceMs;
	}

	void peerGone() {
		peerGone = true;
	}

	void peerLeft() {
		peerGone = peerLeft = true;
	}

	/** The other rider left or the connection was lost. */
	public boolean isPeerGone() {
		return peerGone;
	}

	/** The other rider chose to leave, so this is not a lost connection. */
	public boolean hasPeerLeft() {
		return peerLeft;
	}

	/** True when a loaded phone has waited too long for the other one. */
	boolean isStuck() {
		return loaded && !isScheduled() && clock.getAsLong() - loadedAt > LOAD_SILENCE;
	}

	int silenceLimit() {
		return isScheduled() ? SILENCE : LOAD_SILENCE;
	}

	/** Own time in milliseconds, or -1 before the finish. */
	public int finishMs() {
		return ownMs;
	}

	public int peerFinishMs() {
		return peerMs;
	}

	public Result result() {
		if (ownMs < 0) return Result.OPEN;
		if (peerMs < 0) return peerLeft ? Result.WON : peerGone ? Result.UNKNOWN : Result.OPEN;
		return ownMs < peerMs ? Result.WON : ownMs > peerMs ? Result.LOST : Result.DRAW;
	}

	/** Null on the host until {@link #provideTrack}. */
	public TrackData track() {
		return track;
	}

	public RaceSetup setup() {
		return setup;
	}

	public boolean isHost() {
		return host;
	}

	public String name() {
		return name;
	}

	public String peerName() {
		return peerName;
	}

	public BikeClass bike() {
		return bike;
	}

	/** What this phone's rider wears in the race. The guest's shirt changes when both would look alike. */
	public RiderOutfit outfit() {
		return outfit;
	}

	public RiderOutfit peerOutfit() {
		return peerOutfit;
	}

	public BikeClass peerBike() {
		return peerBike;
	}
}
