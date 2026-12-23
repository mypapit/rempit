/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.track;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

public class TrackGenerator {
	public IRandom random = new BasicRandom(100000);
	public int turnAngleSmoothFactor = 2;
	public float turnAngleZeroFactor = 0.2f;
	public float sharpAngleReference = 75;
	/** Largest single turn in degrees. 90 keeps the original Motoman layout. */
	public float maxTurnAngle = 90;
	public float trackLen = 100;
	public float segLen = 1;
	public float segWidth = 1;
	public float segPad = 0.5f;
	enum Layout { RANDOM, GRAND_PRIX, CITY }
	Layout layout = Layout.RANDOM;
	/** Planned turn angle per segment index, built at the start of each structured attempt. */
	private float[] layoutPlan;

	private float maxProgress = 0;
	private float tTLen = 0;

	public long trackDataRandomSeed = 100000;

	/**
	 * Maximum generation-loop iterations per attempt before the attempt is abandoned.
	 * About 57% of seeds finish their original layout inside this budget. The rest used to
	 * backtrack into dead-end pockets for seconds to minutes (seed 228309: ~68 s on a
	 * mid-range Android phone) and now switch to a re-seeded layout instead.
	 */
	public int attemptIterationBudget = 10000;
	/** Re-seeded attempts tried after the original seed exhausts its budget, before safe mode. */
	public int maxReseedAttempts = 6;

	/** Number of attempts used by the last {@link #generate()} call (1 = original seed layout). */
	private int lastAttemptCount = 0;
	/** True when the last {@link #generate()} needed the forward-only safe layout. */
	private boolean lastUsedSafeMode = false;

	private boolean safeMode = false;
	private float safeHeading = 0;

	private static class UpdateTurnAngleContext {
		public int retryCount = 0;
	}

	private float lastTurnAngle = 0;
	private int updateTurnAngleCounter = 0;

	private float updateTurnAngle(UpdateTurnAngleContext context, int segIndex) {
		if (++context.retryCount > 10) return Float.NaN;
		if (layout == Layout.CITY && !safeMode) {
			return context.retryCount == 1 ? layoutPlan[segIndex] : 0f;
		}
		if (safeMode) {
			return safeTurnAngle(context.retryCount);
		}
		if (layoutPlan != null) {
			return plannedTurnAngle(segIndex, context.retryCount);
		}
		if (((++updateTurnAngleCounter) % turnAngleSmoothFactor) == 0) {
			return lastTurnAngle;
		}
		if (Math.abs(lastTurnAngle) > 60 &&
			random.next() < 0.8) {
			return lastTurnAngle;
		}
		if (Math.abs(lastTurnAngle) > 30 &&
			random.next() < 0.2) {
			return lastTurnAngle;
		}
		float a = random.next();
		a = Math.max(0, -turnAngleZeroFactor + a * (1 + turnAngleZeroFactor)) * maxTurnAngle;
		float signedA = a * (random.next() > 0.5f ? 1 : -1);
		if (a < sharpAngleReference) {
			lastTurnAngle = signedA;
		}
		return signedA;
	}

	/** Fallback variants tried, in order, when the planned turn collides with earlier road. */
	private float plannedTurnAngle(int segIndex, int retryCount) {
		float p = segIndex < layoutPlan.length ? layoutPlan[segIndex] : 0f;
		switch (retryCount) {
		case 1: return p;
		case 2: return p * 0.6f;
		case 3: return 0f;
		case 4: return p != 0f ? -p : 15f;
		case 5: return -15f;
		case 6: return 15f;
		case 7: return -30f;
		case 8: return 30f;
		case 9: return -45f;
		default: return 45f;
		}
	}

	private int planPos;
	private float planHeading;

	private void planAdd(int count, float anglePerSeg) {
		for (int i = 0; i < count && planPos < layoutPlan.length; i++) {
			layoutPlan[planPos++] = anglePerSeg;
		}
		planHeading += count * anglePerSeg;
	}

	private int planRange(int min, int max) {
		return min + (int) (random.next() * (max - min + 1));
	}

	private int planMainEnd;
	private float planLapDir;

