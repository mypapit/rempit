/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

import games.rednblack.miniaudio.MASound;
import net.mypapit.rempit.audio.RempitAudioEngine;

public class BackgroundObjs {
	private static IMeshContext hillsModelMeshContext;
	private static IMeshContext buildingsModelMeshContext;
	private static IMeshContext airplaneModelMeshContext;
	private static LegacyMaterial hillsMaterial;
	private static LegacyMaterial skylineMaterial;
	private static final Matrix4 hillsScale = new Matrix4();
	private static final Matrix4 buildingsScale = new Matrix4();
	private static final Matrix4 airplaneScale = new Matrix4();

	public static void initResource() {
		ObjLoaderEx objLoader = new ObjLoaderEx();
		LegacyModel hillsModel = objLoader.loadObj(Gdx.files.internal("data/hills.obj"), true);
		StaticModelTextureFilterConfigManager.add(hillsModel);
		hillsMaterial = hillsModel.getSubMeshes()[0].material;
		hillsModelMeshContext = MeshOptimized.globalStaticMesh.add(hillsModel);
		// The painted backdrop surrounds the world-anchored meshes. Keep both rings
		// inside the 1500-unit far plane, at their original angular proportions.
		hillsScale.idt().scale(110, 44, 110);

		LegacyModel buildingsModel = objLoader.loadObj(Gdx.files.internal("data/buildings.obj"), true);
		StaticModelTextureFilterConfigManager.add(buildingsModel);
		skylineMaterial = buildingsModel.getSubMeshes()[0].material;
		buildingsModelMeshContext = MeshOptimized.globalStaticMesh.add(buildingsModel);
		buildingsScale.idt().scale(94, 26, 94);

		LegacyModel airplaneModel = objLoader.loadObj(Gdx.files.internal("data/airplane.obj"), true);
		StaticModelTextureFilterConfigManager.add(airplaneModel);
		airplaneModelMeshContext = MeshOptimized.globalStaticMesh.add(airplaneModel);
		airplaneScale.idt().scale(0.4f, 0.4f, 0.4f);
	}

	public static LegacyMaterial getHillsMaterial() {
		return hillsMaterial;
	}

	public static LegacyMaterial getSkylineMaterial() {
		return skylineMaterial;
	}

	public static void disposeResource() {
		hillsMaterial = null;
		skylineMaterial = null;
		hillsModelMeshContext = null;
		buildingsModelMeshContext = null;
		airplaneModelMeshContext = null;
	}

	public class UpdateState {
		public Matrix4 airplanePos = new Matrix4();
		public boolean airplaneShowing = false;
		public float airplaneTotalTrans = 0;
		public float airplaneRestRemains = 0;

		public void copyTo(UpdateState s) {
			s.airplanePos.set(airplanePos);
			s.airplaneShowing = airplaneShowing;
			s.airplaneTotalTrans = airplaneTotalTrans;
			s.airplaneRestRemains = airplaneRestRemains;
		}
	}

	public UpdateState statePersist = new UpdateState();
	public UpdateState stateTmp = new UpdateState();
	public UpdateState state = statePersist;

	private final java.util.Random flyby = new java.util.Random(228309);

	public BackgroundObjs() {
		state.airplaneShowing = false;
		state.airplaneRestRemains = getAirplaneRestSpan();
	}

	private final Matrix4 tmpMat = new Matrix4();
	private final Vector3 tmpPlanePos = new Vector3();
	private RempitAudioEngine audioEngine;
	private MASound airplaneSound;

	public void initAudio(RempitAudioEngine audioEngine) {
		if (audioEngine == null || !audioEngine.isInitialized()) return;
		this.audioEngine = audioEngine;
		airplaneSound = audioEngine.createWorldSound("data/airplanePassSound.wav", true, 12f, 140f, 1.2f);
		if (airplaneSound != null) {
			airplaneSound.setVolume(0.70f);
		}
	}

	public MASound getAirplaneSound() {
		return airplaneSound;
	}

