/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.physics;

import java.util.ArrayList;
import java.util.List;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.physics.bullet.collision.ClosestConvexResultCallback;
import com.badlogic.gdx.physics.bullet.collision.btBroadphaseInterface;
import com.badlogic.gdx.physics.bullet.collision.btBvhTriangleMeshShape;
import com.badlogic.gdx.physics.bullet.collision.btCapsuleShapeZ;
import com.badlogic.gdx.physics.bullet.collision.btCollisionConfiguration;
import com.badlogic.gdx.physics.bullet.collision.btCollisionDispatcher;
import com.badlogic.gdx.physics.bullet.collision.btCollisionObject;
import com.badlogic.gdx.physics.bullet.collision.btCollisionWorld;
import com.badlogic.gdx.physics.bullet.collision.btCylinderShape;
import com.badlogic.gdx.physics.bullet.collision.btDbvtBroadphase;
import com.badlogic.gdx.physics.bullet.collision.btDefaultCollisionConfiguration;
import com.badlogic.gdx.physics.bullet.collision.btSphereShape;
import com.badlogic.gdx.physics.bullet.collision.btTriangleMesh;
import com.badlogic.gdx.utils.Disposable;
import net.mypapit.rempit.Track;
import net.mypapit.rempit.track.TrackSegLine;
import net.mypapit.rempit.track.TrackSegLines;
import net.mypapit.rempit.track.TrackSegment;

public class BulletRaceWorld implements Disposable {
	public static final short GROUP_BIKE = 1 << 0;
	public static final short GROUP_RIDER = 1 << 1;
	public static final short GROUP_TRACK_WALL = 1 << 2;
	public static final short GROUP_SCENERY = 1 << 3;

	public static final short MASK_MOVER = (short) (GROUP_TRACK_WALL | GROUP_SCENERY);
	public static final short MASK_STATIC = (short) (GROUP_BIKE | GROUP_RIDER);

	private static final int USER_TRACK_WALL = 1;
	private static final int USER_SCENERY = 2;

	private static final float WALL_MIN_Y = -0.5f;
	private static final float WALL_MAX_Y = 6.0f;
	private static final float WALL_THICKNESS = 1.2f;
	private static final float BIKE_COLLIDER_RADIUS = 0.65f;
	private static final float BIKE_COLLIDER_HEIGHT = 2.6f;
	private static final float BIKE_CENTER_Y = 1.15f;
	private static final float RIDER_COLLIDER_RADIUS = 0.55f;

	public static class SweepHit {
		public float hitFraction;
		public final Vector3 hitPoint = new Vector3();
		public final Vector3 hitNormal = new Vector3();
		public boolean isScenery;
	}

	private final btCollisionConfiguration collisionConfig;
	private final btCollisionDispatcher dispatcher;
	private final btBroadphaseInterface broadphase;
	private final btCollisionWorld collisionWorld;

	private final btTriangleMesh trackTriangleMesh;
	private final btBvhTriangleMeshShape trackWallShape;
	private final btCollisionObject trackWallObject;

	private final btCylinderShape lampShape;
	private final List<btCollisionObject> sceneryObjects = new ArrayList<btCollisionObject>();

	private final btCapsuleShapeZ bikeShape;
	private final btSphereShape riderShape;
	private final btCollisionObject bikeColliderObject;
	private final btCollisionObject riderColliderObject;

	private final Matrix4 tmpFromMat = new Matrix4();
	private final Matrix4 tmpToMat = new Matrix4();
	private final Vector3 tmpFromPos = new Vector3();
	private final Vector3 tmpToPos = new Vector3();
	private final Vector3 tmpNormal = new Vector3();

	private boolean disposed = false;

	public BulletRaceWorld(Track track) {
		collisionConfig = new btDefaultCollisionConfiguration();
		dispatcher = new btCollisionDispatcher(collisionConfig);
		broadphase = new btDbvtBroadphase();
		collisionWorld = new btCollisionWorld(dispatcher, broadphase, collisionConfig);

		trackTriangleMesh = new btTriangleMesh(true, false);
		buildTrackWallMesh(track);
		trackWallShape = new btBvhTriangleMeshShape(trackTriangleMesh, true, true);
		trackWallObject = new btCollisionObject();
		trackWallObject.setCollisionShape(trackWallShape);
		trackWallObject.setUserValue(USER_TRACK_WALL);
		collisionWorld.addCollisionObject(trackWallObject, GROUP_TRACK_WALL, MASK_STATIC);

		lampShape = new btCylinderShape(new Vector3(0.75f, 4.0f, 0.75f));
		buildSceneryLamps(track);

		bikeShape = new btCapsuleShapeZ(BIKE_COLLIDER_RADIUS, BIKE_COLLIDER_HEIGHT);
		riderShape = new btSphereShape(RIDER_COLLIDER_RADIUS);

		bikeColliderObject = new btCollisionObject();
		bikeColliderObject.setCollisionShape(bikeShape);
		bikeColliderObject.setCollisionFlags(
				bikeColliderObject.getCollisionFlags() | btCollisionObject.CollisionFlags.CF_KINEMATIC_OBJECT);
		collisionWorld.addCollisionObject(bikeColliderObject, GROUP_BIKE, MASK_MOVER);

		riderColliderObject = new btCollisionObject();
		riderColliderObject.setCollisionShape(riderShape);
		riderColliderObject.setCollisionFlags(
				riderColliderObject.getCollisionFlags() | btCollisionObject.CollisionFlags.CF_KINEMATIC_OBJECT);
		collisionWorld.addCollisionObject(riderColliderObject, GROUP_RIDER, MASK_MOVER);
	}

