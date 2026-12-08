/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.ghost;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;

/**
 * A recorded Time Attack run: the bike's body transform sampled at a fixed rate from the
 * moment the bike pulls away until it crosses the finish line. Played back as a
 * see-through "ghost" bike on later runs of the same track, circuit and bike.
 * Pure Java (no GL), so it can be unit tested.
 */
public class GhostTrack {
	public static final int FORMAT_VERSION = 1;
	/** 20 samples per second keeps a 2 minute run around 50 KB before compression. */
	public static final float SAMPLE_DT = 0.05f;
	private static final int FLOATS_PER_SAMPLE = 7; // x y z qx qy qz qw

	private float[] data = new float[FLOATS_PER_SAMPLE * 256];
	private int count = 0;
	private int finishMs = 0;

	public int getSampleCount() {
		return count;
	}

	public int getFinishMs() {
		return finishMs;
	}

	public void setFinishMs(int finishMs) {
		this.finishMs = finishMs;
	}

	/** Duration covered by the samples, in seconds. */
	public float getDuration() {
		return count <= 1 ? 0f : (count - 1) * SAMPLE_DT;
	}

	public void clear() {
		count = 0;
		finishMs = 0;
	}

	private final Vector3 tmpPos = new Vector3();
	private final Quaternion tmpRot = new Quaternion();

	/** Appends the translation and rotation of a body transform. */
	public void add(Matrix4 transform) {
		transform.getTranslation(tmpPos);
		transform.getRotation(tmpRot, true);
		add(tmpPos.x, tmpPos.y, tmpPos.z, tmpRot.x, tmpRot.y, tmpRot.z, tmpRot.w);
	}

	public void add(float x, float y, float z, float qx, float qy, float qz, float qw) {
		if ((count + 1) * FLOATS_PER_SAMPLE > data.length) {
			float[] n = new float[data.length * 2];
			System.arraycopy(data, 0, n, 0, count * FLOATS_PER_SAMPLE);
			data = n;
		}
		int o = count * FLOATS_PER_SAMPLE;
		data[o] = x;
		data[o + 1] = y;
		data[o + 2] = z;
		data[o + 3] = qx;
		data[o + 4] = qy;
		data[o + 5] = qz;
		data[o + 6] = qw;
		count++;
	}

	private final Quaternion qa = new Quaternion();
	private final Quaternion qb = new Quaternion();
	private final Vector3 pa = new Vector3();
	private final Vector3 pb = new Vector3();

	/**
	 * Writes the interpolated transform at time t (seconds since the bike pulled away).
	 * Returns false when there is nothing to show (no samples or t outside the run).
	 */
	public boolean sample(float t, Matrix4 out) {
		if (count == 0 || t < 0f || t > getDuration() + SAMPLE_DT) return false;
		float f = t / SAMPLE_DT;
		int i = (int) f;
		if (i >= count - 1) {
			i = count - 1;
			f = i;
		}
		int j = Math.min(count - 1, i + 1);
		float a = f - i;
		read(i, pa, qa);
		read(j, pb, qb);
		pa.lerp(pb, a);
		qa.slerp(qb, a);
		out.set(qa);
		out.setTranslation(pa);
		return true;
	}

	private void read(int i, Vector3 p, Quaternion q) {
		int o = i * FLOATS_PER_SAMPLE;
		p.set(data[o], data[o + 1], data[o + 2]);
		q.set(data[o + 3], data[o + 4], data[o + 5], data[o + 6]);
	}

	public void write(OutputStream os) throws IOException {
		DataOutputStream out = new DataOutputStream(new GZIPOutputStream(os));
		out.writeInt(FORMAT_VERSION);
		out.writeInt(finishMs);
		out.writeInt(count);
		for (int k = 0; k < count * FLOATS_PER_SAMPLE; k++) out.writeFloat(data[k]);
		out.close();
	}

	/** Reads a ghost; returns null if the data is from an unknown version or damaged. */
	public static GhostTrack read(InputStream is) {
		try {
			DataInputStream in = new DataInputStream(new GZIPInputStream(is));
			try {
				if (in.readInt() != FORMAT_VERSION) return null;
				GhostTrack g = new GhostTrack();
				g.finishMs = in.readInt();
				int n = in.readInt();
				if (n < 0 || n > 20 * 60 * 30) return null; // 30 min cap guards against junk
				g.data = new float[Math.max(FLOATS_PER_SAMPLE, n * FLOATS_PER_SAMPLE)];
				for (int k = 0; k < n * FLOATS_PER_SAMPLE; k++) g.data[k] = in.readFloat();
				g.count = n;
				return g;
			} finally {
				in.close();
			}
		} catch (IOException e) {
			return null;
		}
	}
}