	public void updateAudio(Camera camera, boolean active) {
		if (airplaneSound == null || camera == null) return;
		if (!active || !state.airplaneShowing) {
			if (airplaneSound.isPlaying()) airplaneSound.stop();
			return;
		}
		state.airplanePos.getTranslation(tmpPlanePos);
		airplaneSound.setPosition(
				camera.position.x + tmpPlanePos.x,
				camera.position.y + tmpPlanePos.y,
				camera.position.z + tmpPlanePos.z);
		if (!airplaneSound.isPlaying()) {
			airplaneSound.setVolume(0.70f);
			airplaneSound.play();
		}
	}

	public void render(ShaderProgram shader, Camera camera) {
		tmpMat.set(camera.combined);
		tmpMat.translate(camera.position.x, 0, camera.position.z);
		tmpMat.mul(hillsScale);
		shader.setUniformMatrix("modelviewproj", tmpMat);
		tmpMat.set(camera.view);
		tmpMat.translate(camera.position.x, 0, camera.position.z);
		tmpMat.mul(hillsScale);
		shader.setUniformMatrix("modelview", tmpMat);
		shader.setUniformi("uEmissiveMode", 0);
		hillsModelMeshContext.render(shader);

		tmpMat.set(camera.combined);
		tmpMat.translate(camera.position.x, 0, camera.position.z);
		tmpMat.mul(buildingsScale);
		shader.setUniformMatrix("modelviewproj", tmpMat);
		tmpMat.set(camera.view);
		tmpMat.translate(camera.position.x, 0, camera.position.z);
		tmpMat.mul(buildingsScale);
		shader.setUniformMatrix("modelview", tmpMat);
		shader.setUniformi("uEmissiveMode", 5);
		boolean night = ConfigHelper.getRideTime() == ConfigHelper.RideTime.NIGHT;
		if (night) SceneryManager.bindWindowLights(shader);
		buildingsModelMeshContext.render(shader);
		if (night) shader.setUniformi("uWindowLights", 0);

		if (state.airplaneShowing) {
			tmpMat.set(camera.combined);
			tmpMat.translate(camera.position.x, camera.position.y, camera.position.z);
			tmpMat.mul(state.airplanePos);
			tmpMat.mul(airplaneScale);
			shader.setUniformMatrix("modelviewproj", tmpMat);
			tmpMat.set(camera.view);
			tmpMat.translate(camera.position.x, camera.position.y, camera.position.z);
			tmpMat.mul(state.airplanePos);
			tmpMat.mul(airplaneScale);
			shader.setUniformMatrix("modelview", tmpMat);
			shader.setUniformi("uEmissiveMode", 8);
			airplaneModelMeshContext.render(shader);
		}
	}

	private float getAirplaneRestSpan() {
		return 15 + flyby.nextFloat() * 15;
	}

	public void setPersist(boolean b) {
		if (b) {
			if (state != statePersist) {
				state = statePersist;
			}
		} else {
			// Always restart from the last fixed step. Above 60 fps some frames have no fixed
			// step, and advancing the previous preview again would overshoot.
			statePersist.copyTo(stateTmp);
			state = stateTmp;
		}
	}

	public void update(float delta) {
		if (ConfigHelper.isReducedMotion()) return;
		if (state.airplaneShowing) {
			float trans = delta * 3;
			state.airplanePos.translate(0, 0, trans);
			state.airplaneTotalTrans += trans;
			if (state == statePersist &&
				state.airplaneTotalTrans > 100) {
				state.airplaneShowing = false;
				state.airplaneRestRemains = getAirplaneRestSpan();
			}
		} else {
			if (state != statePersist ||
				state.airplaneRestRemains > 0) {
				state.airplaneRestRemains -= delta;
			} else {
				state.airplaneShowing = true;
				state.airplaneTotalTrans = 0;
				state.airplanePos.idt();
				state.airplanePos.rotate(0, 1, 0, (float) (360 * flyby.nextFloat()));
				state.airplanePos.translate(
						(float) (30 + flyby.nextFloat() * 20) * (flyby.nextFloat() > 0.5 ? 1 : -1),
						(float) (10 + flyby.nextFloat() * 4),
						-50);
			}
		}
	}

	public void dispose() {
		if (audioEngine != null && airplaneSound != null) {
			audioEngine.disposeSound(airplaneSound);
			airplaneSound = null;
			audioEngine = null;
		}
	}
}