	/**
	 * Picks a turn direction so the overall heading follows one full lap (360 degrees) over
	 * the length of the track, which makes the road come back around towards the start like a
	 * real circuit. A corner against the lap direction is allowed while it stays close to plan.
	 */
	private float planDir(float totalTurn) {
		float target = planLapDir * 360f * Math.min(1f, planPos / (float) planMainEnd);
		float with = Math.abs(planHeading + planLapDir * totalTurn - target);
		float against = Math.abs(planHeading - planLapDir * totalTurn - target);
		if (against < 100f && random.next() < 0.22f) return -planLapDir;
		return with <= against ? planLapDir : -planLapDir;
	}

	/** Short city blocks with eased bends. Keep moving forward to avoid switchbacks. */
	private void buildCityPlan() {
		int segments = (int) Math.ceil(trackLen / segLen);
		layoutPlan = new float[segments + 1];
		planPos = 1;
		planHeading = 0f;
		while (planPos < segments) {
			planAdd(planRange(6, 12), 0f);
			int steps = planRange(4, 6);
			if (planPos + steps > segments - 4) break;
			float turn = planRange(2, 4) * maxTurnAngle / 4f;
			if (random.next() < 0.5f) turn = -turn;
			// Half-rate entry and exit soften the transition to each straight.
			if (Math.abs(planHeading + turn * (steps - 1)) > 60f) turn = -turn;
			planAdd(1, turn / 2f);
			planAdd(steps - 2, turn);
			planAdd(1, turn / 2f);
		}
	}

	/**
	 * Builds a conventional circuit: a main straight, then a sequence of named corner types
	 * joined by straights, and a closing straight to the finish.
	 */
	private void buildLayoutPlan() {
		int segs = (int) Math.ceil(trackLen / segLen) + 64;
		layoutPlan = new float[segs];
		planPos = 1;
		planHeading = 0f;
		planLapDir = random.next() < 0.5f ? 1f : -1f;
		int finishStraight = 10;
		planMainEnd = segs - finishStraight - 64;
		planAdd(planRange(12, 18), 0f); // main straight
		while (planPos < planMainEnd) {
			float r = random.next();
			float d;
			if (r < 0.28f) { // 90 degree corner
				d = planDir(90f);
				planAdd(3, 30f * d);
			} else if (r < 0.43f) { // hairpin
				d = planDir(180f);
				planAdd(6, 30f * d);
			} else if (r < 0.58f) { // chicane
				d = random.next() < 0.5f ? 1f : -1f;
				planAdd(2, 25f * d);
				planAdd(1, 0f);
				planAdd(2, -25f * d);
			} else if (r < 0.78f) { // fast sweeper
				d = planDir(45f);
				planAdd(5, 9f * d);
			} else if (r < 0.90f) { // esses
				d = random.next() < 0.5f ? 1f : -1f;
				planAdd(3, 15f * d);
				planAdd(3, -15f * d);
			} else { // double apex
				d = planDir(90f);
				planAdd(2, 22.5f * d);
				planAdd(2, 0f);
				planAdd(2, 22.5f * d);
			}
			planAdd(planRange(3, 9), 0f); // linking straight
			if (random.next() < 0.25f) planAdd(planRange(6, 14), 0f); // back straight
		}
		// remaining entries stay 0: closing straight to the finish
	}

	/**
	 * Forward-only turn choice used as the last-resort layout. The absolute heading is kept
	 * within +/-60 degrees of the start direction so the track always advances and cannot
	 * loop back into itself. The final retry always goes straight.
	 */
	private float safeTurnAngle(int retryCount) {
		if (retryCount >= 10) return 0;
		float a = (random.next() * 2f - 1f) * Math.min(35f, maxTurnAngle);
		float next = safeHeading + a;
		if (next > 60f) a = 60f - safeHeading;
		if (next < -60f) a = -60f - safeHeading;
		return a;
	}

