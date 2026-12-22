/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture.TextureWrap;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;

public class Tile {
	private static LegacyModel model;
	private static InstancingModel modelI;
	private static float tileLen;
	private static float height;
	private static int duplicate;

	public static void initResource() {
		ObjLoaderEx objLoader = new ObjLoaderEx();
		model = objLoader.loadObj(Gdx.files.internal("data/tile.obj"), true);
		Pixmap modelSkeletonMapping = new Pixmap(Gdx.files.internal("data/tile.skeleton.png"));
		new ObjLoaderSkeletonPatcher().patch(model, modelSkeletonMapping);
		modelSkeletonMapping.dispose();
		StaticModelTextureFilterConfigManager.add(model);
		for (LegacySubMesh subMesh : model.getSubMeshes()) {
			if (subMesh.material != null) {
				subMesh.material.setTextureWrap(TextureWrap.Repeat, TextureWrap.Repeat);
			}
		}
		modelI = new InstancingModel(model, 12);

		tileLen = 1000;
		height = -1;
		duplicate = 1;
	}

	public static LegacyMaterial getGroundMaterial() {
		if (model == null || model.getSubMeshes().length == 0) return null;
		return model.getSubMeshes()[0].material;
	}

	public static void disposeResource() {
		if (modelI != null) {
			modelI.dispose();
			modelI = null;
		}
		model = null;
	}

	private final com.badlogic.gdx.math.Vector3 reflection = new com.badlogic.gdx.math.Vector3();
	private final Matrix4[] modelISkeMats;
	private final float[] modelISkeMatsFlat;

	public Tile() {
		modelISkeMats = new Matrix4[modelI.copies];
		for (int i = 0; i < modelISkeMats.length; ++i) modelISkeMats[i] = new Matrix4();
		modelISkeMatsFlat = new float[modelI.copies * 16];
	}

	private void renderModelI(ShaderProgram shader, Camera camera, int nInst) {
		shader.setUniformMatrix("modelviewproj", camera.combined);
		shader.setUniformMatrix("modelview", camera.view);
		for (int i = 0; i < nInst; ++i) {
			System.arraycopy(modelISkeMats[i].val, 0, modelISkeMatsFlat, i * 16, 16);
		}
		shader.setUniformMatrix4fv("skeletonmat", modelISkeMatsFlat, 0, nInst * 16);
		modelI.render(shader, nInst);
	}

	public void render(ShaderProgram shader, Camera camera) {
		if (SceneryManager.current() == net.mypapit.rempit.scenery.Scenery.PESISIR
				&& ConfigHelper.getRideTime() == ConfigHelper.RideTime.DAY) {
			shader.setUniformi("uEmissiveMode", 9);
			shader.setUniformf("uSunView", reflection.set(.55f,-.17f,.83f).nor().rot(camera.view));
		}
		int startX = (int) Math.round(camera.position.x / tileLen);
		int startZ = (int) Math.round(camera.position.z / tileLen);

		int nInst = 0;
		for (int x = startX - duplicate; x <= startX + duplicate; ++x) {
			for (int z = startZ - duplicate; z <= startZ + duplicate; ++z) {
				Matrix4 skeMat = modelISkeMats[nInst];
				skeMat.idt();
				skeMat.trn(x * tileLen, height, z * tileLen);
				if (++nInst >= modelI.copies) {
					renderModelI(shader, camera, nInst);
					nInst = 0;
				}
			}
		}
		if (nInst != 0)
			renderModelI(shader, camera, nInst);
	}

	public void dispose() {
	}
}
