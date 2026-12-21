/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.HashMap;
import java.util.Map;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

import net.mypapit.rempit.scenery.Scenery;

/**
 * Swaps the environment textures (sky faces, hills ring, skyline ring, ground) and supplies
 * fog values for the active {@link Scenery}. The meshes stay the same: only the textures on
 * their shared materials change, so switching is cheap apart from rebuilding the pre-bloomed sky.
 * Theme textures are loaded on first use and kept, so going back and forth costs nothing.
 */
public final class SceneryManager {
	private static final Map<String, LegacyMaterial> skyMaterials = new HashMap<String, LegacyMaterial>();
	private static final Map<String, Texture> originalSky = new HashMap<String, Texture>();
	private static LegacyMaterial hillsMaterial;
	private static LegacyMaterial skylineMaterial;
	private static LegacyMaterial groundMaterial;
	private static LegacyMaterial trackMaterial;
	private static Texture originalTrack;
	private static Texture originalHills;
	private static Texture originalSkyline;
	private static Texture windowLights;
	private static Texture originalGround;
	private static Scenery current = Scenery.STREET;
	private static boolean initialized = false;

	private SceneryManager() {
	}

	/** Call after SkyBox, BackgroundObjs and Tile have loaded their resources. */
	public static void initResource() {
		skyMaterials.clear();
		originalSky.clear();
		for (LegacyMaterial m : SkyBox.getSkyMaterials()) {
			if (m == null || m.name == null) continue;
			skyMaterials.put(m.name, m);
			originalSky.put(m.name, m.diffuseTexture);
		}
		hillsMaterial = BackgroundObjs.getHillsMaterial();
		skylineMaterial = BackgroundObjs.getSkylineMaterial();
		groundMaterial = Tile.getGroundMaterial();
		trackMaterial = Track.getTrackMaterial();
		originalTrack = trackMaterial != null ? trackMaterial.diffuseTexture : null;
		originalHills = hillsMaterial != null ? hillsMaterial.diffuseTexture : null;
		originalSkyline = skylineMaterial != null ? skylineMaterial.diffuseTexture : null;
		originalGround = groundMaterial != null ? groundMaterial.diffuseTexture : null;
		current = Scenery.STREET;
		initialized = true;
	}

	public static void disposeResource() {
		skyMaterials.clear();
		originalSky.clear();
		hillsMaterial = skylineMaterial = groundMaterial = trackMaterial = null;
		windowLights = null;
		originalTrack = null;
		originalHills = originalSkyline = originalGround = null;
		current = Scenery.STREET;
		initialized = false;
	}

	public static Scenery current() {
		return current;
	}

	/** Puts the textures of {@code scenery} on the environment materials. No-op if already active. */
	public static void apply(Scenery scenery) {
		if (!initialized || scenery == null || scenery == current) return;
		long t0 = System.currentTimeMillis();
		for (Map.Entry<String, LegacyMaterial> e : skyMaterials.entrySet()) {
			String path = scenery.skyFacePath(e.getKey());
			e.getValue().diffuseTexture = path == null ? originalSky.get(e.getKey()) : load(path);
		}
		if (hillsMaterial != null) {
			hillsMaterial.diffuseTexture = scenery.hillsTexture() == null ? originalHills : load(scenery.hillsTexture());
		}
		if (skylineMaterial != null) {
			skylineMaterial.diffuseTexture = scenery.skylineTexture() == null ? originalSkyline : load(scenery.skylineTexture());
		}
		if (groundMaterial != null) {
			groundMaterial.diffuseTexture = scenery.groundTexture == null ? originalGround : load(scenery.groundTexture);
		}
		if (trackMaterial != null) {
			trackMaterial.diffuseTexture = scenery.trackTexture() == null ? originalTrack : load(scenery.trackTexture());
		}
		windowLights = null;
		current = scenery;
		SkyBox.rebuildPreBloom();
		Gdx.app.log("REMPIT_SCENERY", "applied " + scenery.name() + " in " + (System.currentTimeMillis() - t0) + " ms");
	}

	private static Texture load(String path) {
		Texture t = ObjLoaderEx.loadSharedTexture(Gdx.files.internal(path));
		StaticModelTextureFilterConfigManager.add(t);
		return t;
	}

	/** Only night rides need a second texture for the skyline. ObjLoaderEx owns its lifetime. */
	static void bindWindowLights(ShaderProgram shader) {
		if (windowLights == null) {
			windowLights = ObjLoaderEx.loadSharedTexture(Gdx.files.internal(current.skylineLights()));
			// Keep distant floors stable even when the model filter setting is Nearest.
			windowLights.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
		}
		windowLights.bind(1);
		shader.setUniformi("uWindowLights", 1);
	}

	/** Sets fog and lamp colour for the active scenery. */
	public static void setFogUniforms(ShaderProgram shader, boolean night) {
		Scenery s = current;
		// Cool LED lamps along the flyover, warm sodium lamps in the old town.
		if (s == Scenery.FLYOVER_KL) shader.setUniformf("uLampTint", .78f, .91f, 1f);
		else if (s == Scenery.STREET) shader.setUniformf("uLampTint", 1f, .68f, .32f);
		else shader.setUniformf("uLampTint", 0f, 0f, 0f);
		if (night) {
			shader.setUniformf("uFogColor", s.nightFogR, s.nightFogG, s.nightFogB);
			shader.setUniformf("uFogDensity", s.nightFogDensity);
		} else {
			shader.setUniformf("uFogColor", s.dayFogR, s.dayFogG, s.dayFogB);
			shader.setUniformf("uFogDensity", s.dayFogDensity);
		}
	}
}
