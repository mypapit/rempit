/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.TextureData;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import net.mypapit.rempit.scenery.Scenery;

public class SkyBox {
	private static LegacyModel model;
	private static IMeshContext modelMeshContext;
	private static LegacyModel modelPreBloomed;
	private static IMeshContext modelPreBloomedMeshContext;
	private static Color bloomColor;
	private static final Matrix4 scaleMatrix = new Matrix4();

	public static void initResource() {
		ObjLoaderEx objLoader = new ObjLoaderEx();
		model = objLoader.loadObj(Gdx.files.internal("data/skybox.obj"), true);
		modelPreBloomed = objLoader.loadObj(Gdx.files.internal("data/skybox.obj"), true);

		scaleMatrix.idt().scale(1f, 1f, 1f);
		bloomColor = new Color(0.3f, 0.3f, 1f, 1f);

		preBloomModel();

		StaticModelTextureFilterConfigManager.add(model);
		StaticModelTextureFilterConfigManager.add(modelPreBloomed);

		modelMeshContext = MeshOptimized.globalStaticMesh.add(model);
		modelPreBloomedMeshContext = MeshOptimized.globalStaticMesh.add(modelPreBloomed);
	}

	public static void disposeResource() {
		if (modelPreBloomed != null) {
			for (LegacySubMesh sm : modelPreBloomed.getSubMeshes()) {
				if (sm.material != null && sm.material.diffuseTexture != null) {
					sm.material.diffuseTexture.dispose();
					sm.material.diffuseTexture = null;
				}
			}
			modelPreBloomed = null;
		}
		model = null;
		modelMeshContext = null;
		modelPreBloomedMeshContext = null;
	}

	public void resume() {
		if (model == null || modelPreBloomed == null) return;
		StaticModelTextureFilterConfigManager.remove(model);
		StaticModelTextureFilterConfigManager.remove(modelPreBloomed);
		preBloomModel();
		StaticModelTextureFilterConfigManager.add(model);
		StaticModelTextureFilterConfigManager.add(modelPreBloomed);
	}

	private static void preBloomModel() {
		Color tmpColor = new Color();
		LegacySubMesh[] bloomingMeshes = model.getSubMeshes();
		LegacySubMesh[] bloomedMeshes = modelPreBloomed.getSubMeshes();
		for (int k = 0; k < bloomedMeshes.length; ++k) {
			LegacyMaterial matBlooming = bloomingMeshes[k].material;
			LegacyMaterial matBloomed = bloomedMeshes[k].material;
			if (matBlooming == null || matBloomed == null || matBlooming.diffuseTexture == null) continue;

			TextureData tdata = matBlooming.diffuseTexture.getTextureData();
			if (!tdata.isPrepared()) tdata.prepare();
			Pixmap m = tdata.consumePixmap();
			int w = m.getWidth();
			int h = m.getHeight();
			Pixmap m2 = new Pixmap(w, h, m.getFormat());
			for (int y = 0; y < h; ++y) {
				for (int x = 0; x < w; ++x) {
					Color.rgba8888ToColor(tmpColor, m.getPixel(x, y));
					tmpColor.r = Math.min(1f, tmpColor.r + bloomColor.r);
					tmpColor.g = Math.min(1f, tmpColor.g + bloomColor.g);
					tmpColor.b = Math.min(1f, tmpColor.b + bloomColor.b);
					m2.drawPixel(x, y, Color.rgba8888(tmpColor));
				}
			}
			if (tdata.disposePixmap()) m.dispose();
			if (matBloomed.diffuseTexture != null && matBloomed.diffuseTexture != matBlooming.diffuseTexture) {
				matBloomed.diffuseTexture.dispose();
			}
			Texture newTex = new Texture(m2, false);
			// This generated face has no mip chain. A mipmap min filter samples black on GLES.
			Texture.TextureFilter filter = matBlooming.diffuseTexture.getMagFilter();
			newTex.setFilter(filter, filter);
			newTex.setWrap(matBlooming.diffuseTexture.getUWrap(), matBlooming.diffuseTexture.getVWrap());
			matBloomed.diffuseTexture = newTex;
			m2.dispose();
		}
	}

	/** Materials of the sky faces, named after skybox.mtl (Front, Back, Left, Right, Top). */
	public static LegacyMaterial[] getSkyMaterials() {
		if (model == null) return new LegacyMaterial[0];
		LegacySubMesh[] meshes = model.getSubMeshes();
		LegacyMaterial[] mats = new LegacyMaterial[meshes.length];
		for (int i = 0; i < meshes.length; ++i) mats[i] = meshes[i].material;
		return mats;
	}

	/** Rebuilds the pre-bloomed sky (used when bloom is off) from the current sky textures. */
	public static void rebuildPreBloom() {
		if (model == null || modelPreBloomed == null) return;
		StaticModelTextureFilterConfigManager.remove(modelPreBloomed);
		preBloomModel();
		StaticModelTextureFilterConfigManager.add(model);
		StaticModelTextureFilterConfigManager.add(modelPreBloomed);
	}

	public Color getSkyBloomColor() {
		return bloomColor;
	}

	private final Matrix4 tmpMat = new Matrix4();
	private final Vector3 sunView = new Vector3();

	/** Same direction used by gen_scenery.py for the Pesisir sky faces. */
	public Vector3 sunDirectionView(Camera camera) {
		return sunView.set(.55f, .17f, .83f).nor().rot(camera.view);
	}

	public void render(ShaderProgram shader, Camera camera, boolean bloomEnabled) {
		tmpMat.set(camera.combined);
		tmpMat.translate(camera.position.x, camera.position.y, camera.position.z);
		tmpMat.mul(scaleMatrix);
		shader.setUniformMatrix("modelviewproj", tmpMat);
		tmpMat.set(camera.view);
		tmpMat.translate(camera.position.x, camera.position.y, camera.position.z);
		tmpMat.mul(scaleMatrix);
		shader.setUniformMatrix("modelview", tmpMat);
		boolean sunset = SceneryManager.current() == Scenery.PESISIR && ConfigHelper.getRideTime() == ConfigHelper.RideTime.DAY;
		shader.setUniformf("uSunView", sunset ? sunDirectionView(camera) : Vector3.Zero);
		shader.setUniformi("uEmissiveMode", 4);
		if (bloomEnabled)
			modelMeshContext.render(shader);
		else
			modelPreBloomedMeshContext.render(shader);
	}

	public void dispose() {
	}
}