	/**
	 * Generates the track. The original seed layout is tried first, so every seed that
	 * finishes within {@link #attemptIterationBudget} produces exactly the same track as
	 * before. A seed that exhausts the budget is retried with deterministic derived random
	 * streams, and finally with a forward-only safe layout, so generation always ends quickly.
	 */
	public TrackData generate() {
		final IRandom originalRandom = random;
		lastUsedSafeMode = false;
		layoutPlan = null;
		try {
			for (int attempt = 0; attempt <= maxReseedAttempts + 1; ++attempt) {
				lastAttemptCount = attempt + 1;
				safeMode = attempt > maxReseedAttempts;
				if (attempt > 0) {
					random = new BasicRandom(deriveSeed(trackDataRandomSeed, attempt));
					lastTurnAngle = 0;
					updateTurnAngleCounter = 0;
				}
				layoutPlan = null;
				if (!safeMode) {
					if (layout == Layout.GRAND_PRIX) buildLayoutPlan();
					if (layout == Layout.CITY) buildCityPlan();
				}
				int budget = safeMode ? Integer.MAX_VALUE : attemptIterationBudget;
				TrackData td = generateAttempt(budget);
				if (td != null) {
					lastUsedSafeMode = safeMode;
					return td;
				}
			}
			throw new IllegalStateException("Track generation failed for seed " + trackDataRandomSeed);
		} finally {
			random = originalRandom;
			safeMode = false;
			layoutPlan = null;
		}
	}

	static int deriveSeed(long seed, int attempt) {
		long h = seed * 0x9E3779B97F4A7C15L + attempt * 0xBF58476D1CE4E5B9L;
		h ^= (h >>> 31);
		return (int) (h ^ (h >>> 32));
	}

	public int getLastAttemptCount() {
		return lastAttemptCount;
	}

	public boolean isLastUsedSafeMode() {
		return lastUsedSafeMode;
	}

