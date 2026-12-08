/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.ghost;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

public class GhostTrackTest {

	private static Matrix4 pose(float x, float z, float yawDeg) {
		return new Matrix4().translate(x, 0.5f, z).rotate(0, 1, 0, yawDeg);
	}

	/** Records a straight run at 10 m/s over 2 s using the real 60 Hz step pattern. */
	private static GhostTrack recordRun(int finishMs) {
		GhostRecorder rec = new GhostRecorder();
		rec.start();
		for (int step = 1; step <= 120; step++) {
			float clock = step * (1 / 60f);
			rec.update(clock, pose(0f, clock * 10f, 0f));
		}
		return rec.finish(finishMs);
	}

	@Test
	public void recorderSamplesAtTwentyHertzWithoutDrift() {
		GhostTrack g = recordRun(2000);
		// 2 s at 0.05 s spacing: samples 0..40 inclusive.
		assertEquals(41, g.getSampleCount());
		assertEquals(2.0f, g.getDuration(), 1e-4f);
	}

	@Test
	public void sampleInterpolatesPositionAndRotation() {
		GhostTrack g = new GhostTrack();
		g.add(pose(0f, 0f, 0f));
		g.add(pose(0f, 1f, 90f));
		Matrix4 out = new Matrix4();
		assertTrue(g.sample(GhostTrack.SAMPLE_DT * 0.5f, out));
		Vector3 p = out.getTranslation(new Vector3());
		assertEquals(0.5f, p.z, 1e-4f);
		assertEquals(0.5f, p.y, 1e-4f);
		// Halfway between 0 and 90 degrees of yaw: forward (0,0,1) turns to about 45 degrees.
		Vector3 fwd = new Vector3(0, 0, 1).rot(out).nor();
		assertEquals(Math.sin(Math.toRadians(45)), fwd.x, 1e-3);
		assertEquals(Math.cos(Math.toRadians(45)), fwd.z, 1e-3);
	}

	@Test
	public void sampleOutsideRunReturnsFalse() {
		GhostTrack g = recordRun(2000);
		Matrix4 out = new Matrix4();
		assertFalse(g.sample(-0.1f, out));
		assertTrue(g.sample(1.0f, out));
		assertFalse(g.sample(5f, out));
		assertFalse(new GhostTrack().sample(0f, out));
	}

	@Test
	public void writeReadRoundTrip() throws Exception {
		GhostTrack g = recordRun(64321);
		ByteArrayOutputStream bos = new ByteArrayOutputStream();
		g.write(bos);
		GhostTrack r = GhostTrack.read(new ByteArrayInputStream(bos.toByteArray()));
		assertNotNull(r);
		assertEquals(64321, r.getFinishMs());
		assertEquals(g.getSampleCount(), r.getSampleCount());
		Matrix4 a = new Matrix4();
		Matrix4 b = new Matrix4();
		g.sample(1.234f, a);
		r.sample(1.234f, b);
		for (int i = 0; i < 16; i++) assertEquals(a.val[i], b.val[i], 1e-6f);
	}

	@Test
	public void readRejectsJunk() {
		assertNull(GhostTrack.read(new ByteArrayInputStream(new byte[] { 1, 2, 3, 4 })));
		assertNull(GhostTrack.read(new ByteArrayInputStream(new byte[0])));
	}

	@Test
	public void onlyFasterRunsReplaceTheSavedGhost() {
		GhostTrack slow = recordRun(70000);
		GhostTrack fast = recordRun(65000);
		assertTrue(GhostRecorder.isBetter(slow, null));
		assertTrue(GhostRecorder.isBetter(fast, slow));
		assertFalse(GhostRecorder.isBetter(slow, fast));
		assertFalse(GhostRecorder.isBetter(fast, fast));
		assertFalse(GhostRecorder.isBetter(new GhostTrack(), null));
	}
}
