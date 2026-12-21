/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

/**
 * Stunt combo chain. Points earned during a stunt are "unbanked" until the chain ends.
 * Landing a stunt cleanly opens a short window; starting another stunt inside it extends
 * the chain (2x, 3x, up to 4x). When the window runs out the chain is banked with its
 * multiplier. A crash or bail before banking loses the unbanked points.
 *
 * Pure logic with no libGDX dependency so it can be unit tested.
 */
public final class StuntCombo {
	public static final float WINDOW_SECONDS = 2.5f;
	public static final int MAX_MULTIPLIER = 4;

	private float banked = 0;
	private float pending = 0;
	private float pendingAtStart;
	private int chain = 0;
	private float window = 0;
	private boolean stuntActive = false;

	private float lastBankedBonus = 0;
	private float lastLost = 0;
	private int bestChain = 0;

	public void reset() {
		banked = 0;
		pending = 0;
		pendingAtStart = 0;
		chain = 0;
		window = 0;
		stuntActive = false;
		lastBankedBonus = 0;
		lastLost = 0;
		bestChain = 0;
	}

	public void onStuntStart() {
		pendingAtStart = pending;
		stuntActive = true;
	}

	public void addPoints(float points) {
		if (points > 0) pending += points;
	}

	/** A tiny lift must earn a full mark to extend a chain or refresh its timer. */
	public boolean onWheelieLanded() {
		if (pending - pendingAtStart < 1f) {
			pending = pendingAtStart;
			stuntActive = false;
			return false;
		}
		onStuntLanded();
		return true;
	}

	/** Stunt finished cleanly: extend the chain and open the window for the next trick. */
	public void onStuntLanded() {
		stuntActive = false;
		chain++;
		bestChain = Math.max(bestChain, chain);
		window = WINDOW_SECONDS;
	}

	/** Stunt ended without points (aborted) but not crashed: keeps the chain, no extension. */
	public void onStuntAborted() {
		stuntActive = false;
		if (chain > 0) {
			window = Math.max(window, 0.5f);
		} else if (pending > 0) {
			chain = 1;
			window = WINDOW_SECONDS;
		}
	}

	/** Crash or bail: unbanked points are lost. Returns the points lost. */
	public float onBail() {
		lastLost = pending;
		pending = 0;
		chain = 0;
		window = 0;
		stuntActive = false;
		return lastLost;
	}

	/**
	 * Advances the window. Returns the bonus banked on this step (0 if nothing banked).
	 */
	public float update(float delta) {
		if (stuntActive || chain == 0) return 0;
		window -= delta;
		if (window > 0) return 0;
		return bank();
	}

	/** Banks immediately, for example when the race finishes. Returns the bonus added. */
	public float bank() {
		float bonus = pending * (getMultiplier() - 1);
		banked += pending + bonus;
		lastBankedBonus = bonus;
		pending = 0;
		chain = 0;
		window = 0;
		return bonus;
	}

	/** Banked points plus unbanked points at 1x: what the HUD shows as the live score. */
	public int getTotal() {
		return (int) (banked + pending);
	}

	public int getBanked() {
		return (int) banked;
	}

	public int getPending() {
		return (int) pending;
	}

	public int getChain() {
		return chain;
	}

	public int getBestChain() {
		return bestChain;
	}

	/** Multiplier the current chain would bank at. */
	public int getMultiplier() {
		return Math.max(1, Math.min(MAX_MULTIPLIER, chain));
	}

	/** 0..1 remaining window, 1 while a stunt is in progress inside a chain. */
	public float getWindowFraction() {
		if (chain == 0) return 0;
		if (stuntActive) return 1;
		return Math.max(0, Math.min(1, window / WINDOW_SECONDS));
	}

	public boolean isStuntActive() {
		return stuntActive;
	}

	public float getLastBankedBonus() {
		return lastBankedBonus;
	}
}
