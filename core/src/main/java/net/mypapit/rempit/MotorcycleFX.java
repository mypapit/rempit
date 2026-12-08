/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g3d.decals.CameraGroupStrategy;
import com.badlogic.gdx.graphics.g3d.decals.Decal;
import com.badlogic.gdx.graphics.g3d.decals.DecalBatch;
import com.badlogic.gdx.math.Vector3;

public class MotorcycleFX {
	private static TextureRegion smokeTex;
	private static TextureRegion sparkTex;
	private static TextureRegion backfireTex;

	public static void initResource() {
		smokeTex = new TextureRegion(new Texture(Gdx.files.internal("data/smoke.png"), false));
		if (ConfigHelper.turnOnModelTextureLinearFilter())
			smokeTex.getTexture().setFilter(TextureFilter.Linear, TextureFilter.Linear);
		else
			smokeTex.getTexture().setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
		StaticModelTextureFilterConfigManager.add(smokeTex.getTexture());

		sparkTex = new TextureRegion(new Texture(Gdx.files.internal("data/spark.png"), false));
		if (ConfigHelper.turnOnModelTextureLinearFilter())
			sparkTex.getTexture().setFilter(TextureFilter.Linear, TextureFilter.Linear);
		else
			sparkTex.getTexture().setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
		StaticModelTextureFilterConfigManager.add(sparkTex.getTexture());

		backfireTex = new TextureRegion(new Texture(Gdx.files.internal("data/backfire.png"), false));
		if (ConfigHelper.turnOnModelTextureLinearFilter())
			backfireTex.getTexture().setFilter(TextureFilter.Linear, TextureFilter.Linear);
		else
			backfireTex.getTexture().setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
		StaticModelTextureFilterConfigManager.add(backfireTex.getTexture());
	}

	public static void disposeResource() {
		if (smokeTex != null) {
			smokeTex.getTexture().dispose();
			smokeTex = null;
		}
		if (sparkTex != null) {
			sparkTex.getTexture().dispose();
			sparkTex = null;
		}
		if (backfireTex != null) {
			backfireTex.getTexture().dispose();
			backfireTex = null;
		}
	}

	public interface DynamicFXPosition {
		public void getPosition(Vector3 vec);
	}

	private Camera camera;
	private DecalBatch decalBatch;
	private final Set<DecalInst> decals = new LinkedHashSet<DecalInst>();

	private static class DecalInst {
		public Decal decal;
		public float duration;
		public float fadeOutTime;
		public boolean rendered = false;
		public Vector3 up;
		public DynamicFXPosition dFXPos;
		/** Optional drift (m/s), growth (size/s) and tint alpha for exhaust wisps. */
		public Vector3 velocity;
		public float growth;
		public float baseAlpha = 1f;
		public float r = 1f, g = 1f, b = 1f;
	}

	/**
	 * Exhaust wisp look per bike. The two-stroke Kapcai puffs thick blue-white smoke all the
	 * time; the four-strokes only show light vapour under hard throttle.
	 */
	public static final class ExhaustProfile {
		public final float ratePerSecond;
		public final float idleRatePerSecond;
		public final float size;
		public final float life;
		public final float alpha;
		public final float r, g, b;
		public final float rise;
		public final float growth;

		ExhaustProfile(float ratePerSecond, float idleRatePerSecond, float size, float life, float alpha,
				float r, float g, float b, float rise, float growth) {
			this.ratePerSecond = ratePerSecond;
			this.idleRatePerSecond = idleRatePerSecond;
			this.size = size;
			this.life = life;
			this.alpha = alpha;
			this.r = r;
			this.g = g;
			this.b = b;
			this.rise = rise;
			this.growth = growth;
		}
	}

	public static ExhaustProfile exhaustProfileFor(ConfigHelper.BikeClass bike) {
		switch (bike) {
		case KAPCAI_125:
			return new ExhaustProfile(22f, 4f, 0.85f, 1.5f, 0.55f, 0.80f, 0.87f, 1.00f, 0.7f, 1.3f);
		case SPORT_250:
			return new ExhaustProfile(8f, 0f, 0.6f, 0.8f, 0.30f, 0.85f, 0.85f, 0.88f, 0.5f, 0.9f);
		case SUPERBIKE_1000:
		default:
			return new ExhaustProfile(4f, 0f, 0.55f, 0.6f, 0.22f, 0.70f, 0.70f, 0.74f, 0.4f, 0.8f);
		}
	}

