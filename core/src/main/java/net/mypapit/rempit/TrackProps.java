/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

import net.mypapit.rempit.scenery.Scenery;

/**
 * Cosmetic props beside the road for each {@link Scenery}: palms and fishing boats for
 * Jambatan Pesisir, a flyover deck and neon signboards for Flyover KL. They are placed on
 * the same decorated segments as the street lamps and drawn with the same skeleton
 * instancing, so a whole batch of one prop is one draw call. Props have no physics.
 *
 * Models come from tools/scenery/gen_props.py. Model space matches data/lamp.obj:
 * +y up, road along z, +x toward the road, scaled by 5.
 */
public final class TrackProps {
	private static final int COPIES = 8;
	private static final float MODEL_SCALE = 5f;

	private static final class Prop {
		final IMeshContext mesh;
		final int emissiveMode;
		final Matrix4[] mats = new Matrix4[COPIES];
		final float[] flat = new float[COPIES * 16];
		int n;

		Prop(IMeshContext mesh, int emissiveMode) {
			this.mesh = mesh;
			this.emissiveMode = emissiveMode;
			for (int i = 0; i < COPIES; ++i) mats[i] = new Matrix4();
		}
	}

	private static final float[] signOffsets = new float[COPIES * 2];
	private static int adPhase;
	private static Prop palm, boat, flyover, sign;
	private static final Matrix4 scaleMat = new Matrix4();

	private static ShaderProgram shader;
	private static Camera camera;
	private static Scenery scenery = Scenery.STREET;

	private static final Matrix4 tmpMat = new Matrix4();
	private static final Vector3 tmpVec = new Vector3();

	private TrackProps() {
	}

	public static void initResource() {
		scaleMat.idt().scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
		Pixmap oneBone = new Pixmap(1, 1, Pixmap.Format.RGB888);
		oneBone.setColor(0f, 0f, 0f, 1f);
		oneBone.fill();
		try {
			palm = load("data/scenery/prop_palm.obj", 0, oneBone);
			boat = load("data/scenery/prop_boat.obj", 0, oneBone);
			flyover = load("data/scenery/prop_flyover.obj", 0, oneBone);
			sign = load("data/scenery/prop_sign.obj", 6, oneBone);
		} finally {
			oneBone.dispose();
		}
	}

	private static Prop load(String path, int emissiveMode, Pixmap skeleton) {
		LegacyModel model = new ObjLoaderEx().loadObj(Gdx.files.internal(path), true);
		new ObjLoaderSkeletonPatcher().patch(model, skeleton);
		StaticModelTextureFilterConfigManager.add(model);
		return new Prop(MeshOptimized.globalStaticMesh.add(model, COPIES), emissiveMode);
	}

	public static void disposeResource() {
		palm = boat = flyover = sign = null;
		shader = null;
		camera = null;
	}

	/** Starts a track render pass. Props follow the scenery that is active right now. */
	static void begin(ShaderProgram s, Camera c) {
		shader = s;
		camera = c;
		scenery = SceneryManager.current();
		adPhase = (int) (com.badlogic.gdx.utils.TimeUtils.millis() / 6000L) & 3;
	}

	/** Flushes every partly filled batch. Call once at the end of a track render pass. */
	static void end() {
		flush(palm);
		flush(boat);
		flush(flyover);
		flush(sign);
		shader = null;
		camera = null;
	}

	/**
	 * Places this scenery's props on one decorated segment. {@code segMat} is the segment
	 * frame: track scale, then translate to the segment centre, then rotate by {@code or}.
	 */
	static void decorate(Matrix4 segMat, float or, int segIndex) {
		if (shader == null || palm == null) return;
		int h = hash(segIndex);
		switch (scenery) {
		case PESISIR:
			// A palm on each side, nudged along the road so they do not line up like lamps.
			place(palm, segMat, -1.45f, jitter(h, 0) * 0.35f, or + jitter(h, 1) * 35f);
			place(palm, segMat, 1.45f, jitter(h, 2) * 0.35f, or + 180f + jitter(h, 3) * 35f);
			if ((h & 3) == 0) {
				float side = (h & 4) == 0 ? -1f : 1f;
				place(boat, segMat, side * (2.6f + 1.2f * Math.abs(jitter(h, 4))), jitter(h, 5) * 0.5f,
						or + 90f + jitter(h, 6) * 70f);
			}
			break;
		case FLYOVER_KL:
			// An elevated deck that follows the road on the left, and signboards on the right.
			place(flyover, segMat, -2.3f, 0f, or);
			if ((segIndex & 1) == 0) {
				// One board every two segments. Keep the artwork tied to the road as batches change.
				int tile = (segIndex / 2 + adPhase) & 3;
				signOffsets[2 * sign.n] = (tile & 1) * 0.5f;
				signOffsets[2 * sign.n + 1] = (tile >> 1) * 0.25f;
				place(sign, segMat, 1.55f, jitter(h, 7) * 0.3f, or + 180f - 30f);
			}
			break;
		case STREET:
		default:
			break;
		}
	}

	private static void place(Prop p, Matrix4 segMat, float lateral, float along, float yaw) {
		tmpMat.set(segMat).translate(lateral, 0, along);
		tmpVec.set(0, 0, 0).mul(tmpMat);
		Matrix4 m = p.mats[p.n];
		m.idt();
		m.trn(tmpVec);
		m.rotate(0, 1, 0, yaw);
		m.mul(scaleMat);
		if (++p.n >= COPIES) flush(p);
	}

	private static void flush(Prop p) {
		if (p == null || p.n == 0 || shader == null) return;
		shader.setUniformMatrix("modelviewproj", camera.combined);
		shader.setUniformMatrix("modelview", camera.view);
		for (int i = 0; i < p.n; ++i) System.arraycopy(p.mats[i].val, 0, p.flat, i * 16, 16);
		shader.setUniformi("uEmissiveMode", p.emissiveMode);
		shader.setUniformMatrix4fv("skeletonmat", p.flat, 0, p.n * 16);
		if (p == sign) shader.setUniform2fv("uSignOffset[0]", signOffsets, 0, p.n * 2);
		p.mesh.render(shader, p.n);
		p.n = 0;
	}

	static int hash(int i) {
		int h = i * 0x9E3779B1;
		h ^= h >>> 15;
		h *= 0x85EBCA77;
		h ^= h >>> 13;
		return h & 0x7FFFFFFF;
	}

	/** Deterministic value in [-1, 1] for a segment hash and a slot. */
	static float jitter(int h, int slot) {
		return ((hash(h + slot * 7919) & 0xFFFF) / 32767.5f) - 1f;
	}
}