	private void buildTrackWallMesh(Track track) {
		List<TrackSegment> segments = track.getTrackSegments();
		if (segments == null || segments.isEmpty()) return;

		for (int i = 0; i < segments.size(); ++i) {
			TrackSegment ts = segments.get(i);
			TrackSegLines tsl = (TrackSegLines) ts.attributes.get("linesS");
			if (tsl == null) continue;
			addBarrierPrism(tsl.l);
			addBarrierPrism(tsl.r);
		}

		TrackSegment startSeg = segments.get(0);
		TrackSegLines startTsl = (TrackSegLines) startSeg.attributes.get("linesS");
		if (startTsl != null) {
			addBarrierPrism(startTsl.h);
		}
	}

	private void addBarrierPrism(TrackSegLine line) {
		float dx = line.x2 - line.x1;
		float dz = line.y2 - line.y1;
		float len2 = dx * dx + dz * dz;
		if (len2 < 1e-6f) return;
		float invLen = (float) (1.0 / Math.sqrt(len2));
		// Inward normal into drivable track matches Track.getTrackCollisionVectorInternal
		float inX = -dz * invLen;
		float inZ = dx * invLen;

		float outX = -inX * WALL_THICKNESS;
		float outZ = -inZ * WALL_THICKNESS;

		Vector3 i1b = new Vector3(line.x1, WALL_MIN_Y, line.y1);
		Vector3 i1t = new Vector3(line.x1, WALL_MAX_Y, line.y1);
		Vector3 i2b = new Vector3(line.x2, WALL_MIN_Y, line.y2);
		Vector3 i2t = new Vector3(line.x2, WALL_MAX_Y, line.y2);

		Vector3 o1b = new Vector3(line.x1 + outX, WALL_MIN_Y, line.y1 + outZ);
		Vector3 o1t = new Vector3(line.x1 + outX, WALL_MAX_Y, line.y1 + outZ);
		Vector3 o2b = new Vector3(line.x2 + outX, WALL_MIN_Y, line.y2 + outZ);
		Vector3 o2t = new Vector3(line.x2 + outX, WALL_MAX_Y, line.y2 + outZ);

		// Inner face (normal points inward along +in)
		addQuad(i1b, i2b, i2t, i1t);
		// Outer face (normal points outward along -in)
		addQuad(o2b, o1b, o1t, o2t);
		// Top cap
		addQuad(i1t, i2t, o2t, o1t);
	}

	private void addQuad(Vector3 a, Vector3 b, Vector3 c, Vector3 d) {
		trackTriangleMesh.addTriangle(a, b, c, false);
		trackTriangleMesh.addTriangle(a, c, d, false);
	}

	private void buildSceneryLamps(Track track) {
		List<TrackSegment> segments = track.getTrackSegments();
		if (segments == null) return;

		Matrix4 scaleMat = track.getTrackScaleMat();
		Vector3 tmp = new Vector3();
		Matrix4 tmpMat = new Matrix4();
		for (int i = 0; i < segments.size(); ++i) {
			TrackSegment ts = segments.get(i);
			float ox = (ts.x1 + ts.x2) * 0.5f;
			float oy = (ts.y1 + ts.y2) * 0.5f;
			tmp.set(ts.y2 - ts.y1, ts.x2 - ts.x1, 0).nor();
			float or = (float) (Math.atan2(tmp.y, tmp.x) * (180 / Math.PI));

			for (float side : new float[] { -1.2f, 1.2f }) {
				tmp.set(0, 0, 0);
				tmpMat.idt().mul(scaleMat).translate(ox, 0, oy).rotate(0, 1, 0, or).translate(side, 0, 0);
				tmp.mul(tmpMat);

				btCollisionObject lampObj = new btCollisionObject();
				lampObj.setCollisionShape(lampShape);
				lampObj.setUserValue(USER_SCENERY);
				tmpMat.idt().trn(tmp.x, 4.0f, tmp.z);
				lampObj.setWorldTransform(tmpMat);
				collisionWorld.addCollisionObject(lampObj, GROUP_SCENERY, MASK_STATIC);
				sceneryObjects.add(lampObj);
			}
		}
	}

	public void updateBikeTransform(Matrix4 bikePose) {
		if (disposed) return;
		tmpToMat.set(bikePose);
		tmpToMat.translate(0f, BIKE_CENTER_Y, 0f);
		bikeColliderObject.setWorldTransform(tmpToMat);
	}