	public void init(Camera camera) {
		this.camera = camera;
		this.decalBatch = new DecalBatch(new CameraGroupStrategy(camera));
	}

	private final Vector3 tmpVec = new Vector3();

	private void addDecal(TextureRegion tex, float size, float duration, float fadeOutTime, float px, float py, float pz, DynamicFXPosition dFXPos) {
		size *= 0.5f + (float) Math.random();
		DecalInst inst = new DecalInst();
		inst.decal = Decal.newDecal(size, size, tex, true);
		if (dFXPos == null)
			inst.decal.setPosition(px, py, pz);
		else {
			dFXPos.getPosition(tmpVec);
			inst.decal.setPosition(tmpVec.x, tmpVec.y, tmpVec.z);
		}
		inst.duration = duration;
		inst.fadeOutTime = fadeOutTime;
		inst.up = new Vector3();
		inst.up.set(0, 1, 0).rotate((float) Math.random() * 360, 0, 0, 1);
		inst.dFXPos = dFXPos;
		decals.add(inst);
		lastAdded = inst;
	}

	private DecalInst lastAdded;

	/** Exhaust wisp that drifts up and grows while fading, tinted per bike profile. */
	public void addExhaust(ExhaustProfile p, float sizeScale, float px, float py, float pz, float vx, float vz) {
		addDecal(smokeTex, p.size * sizeScale, p.life, p.life * 0.8f, px, py, pz, null);
		DecalInst inst = lastAdded;
		inst.velocity = new Vector3(vx, p.rise, vz);
		inst.growth = p.growth;
		inst.baseAlpha = p.alpha;
		inst.r = p.r;
		inst.g = p.g;
		inst.b = p.b;
		inst.decal.setColor(p.r, p.g, p.b, p.alpha);
	}

	public void addSmoke(float size, float px, float py, float pz) {
		addDecal(smokeTex, size, 1, 0.5f, px, py, pz, null);
	}

	public void addSpark(float size, float px, float py, float pz) {
		addDecal(sparkTex, size, 1, 1, px, py, pz, null);
	}

	public void addBackfire(float size, DynamicFXPosition dFXPos) {
		addDecal(backfireTex, size, -1, -1, 0, 0, 0, dFXPos);
	}

	private final ArrayList<DecalInst> removingDecalInst = new ArrayList<DecalInst>();

	public void update(float delta) {
		if (decals.isEmpty()) return;
		for (DecalInst inst : decals) {
			if (inst.duration >= 0) {
				inst.duration -= delta;
				if (inst.duration <= 0) removingDecalInst.add(inst);
				if (inst.velocity != null) {
					inst.decal.translate(inst.velocity.x * delta, inst.velocity.y * delta, inst.velocity.z * delta);
					float grow = 1f + inst.growth * delta;
					inst.decal.setDimensions(inst.decal.getWidth() * grow, inst.decal.getHeight() * grow);
				}
				if (inst.fadeOutTime > 0 &&
					inst.duration < inst.fadeOutTime)
					inst.decal.setColor(inst.r, inst.g, inst.b, inst.baseAlpha * inst.duration / inst.fadeOutTime);
			} else {
				if (inst.rendered) removingDecalInst.add(inst);
			}
		}
		decals.removeAll(removingDecalInst);
		removingDecalInst.clear();
	}

	private final Vector3 tmpVec2 = new Vector3();

	public void render() {
		if (decals.isEmpty() || decalBatch == null) return;
		for (DecalInst inst : decals) {
			inst.decal.lookAt(camera.position, inst.up);
			inst.rendered = true;
			if (inst.dFXPos != null) {
				inst.dFXPos.getPosition(tmpVec2);
				inst.decal.setPosition(tmpVec2.x, tmpVec2.y, tmpVec2.z);
			}
			decalBatch.add(inst.decal);
		}
		decalBatch.flush();
	}

	public void clear() {
		decals.clear();
	}

	public void dispose() {
		if (decalBatch != null) {
			decalBatch.dispose();
			decalBatch = null;
		}
	}
}