	private TrackData generateAttempt(int iterationBudget) {
		List<TrackSegment> tss = new ArrayList<TrackSegment>();
		tTLen = 0;
		safeHeading = 0;
		int iterations = 0;
		// Cached boundary lines + bounding boxes of segments whose end edge is finalized.
		Map<TrackSegment, TrackSegLines> linesCache = new IdentityHashMap<TrackSegment, TrackSegLines>();
		Map<TrackSegment, float[]> boundsCache = new IdentityHashMap<TrackSegment, float[]>();
		float[] boundsA = new float[4];

		final String turnAngleContextKey = "turnAngleContext";
		TrackSegment lastSeg = new TrackSegment();
		lastSeg.x1 = 0;
		lastSeg.y1 = 0;
		lastSeg.l1 = -segWidth;
		lastSeg.r1 = segWidth;
		lastSeg.w1 = 0;
		lastSeg.x2 = 0;
		lastSeg.y2 = segLen;
		lastSeg.attributes.put(turnAngleContextKey, new UpdateTurnAngleContext());
		tss.add(lastSeg);
		tTLen += segLen;

		Vector3 vec = new Vector3();
		Matrix4 mat = new Matrix4();
		IsLineIntersectST st = new IsLineIntersectST();
		TrackSegLine[] linesA = new TrackSegLine[4];
		TrackSegLine[] linesB = new TrackSegLine[4];
		genLoop: while (tTLen < trackLen) {
			if (++iterations > iterationBudget) {
				return null;
			}
			float turnAngle = updateTurnAngle((UpdateTurnAngleContext) lastSeg.attributes.get(turnAngleContextKey), tss.size());
			if (turnAngle != turnAngle) {
				if (tss.size() < 2) {
					lastSeg.attributes.put(turnAngleContextKey, new UpdateTurnAngleContext());
				} else {
					tTLen -= vec.set(lastSeg.x2 - lastSeg.x1, lastSeg.y2 - lastSeg.y1, 0).len();
					if (safeMode) {
						safeHeading -= ((Float) lastSeg.attributes.get(SAFE_TURN_KEY));
					}
					lastSeg = tss.get(tss.size() - 2);
					tss.remove(tss.size() - 1);
				}
				continue genLoop;
			}

			TrackSegment curSeg = new TrackSegment();
			curSeg.x1 = lastSeg.x2;
			curSeg.y1 = lastSeg.y2;
			curSeg.attributes.put(turnAngleContextKey, new UpdateTurnAngleContext());

			vec.set(lastSeg.x2 - lastSeg.x1, lastSeg.y2 - lastSeg.y1, 0).nor();
			float lastTurnAngle = (float) (Math.atan2(vec.y, vec.x) * (180 / Math.PI)) - 90;

			curSeg.w1 = lastTurnAngle + turnAngle;
			vec.set(0, segLen, 0);
			mat.idt();
			mat.translate(curSeg.x1, curSeg.y1, 0);
			mat.rotate(0, 0, 1, curSeg.w1);
			vec.mul(mat);
			curSeg.x2 = vec.x;
			curSeg.y2 = vec.y;
			curSeg.l1 = -segWidth;
			curSeg.r1 = segWidth;

			TrackSegLines lastSegLines = getLinesByPathAndHead(lastSeg);
			TrackSegLines curSegLines = getLinesByPathAndHead(curSeg);
			doLineIntersect(
					lastSegLines.l.x1, lastSegLines.l.y1, lastSegLines.l.x2, lastSegLines.l.y2,
					curSegLines.l.x2, curSegLines.l.y2, curSegLines.l.x1, curSegLines.l.y1, st);
			float lx, ly;
			if (st.t == st.t) {
				lx = lastSegLines.l.x1 + (lastSegLines.l.x2 - lastSegLines.l.x1) * st.t;
				ly = lastSegLines.l.y1 + (lastSegLines.l.y2 - lastSegLines.l.y1) * st.t;
			} else {
				lx = curSegLines.l.x2;
				ly = curSegLines.l.y2;
			}
			doLineIntersect(
					lastSegLines.r.x2, lastSegLines.r.y2, lastSegLines.r.x1, lastSegLines.r.y1,
					curSegLines.r.x1, curSegLines.r.y1, curSegLines.r.x2, curSegLines.r.y2, st);
			float rx, ry;
			if (st.t == st.t) {
				rx = lastSegLines.r.x2 + (lastSegLines.r.x1 - lastSegLines.r.x2) * st.t;
				ry = lastSegLines.r.y2 + (lastSegLines.r.y1 - lastSegLines.r.y2) * st.t;
			} else {
				rx = curSegLines.r.x1;
				ry = curSegLines.r.y1;
			}
			float lLen = vec.set(lx - curSeg.x1, ly - curSeg.y1, 0).len();
			float rLen = vec.set(rx - curSeg.x1, ry - curSeg.y1, 0).len();
			vec.set(ry - ly, rx - lx, 0).nor();
			float ang = (float) (Math.atan2(vec.x, vec.y) * (180 / Math.PI));
			lastSeg.l2 = -lLen;
			lastSeg.r2 = rLen;
			lastSeg.w2 = ang;
			// lastSeg's end edge just changed, so any cached geometry for it is stale.
			linesCache.remove(lastSeg);
			boundsCache.remove(lastSeg);
			curSeg.l1 = -lLen;
			curSeg.r1 = rLen;
			curSeg.w1 = ang;

			linesA[0] = curSegLines.hp;
			linesA[1] = curSegLines.lp;
			linesA[2] = curSegLines.rp;
			linesA[3] = curSegLines.tp;
			boolean noCollision = true;
			linesBounds(linesA, boundsA);
			trackSegCollsionTest1: for (int i = 0; noCollision && i < tss.size() - 1; ++i) {
				TrackSegment ts = tss.get(i);
				if (ts == lastSeg) continue;
				if (!boundsOverlap(boundsA, cachedBounds(ts, linesCache, boundsCache))) continue;
				TrackSegLines tsLines = cachedLines(ts, linesCache);
				linesB[0] = tsLines.hp;
				linesB[1] = tsLines.lp;
				linesB[2] = tsLines.rp;
				linesB[3] = tsLines.tp;
				for (TrackSegLine lineA : linesA) {
					for (TrackSegLine lineB : linesB) {
						if (isLineIntersect(lineA.x1, lineA.y1, lineA.x2, lineA.y2,
								lineB.x1, lineB.y1, lineB.x2, lineB.y2)) {
							noCollision = false;
							break trackSegCollsionTest1;
						}
					}
				}
			}
			if (noCollision) {
				TrackSegLines semiFinalizedLastSegLines = getLinesByPathAndAll(lastSeg);
				linesA[0] = semiFinalizedLastSegLines.hp;
				linesA[1] = semiFinalizedLastSegLines.lp;
				linesA[2] = semiFinalizedLastSegLines.rp;
				linesA[3] = semiFinalizedLastSegLines.tp;
				linesBounds(linesA, boundsA);
				trackSegCollsionTest2: for (int i = 0; noCollision && i < tss.size() - 2; ++i) {
					TrackSegment ts = tss.get(i);
					if (ts == lastSeg) continue;
					if (!boundsOverlap(boundsA, cachedBounds(ts, linesCache, boundsCache))) continue;
					TrackSegLines tsLines = cachedLines(ts, linesCache);
					linesB[0] = tsLines.hp;
					linesB[1] = tsLines.lp;
					linesB[2] = tsLines.rp;
					linesB[3] = tsLines.tp;
					for (TrackSegLine lineA : linesA) {
						for (TrackSegLine lineB : linesB) {
							if (isLineIntersect(lineA.x1, lineA.y1, lineA.x2, lineA.y2,
									lineB.x1, lineB.y1, lineB.x2, lineB.y2)) {
								noCollision = false;
								break trackSegCollsionTest2;
							}
						}
					}
				}
			}

			if (noCollision) {
				tTLen += vec.set(curSeg.x2 - curSeg.x1, curSeg.y2 - curSeg.y1, 0).len();
				if (safeMode) {
					curSeg.attributes.put(SAFE_TURN_KEY, turnAngle);
					safeHeading += turnAngle;
				}
				tss.add(curSeg);
				lastSeg = curSeg;
			}
		}

		if (tTLen < trackLen) return null;

		TrackSegment finalSeg = lastSeg;
		TrackSegLines finalSegLines = getLinesByPathAndHead(finalSeg);
		float lLen = vec.set(finalSegLines.l.x1 - finalSeg.x2, finalSegLines.l.y1 - finalSeg.y2, 0).len();
		float rLen = vec.set(finalSegLines.r.x2 - finalSeg.x2, finalSegLines.r.y2 - finalSeg.y2, 0).len();
		vec.set(finalSegLines.r.y2 - finalSegLines.l.y1, finalSegLines.r.x2 - finalSegLines.l.x1, 0).nor();
		float ang = (float) (Math.atan2(vec.x, vec.y) * (180 / Math.PI));
		finalSeg.l2 = -lLen;
		finalSeg.r2 = rLen;
		finalSeg.w2 = ang;

		for (TrackSegment ts : tss) {
			ts.attributes.remove(turnAngleContextKey);
			ts.attributes.remove(SAFE_TURN_KEY);
		}
		return link(tss);
	}