	public void updateRiderTransform(Vector3 riderPos) {
		if (disposed) return;
		tmpToMat.idt().trn(riderPos.x, Math.max(0.85f, riderPos.y), riderPos.z);
		riderColliderObject.setWorldTransform(tmpToMat);
	}

	public boolean sweepBike(Matrix4 fromPose, Matrix4 toPose, SweepHit outHit) {
		if (disposed) return false;
		tmpFromMat.set(fromPose);
		tmpFromMat.translate(0f, BIKE_CENTER_Y, 0f);
		tmpToMat.set(toPose);
		tmpToMat.translate(0f, BIKE_CENTER_Y, 0f);

		tmpFromMat.getTranslation(tmpFromPos);
		tmpToMat.getTranslation(tmpToPos);
		if (tmpFromPos.dst2(tmpToPos) <= 1e-6f) {
			return false;
		}

		ClosestConvexResultCallback cb = new ClosestConvexResultCallback(tmpFromPos, tmpToPos);
		try {
			cb.setCollisionFilterGroup(GROUP_BIKE);
			cb.setCollisionFilterMask(MASK_MOVER);
			collisionWorld.convexSweepTest(bikeShape, tmpFromMat, tmpToMat, cb);
			if (!cb.hasHit()) {
				return false;
			}
			outHit.hitFraction = cb.getClosestHitFraction();
			cb.getHitPointWorld(outHit.hitPoint);
			cb.getHitNormalWorld(tmpNormal);
			tmpNormal.y = 0f;
			if (tmpNormal.len2() < 1e-6f) {
				tmpNormal.set(tmpFromPos).sub(tmpToPos).set(tmpNormal.x, 0f, tmpNormal.z);
			}
			if (tmpNormal.len2() < 1e-6f) {
				tmpNormal.set(0f, 0f, 1f);
			} else {
				tmpNormal.nor();
			}
			outHit.hitNormal.set(tmpNormal);
			btCollisionObject hitObj = cb.getHitCollisionObject();
			outHit.isScenery = hitObj != null && hitObj.getUserValue() == USER_SCENERY;
			return true;
		} finally {
			cb.dispose();
		}
	}

	public boolean sweepRider(Vector3 fromPos, Vector3 toPos, SweepHit outHit) {
		if (disposed) return false;
		tmpFromPos.set(fromPos.x, Math.max(0.85f, fromPos.y), fromPos.z);
		tmpToPos.set(toPos.x, Math.max(0.85f, toPos.y), toPos.z);
		if (tmpFromPos.dst2(tmpToPos) <= 1e-6f) {
			return false;
		}

		tmpFromMat.idt().trn(tmpFromPos);
		tmpToMat.idt().trn(tmpToPos);
		ClosestConvexResultCallback cb = new ClosestConvexResultCallback(tmpFromPos, tmpToPos);
		try {
			cb.setCollisionFilterGroup(GROUP_RIDER);
			cb.setCollisionFilterMask(MASK_MOVER);
			collisionWorld.convexSweepTest(riderShape, tmpFromMat, tmpToMat, cb);
			if (!cb.hasHit()) {
				return false;
			}
			outHit.hitFraction = cb.getClosestHitFraction();
			cb.getHitPointWorld(outHit.hitPoint);
			cb.getHitNormalWorld(tmpNormal);
			tmpNormal.y = 0f;
			if (tmpNormal.len2() < 1e-6f) {
				tmpNormal.set(tmpFromPos).sub(tmpToPos).set(tmpNormal.x, 0f, tmpNormal.z);
			}
			if (tmpNormal.len2() < 1e-6f) {
				tmpNormal.set(0f, 0f, 1f);
			} else {
				tmpNormal.nor();
			}
			outHit.hitNormal.set(tmpNormal);
			btCollisionObject hitObj = cb.getHitCollisionObject();
			outHit.isScenery = hitObj != null && hitObj.getUserValue() == USER_SCENERY;
			return true;
		} finally {
			cb.dispose();
		}
	}

	@Override
	public void dispose() {
		if (disposed) return;
		disposed = true;

		collisionWorld.removeCollisionObject(bikeColliderObject);
		bikeColliderObject.dispose();

		collisionWorld.removeCollisionObject(riderColliderObject);
		riderColliderObject.dispose();

		for (int i = 0; i < sceneryObjects.size(); ++i) {
			btCollisionObject obj = sceneryObjects.get(i);
			collisionWorld.removeCollisionObject(obj);
			obj.dispose();
		}
		sceneryObjects.clear();

		collisionWorld.removeCollisionObject(trackWallObject);
		trackWallObject.dispose();

		collisionWorld.dispose();
		dispatcher.dispose();
		broadphase.dispose();
		collisionConfig.dispose();

		trackWallShape.dispose();
		trackTriangleMesh.dispose();
		lampShape.dispose();
		bikeShape.dispose();
		riderShape.dispose();
	}
}