	/** Makes a track from segments that already have their geometry, such as one sent by another phone. */
	public TrackData link(List<TrackSegment> tss) {
		TrackSegment prevTS = null;
		for (TrackSegment ts : tss) {
			ts.attributes.put("lines", getLinesByPathAndAll(ts));
			ts.prev = prevTS;
			if (prevTS != null) prevTS.next = ts;
			prevTS = ts;
		}

		TrackData ti = new TrackData();
		ti.trackSegments = tss;
		ti.randomSeed = trackDataRandomSeed;
		return ti;
	}

	private static final String SAFE_TURN_KEY = "safeTurn";
	/** Margin so float rounding at touching edges never skips a real intersection test. */
	private static final float BOUNDS_MARGIN = 0.01f;

	private TrackSegLines cachedLines(TrackSegment ts, Map<TrackSegment, TrackSegLines> cache) {
		TrackSegLines lines = cache.get(ts);
		if (lines == null) {
			lines = getLinesByPathAndAll(ts);
			cache.put(ts, lines);
		}
		return lines;
	}

	private float[] cachedBounds(TrackSegment ts, Map<TrackSegment, TrackSegLines> linesCache, Map<TrackSegment, float[]> boundsCache) {
		float[] b = boundsCache.get(ts);
		if (b == null) {
			TrackSegLines l = cachedLines(ts, linesCache);
			b = new float[4];
			linesBounds(new TrackSegLine[] { l.hp, l.lp, l.rp, l.tp }, b);
			boundsCache.put(ts, b);
		}
		return b;
	}

	/** Writes minX, minY, maxX, maxY of the given lines. NaN coordinates make the box NaN. */
	private static void linesBounds(TrackSegLine[] lines, float[] out) {
		float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
		float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
		boolean nan = false;
		for (TrackSegLine l : lines) {
			if (l.x1 != l.x1 || l.y1 != l.y1 || l.x2 != l.x2 || l.y2 != l.y2) nan = true;
			minX = Math.min(minX, Math.min(l.x1, l.x2));
			minY = Math.min(minY, Math.min(l.y1, l.y2));
			maxX = Math.max(maxX, Math.max(l.x1, l.x2));
			maxY = Math.max(maxY, Math.max(l.y1, l.y2));
		}
		if (nan) {
			minX = minY = maxX = maxY = Float.NaN;
		}
		out[0] = minX - BOUNDS_MARGIN;
		out[1] = minY - BOUNDS_MARGIN;
		out[2] = maxX + BOUNDS_MARGIN;
		out[3] = maxY + BOUNDS_MARGIN;
	}

	/** Conservative: returns true (must test) whenever either box is NaN. */
	private static boolean boundsOverlap(float[] a, float[] b) {
		return !(a[2] < b[0] || b[2] < a[0] || a[3] < b[1] || b[3] < a[1]);
	}

	public float getGenerationProgress() {
		float p = tTLen / trackLen;
		if (p > 1) p = 1;
		if (p > maxProgress) {
			maxProgress = p;
			return p;
		} else
			return maxProgress;
	}

	private TrackSegLines getLinesByPathAndHead(TrackSegment ts) {
		return getLinesOfTrackSegment(ts, true);
	}

	private TrackSegLines getLinesByPathAndAll(TrackSegment ts) {
		return getLinesOfTrackSegment(ts, false);
	}

	private Vector3 getLinesByPathAndHeadTmpVec = new Vector3();
	private Vector3 getLinesByPathAndHeadTmpVec2 = new Vector3();
	private Vector3 getLinesByPathAndHeadTmpVec3 = new Vector3();
	private Matrix4 getLinesByPathAndHeadTmpMat = new Matrix4();
	private IsLineIntersectST getLinesByPathAndHeadTmpST = new IsLineIntersectST();

	private TrackSegLines getLinesOfTrackSegment(TrackSegment ts, boolean isEndUndefined) {
		TrackSegLines tsl = new TrackSegLines();

		getLinesByPathAndHeadTmpMat.idt();
		getLinesByPathAndHeadTmpMat.translate(ts.x1, ts.y1, 0);
		getLinesByPathAndHeadTmpMat.rotate(0, 0, 1, ts.w1);

		getLinesByPathAndHeadTmpVec.set(ts.l1, 0, 0);
		getLinesByPathAndHeadTmpVec.mul(getLinesByPathAndHeadTmpMat);
		tsl.l.x2 = tsl.h.x1 = getLinesByPathAndHeadTmpVec.x;
		tsl.l.y2 = tsl.h.y1 = getLinesByPathAndHeadTmpVec.y;
		getLinesByPathAndHeadTmpVec.set(ts.r1, 0, 0);
		getLinesByPathAndHeadTmpVec.mul(getLinesByPathAndHeadTmpMat);
		tsl.r.x1 = tsl.h.x2 = getLinesByPathAndHeadTmpVec.x;
		tsl.r.y1 = tsl.h.y2 = getLinesByPathAndHeadTmpVec.y;

		getLinesByPathAndHeadTmpVec.set(ts.x2 - ts.x1, ts.y2 - ts.y1, 0);
		getLinesByPathAndHeadTmpVec.crs(0, 0, 1);
		getLinesByPathAndHeadTmpVec.nor();
		getLinesByPathAndHeadTmpVec2.set(ts.l1, 0, 0);
		getLinesByPathAndHeadTmpVec2.mul(getLinesByPathAndHeadTmpMat);
		getLinesByPathAndHeadTmpVec3.set(getLinesByPathAndHeadTmpVec);
		getLinesByPathAndHeadTmpVec3.scl(-(segWidth + segPad));
		getLinesByPathAndHeadTmpVec3.add(ts.x1, ts.y1, 0);
		doLineIntersect(ts.x1, ts.y1,
				getLinesByPathAndHeadTmpVec2.x,
				getLinesByPathAndHeadTmpVec2.y,
				getLinesByPathAndHeadTmpVec3.x,
				getLinesByPathAndHeadTmpVec3.y,
				getLinesByPathAndHeadTmpVec3.x + (ts.x2 - ts.x1),
				getLinesByPathAndHeadTmpVec3.y + (ts.y2 - ts.y1),
				getLinesByPathAndHeadTmpST);
		tsl.lp.x2 = tsl.hp.x1 = ts.x1 + (getLinesByPathAndHeadTmpVec2.x - ts.x1) * getLinesByPathAndHeadTmpST.t;
		tsl.lp.y2 = tsl.hp.y1 = ts.y1 + (getLinesByPathAndHeadTmpVec2.y - ts.y1) * getLinesByPathAndHeadTmpST.t;
		getLinesByPathAndHeadTmpVec3.set(getLinesByPathAndHeadTmpVec);
		getLinesByPathAndHeadTmpVec3.scl((segWidth + segPad));
		getLinesByPathAndHeadTmpVec3.add(ts.x1, ts.y1, 0);
		doLineIntersect(ts.x1, ts.y1,
				getLinesByPathAndHeadTmpVec2.x,
				getLinesByPathAndHeadTmpVec2.y,
				getLinesByPathAndHeadTmpVec3.x,
				getLinesByPathAndHeadTmpVec3.y,
				getLinesByPathAndHeadTmpVec3.x + (ts.x2 - ts.x1),
				getLinesByPathAndHeadTmpVec3.y + (ts.y2 - ts.y1),
				getLinesByPathAndHeadTmpST);
		tsl.rp.x1 = tsl.hp.x2 = ts.x1 + (getLinesByPathAndHeadTmpVec2.x - ts.x1) * getLinesByPathAndHeadTmpST.t;
		tsl.rp.y1 = tsl.hp.y2 = ts.y1 + (getLinesByPathAndHeadTmpVec2.y - ts.y1) * getLinesByPathAndHeadTmpST.t;

		if (isEndUndefined) {
			getLinesByPathAndHeadTmpVec.set(ts.x2 - ts.x1, ts.y2 - ts.y1, 0);
			getLinesByPathAndHeadTmpVec.crs(0, 0, 1);
			getLinesByPathAndHeadTmpVec.nor();

			tsl.l.x1 = tsl.t.x2 = ts.x2 + getLinesByPathAndHeadTmpVec.x * -segWidth;
			tsl.l.y1 = tsl.t.y2 = ts.y2 + getLinesByPathAndHeadTmpVec.y * -segWidth;
			tsl.r.x2 = tsl.t.x1 = ts.x2 + getLinesByPathAndHeadTmpVec.x * segWidth;
			tsl.r.y2 = tsl.t.y1 = ts.y2 + getLinesByPathAndHeadTmpVec.y * segWidth;

			tsl.lp.x1 = tsl.tp.x2 = ts.x2 + getLinesByPathAndHeadTmpVec.x * -(segWidth + segPad);
			tsl.lp.y1 = tsl.tp.y2 = ts.y2 + getLinesByPathAndHeadTmpVec.y * -(segWidth + segPad);
			tsl.rp.x2 = tsl.tp.x1 = ts.x2 + getLinesByPathAndHeadTmpVec.x * (segWidth + segPad);
			tsl.rp.y2 = tsl.tp.y1 = ts.y2 + getLinesByPathAndHeadTmpVec.y * (segWidth + segPad);
		} else {
			getLinesByPathAndHeadTmpMat.idt();
			getLinesByPathAndHeadTmpMat.translate(ts.x2, ts.y2, 0);
			getLinesByPathAndHeadTmpMat.rotate(0, 0, 1, ts.w2);

			getLinesByPathAndHeadTmpVec.set(ts.l2, 0, 0);
			getLinesByPathAndHeadTmpVec.mul(getLinesByPathAndHeadTmpMat);
			tsl.l.x1 = tsl.t.x2 = getLinesByPathAndHeadTmpVec.x;
			tsl.l.y1 = tsl.t.y2 = getLinesByPathAndHeadTmpVec.y;
			getLinesByPathAndHeadTmpVec.set(ts.r2, 0, 0);
			getLinesByPathAndHeadTmpVec.mul(getLinesByPathAndHeadTmpMat);
			tsl.r.x2 = tsl.t.x1 = getLinesByPathAndHeadTmpVec.x;
			tsl.r.y2 = tsl.t.y1 = getLinesByPathAndHeadTmpVec.y;

			getLinesByPathAndHeadTmpVec.set(ts.x2 - ts.x1, ts.y2 - ts.y1, 0);
			getLinesByPathAndHeadTmpVec.crs(0, 0, 1);
			getLinesByPathAndHeadTmpVec.nor();
			getLinesByPathAndHeadTmpVec2.set(ts.l2, 0, 0);
			getLinesByPathAndHeadTmpVec2.mul(getLinesByPathAndHeadTmpMat);
			getLinesByPathAndHeadTmpVec3.set(getLinesByPathAndHeadTmpVec);
			getLinesByPathAndHeadTmpVec3.scl(-(segWidth + segPad));
			getLinesByPathAndHeadTmpVec3.add(ts.x2, ts.y2, 0);
			doLineIntersect(ts.x2, ts.y2,
					getLinesByPathAndHeadTmpVec2.x,
					getLinesByPathAndHeadTmpVec2.y,
					getLinesByPathAndHeadTmpVec3.x,
					getLinesByPathAndHeadTmpVec3.y,
					getLinesByPathAndHeadTmpVec3.x + (ts.x2 - ts.x1),
					getLinesByPathAndHeadTmpVec3.y + (ts.y2 - ts.y1),
					getLinesByPathAndHeadTmpST);
			tsl.lp.x1 = tsl.tp.x2 = ts.x2 + (getLinesByPathAndHeadTmpVec2.x - ts.x2) * getLinesByPathAndHeadTmpST.t;
			tsl.lp.y1 = tsl.tp.y2 = ts.y2 + (getLinesByPathAndHeadTmpVec2.y - ts.y2) * getLinesByPathAndHeadTmpST.t;
			getLinesByPathAndHeadTmpVec3.set(getLinesByPathAndHeadTmpVec);
			getLinesByPathAndHeadTmpVec3.scl((segWidth + segPad));
			getLinesByPathAndHeadTmpVec3.add(ts.x2, ts.y2, 0);
			doLineIntersect(ts.x2, ts.y2,
					getLinesByPathAndHeadTmpVec2.x,
					getLinesByPathAndHeadTmpVec2.y,
					getLinesByPathAndHeadTmpVec3.x,
					getLinesByPathAndHeadTmpVec3.y,
					getLinesByPathAndHeadTmpVec3.x + (ts.x2 - ts.x1),
					getLinesByPathAndHeadTmpVec3.y + (ts.y2 - ts.y1),
					getLinesByPathAndHeadTmpST);
			tsl.rp.x2 = tsl.tp.x1 = ts.x2 + (getLinesByPathAndHeadTmpVec2.x - ts.x2) * getLinesByPathAndHeadTmpST.t;
			tsl.rp.y2 = tsl.tp.y1 = ts.y2 + (getLinesByPathAndHeadTmpVec2.y - ts.y2) * getLinesByPathAndHeadTmpST.t;
		}

		return tsl;
	}

	private static class IsLineIntersectST {
		public float t;
		@SuppressWarnings("unused")
		public float s;
	}

	private static boolean isLineIntersect(
			float ax1, float ay1, float ax2, float ay2,
			float bx1, float by1, float bx2, float by2) {
		return doLineIntersect(ax1, ay1, ax2, ay2, bx1, by1, bx2, by2, null);
	}

	private static final double doLineIntersectEpslion = 0.0001;

	private static boolean doLineIntersect(
			float ax1, float ay1, float ax2, float ay2,
			float bx1, float by1, float bx2, float by2,
			IsLineIntersectST st) {
		float axd = ax2 - ax1;
		float ayd = ay2 - ay1;
		float bxd = bx2 - bx1;
		float byd = by2 - by1;

		float d = bxd * ayd - axd * byd;
		if (-doLineIntersectEpslion <= d && d <= doLineIntersectEpslion) {
			if (st != null) {
				st.t = Float.NaN;
				st.s = Float.NaN;
			}
			return false;
		}

		float di = 1 / d;
		float s = di * ((ax1 - bx1) * ayd - (ay1 - by1) * axd);
		float t = di * -(-(ax1 - bx1) * byd + (ay1 - by1) * bxd);

		if (st != null) {
			st.t = t;
			st.s = s;
		}
		return 0 <= s && s <= 1 && 0 <= t && t <= 1;
	}
}
