/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.ArrayList;
import java.util.List;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import net.mypapit.rempit.scenery.Scenery;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Frustum;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import net.mypapit.rempit.track.TrackData;
import net.mypapit.rempit.track.TrackDirection;
import net.mypapit.rempit.track.TrackSegLine;
import net.mypapit.rempit.track.TrackSegLines;
import net.mypapit.rempit.track.TrackSegment;

public class Track {
	private static IMeshContext trackModelMeshContext;
	private static final Matrix4 trackScaleMat = new Matrix4();
	private static final float trackModelLen = 1;
	private static final float trackModelRot = -90;
	private static float trackSegHeight;
	private static float trackScaleFactor;
	private static IMeshContext lampModelMeshContext;
	private static IMeshContext lampHalo;
	private static final Matrix4 lampScaleMat = new Matrix4();
	private static LegacyModel buildingModel;
	private static LegacyMaterial trackMaterial;
	private static final Matrix4 buildingScaleMat = new Matrix4();

	public static void initResource() {
		ObjLoaderEx objLoader = new ObjLoaderEx();

		LegacyModel trackModel = objLoader.loadObj(Gdx.files.internal("data/track.obj"), true);
		Pixmap trackModelSkeletonMapping = new Pixmap(Gdx.files.internal("data/track.skeleton.png"));
		new ObjLoaderSkeletonPatcher().patch(trackModel, trackModelSkeletonMapping);
		trackModelSkeletonMapping.dispose();
		StaticModelTextureFilterConfigManager.add(trackModel);
		trackMaterial = trackModel.getSubMeshes()[0].material;
		trackModelMeshContext = MeshOptimized.globalStaticMesh.add(trackModel, 16);
		trackSegHeight = 5;
		trackScaleFactor = 40;
		trackScaleMat.idt().scale(trackScaleFactor, trackSegHeight, trackScaleFactor);

		LegacyModel lampModel = objLoader.loadObj(Gdx.files.internal("data/lamp.obj"), true);
		Pixmap lampModelSkeletonMapping = new Pixmap(Gdx.files.internal("data/lamp.skeleton.png"));
		new ObjLoaderSkeletonPatcher().patch(lampModel, lampModelSkeletonMapping);
		lampModelSkeletonMapping.dispose();
		StaticModelTextureFilterConfigManager.add(lampModel);
		lampScaleMat.idt().scale(5, 5, 5);
		lampModelMeshContext = MeshOptimized.globalStaticMesh.add(lampModel, 8);

		// One camera-facing quad per lamp, using the same instanced transforms as the poles.
		Mesh quad = new Mesh(true, 4, 6, VertexAttribute.Position(),
				new VertexAttribute(Usage.Generic, 1, "a_skeleton"));
		quad.setVertices(new float[] { -1,-1,0,1, 1,-1,0,1, 1,1,0,1, -1,1,0,1 });
		quad.setIndices(new short[] { 0,1,2, 0,2,3 });
		lampHalo = MeshOptimized.globalStaticMesh.add(quad, GL20.GL_TRIANGLES, lampModelMeshContext.getNCopies());
		quad.dispose();

		buildingModel = objLoader.loadObj(Gdx.files.internal("data/building.obj"), true);
		buildingScaleMat.idt().scale(trackScaleFactor - 1, trackScaleFactor - 1, trackScaleFactor - 1);
	}

	/** Road and barrier material (one texture atlas, data/track.jpg). */
	public static LegacyMaterial getTrackMaterial() {
		return trackMaterial;
	}

	public static void disposeResource() {
		trackMaterial = null;
		if (buildingModel != null) {
			buildingModel.dispose();
			buildingModel = null;
		}
		trackModelMeshContext = null;
		lampModelMeshContext = null;
		lampHalo = null;
	}

	private final List<TrackSegment> trackSegments;
	private final List<TrackSegment> trackSegmentsOfStart;
	private final List<TrackSegment> trackSegmentsOfEnd;
	private final TrackSegment tsStart;
	private final TrackSegment tsEnd;
	private final Matrix4[] trackModelISkeMats;
	private final float[] trackModelISkeMatsFlat;
	private final float trackTSLen;
	private final Matrix4[] lampModelISkeMats;
	private final float[] lampModelISkeMatsFlat;
	private Texture trackMap;
	private float trackMapMinX;
	private float trackMapMinY;
	private float trackMapDim;
	private final int decorationQuota;

	private final Vector3 tmpVec6 = new Vector3();

	public Track(TrackData trackData, int decorationQuota) {
		this.trackSegments = trackData.trackSegments;
		this.decorationQuota = decorationQuota;

		trackModelISkeMats = new Matrix4[trackModelMeshContext.getNCopies() * 2];
		for (int i = 0; i < trackModelISkeMats.length; ++i) trackModelISkeMats[i] = new Matrix4();
		trackModelISkeMatsFlat = new float[trackModelISkeMats.length * 16];
		trackTSLen = (float) Math.sqrt(
				(trackSegments.get(0).x2 - trackSegments.get(0).x1) * trackScaleFactor * (trackSegments.get(0).x2 - trackSegments.get(0).x1) * trackScaleFactor +
						(trackSegments.get(0).y2 - trackSegments.get(0).y1) * trackScaleFactor * (trackSegments.get(0).y2 - trackSegments.get(0).y1) * trackScaleFactor);

		lampModelISkeMats = new Matrix4[lampModelMeshContext.getNCopies()];
		for (int i = 0; i < lampModelISkeMats.length; ++i) lampModelISkeMats[i] = new Matrix4();
		lampModelISkeMatsFlat = new float[lampModelISkeMats.length * 16];

		int segIndex = 0;
		for (TrackSegment ts : trackSegments) {
			ts.attributes.put("idx", segIndex++);
			TrackSegLines tsl = (TrackSegLines) ts.attributes.get("lines");
			TrackSegLines tslS = new TrackSegLines();
			tmpVec6.set(tsl.h.x1, 0, tsl.h.y1).mul(trackScaleMat); tslS.h.x1 = tmpVec6.x; tslS.h.y1 = tmpVec6.z;
			tmpVec6.set(tsl.h.x2, 0, tsl.h.y2).mul(trackScaleMat); tslS.h.x2 = tmpVec6.x; tslS.h.y2 = tmpVec6.z;
			tmpVec6.set(tsl.t.x1, 0, tsl.t.y1).mul(trackScaleMat); tslS.t.x1 = tmpVec6.x; tslS.t.y1 = tmpVec6.z;
			tmpVec6.set(tsl.t.x2, 0, tsl.t.y2).mul(trackScaleMat); tslS.t.x2 = tmpVec6.x; tslS.t.y2 = tmpVec6.z;
			tmpVec6.set(tsl.l.x1, 0, tsl.l.y1).mul(trackScaleMat); tslS.l.x1 = tmpVec6.x; tslS.l.y1 = tmpVec6.z;
			tmpVec6.set(tsl.l.x2, 0, tsl.l.y2).mul(trackScaleMat); tslS.l.x2 = tmpVec6.x; tslS.l.y2 = tmpVec6.z;
			tmpVec6.set(tsl.r.x1, 0, tsl.r.y1).mul(trackScaleMat); tslS.r.x1 = tmpVec6.x; tslS.r.y1 = tmpVec6.z;
			tmpVec6.set(tsl.r.x2, 0, tsl.r.y2).mul(trackScaleMat); tslS.r.x2 = tmpVec6.x; tslS.r.y2 = tmpVec6.z;
			ts.attributes.put("linesS", tslS);
		}

		tsStart = trackSegments.get(0);
		tsEnd = trackSegments.get(trackSegments.size() - 1);

		trackSegmentsOfStart = new ArrayList<TrackSegment>();
		for (int i = 0; i < 5; ++i) {
			TrackSegment ts = new TrackSegment();
			float xOffset = tsStart.x1 - tsStart.x2;
			float yOffset = tsStart.y1 - tsStart.y2;
			ts.x1 = tsStart.x1 + xOffset * (i + 1);
			ts.y1 = tsStart.y1 + yOffset * (i + 1);
			ts.w1 = tsStart.w1;
			ts.l1 = tsStart.l1;
			ts.r1 = tsStart.r1;
			ts.x2 = tsStart.x1 + xOffset * i;
			ts.y2 = tsStart.y1 + yOffset * i;
			ts.w2 = tsStart.w1;
			ts.l2 = tsStart.l1;
			ts.r2 = tsStart.r1;
			trackSegmentsOfStart.add(ts);
		}
		trackSegmentsOfEnd = new ArrayList<TrackSegment>();
		for (int i = 0; i < 5; ++i) {
			TrackSegment ts = new TrackSegment();
			float xOffset = tsEnd.x2 - tsEnd.x1;
			float yOffset = tsEnd.y2 - tsEnd.y1;
			ts.x1 = tsEnd.x2 + xOffset * i;
			ts.y1 = tsEnd.y2 + yOffset * i;
			ts.w1 = tsEnd.w2;
			ts.l1 = tsEnd.l2;
			ts.r1 = tsEnd.r2;
			ts.x2 = tsEnd.x2 + xOffset * (i + 1);
			ts.y2 = tsEnd.y2 + yOffset * (i + 1);
			ts.w2 = tsEnd.w2;
			ts.l2 = tsEnd.l2;
			ts.r2 = tsEnd.r2;
			trackSegmentsOfEnd.add(ts);
		}

		constructTrackMap();
	}

	public void resume() {
		constructTrackMap();
	}

	private final Vector3 tmpVec12 = new Vector3();

	private void constructTrackMap() {
		if (trackMap != null) {
			trackMap.dispose();
			trackMap = null;
		}

		trackMap = new Texture(256, 256, Format.RGBA8888);
		Pixmap m = new Pixmap(trackMap.getWidth(), trackMap.getHeight(), Format.RGBA8888);
		m.setColor(1, 0.75f, 0, 0);
		m.fill();
		m.setColor(1, 0.75f, 0, 1);
		float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
		float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
		TrackSegLine[] lines = new TrackSegLine[4];
		for (TrackSegment ts : trackSegments) {
			TrackSegLines tsl = (TrackSegLines) ts.attributes.get("linesS");
			lines[0] = tsl.h;
			lines[1] = tsl.t;
			lines[2] = tsl.l;
			lines[3] = tsl.r;
			for (int i = 0; i < 4; ++i) {
				if (lines[i].x1 < minX) minX = lines[i].x1;
				if (lines[i].x1 > maxX) maxX = lines[i].x1;
				if (lines[i].y1 < minY) minY = lines[i].y1;
				if (lines[i].y1 > maxY) maxY = lines[i].y1;
				if (lines[i].x2 < minX) minX = lines[i].x2;
				if (lines[i].x2 > maxX) maxX = lines[i].x2;
				if (lines[i].y2 < minY) minY = lines[i].x2;
				if (lines[i].y2 > maxY) maxY = lines[i].x2;
			}
		}
		float mD = Math.max(maxX - minX, maxY - minY) / trackMap.getWidth();
		Vector3 tmpVec = new Vector3();
		for (TrackSegment ts : trackSegments) {
			TrackSegLines tsl = (TrackSegLines) ts.attributes.get("linesS");
			float lx1 = (tsl.l.x1 - minX) / mD;
			float ly1 = (tsl.l.y1 - minY) / mD;
			float lx2 = (tsl.l.x2 - minX) / mD;
			float ly2 = (tsl.l.y2 - minY) / mD;
			float rx1 = (tsl.r.x1 - minX) / mD;
			float ry1 = (tsl.r.y1 - minY) / mD;
			float rx2 = (tsl.r.x2 - minX) / mD;
			float ry2 = (tsl.r.y2 - minY) / mD;
			int nInterpolation = 1 + 10 * (int) Math.ceil(Math.max(
					tmpVec.set(lx1 - rx2, ly1 - ry2, 0).len(),
					tmpVec.set(lx2 - rx1, ly2 - ry1, 0).len()));
			for (int i = 0; i < nInterpolation; ++i) {
				float interpolation = i / (float) nInterpolation;
				m.drawLine(
						(int) Math.round(lx1 * interpolation + rx2 * (1 - interpolation)),
						(int) Math.round(ly1 * interpolation + ry2 * (1 - interpolation)),
						(int) Math.round(lx2 * interpolation + rx1 * (1 - interpolation)),
						(int) Math.round(ly2 * interpolation + ry1 * (1 - interpolation)));
			}
		}
		tmpVec12.set(tsStart.x1, 0, tsStart.y1).mul(trackScaleMat);
		m.setColor(1, 0.9f, 0, 1);
		m.fillCircle(
				(int) Math.round((tmpVec12.x - minX) / mD),
				(int) Math.round((tmpVec12.z - minY) / mD), 7);
		tmpVec12.set(tsEnd.x2, 0, tsEnd.y2).mul(trackScaleMat);
		m.setColor(1, 0.6f, 0, 1);
		m.fillCircle(
				(int) Math.round((tmpVec12.x - minX) / mD),
				(int) Math.round((tmpVec12.z - minY) / mD), 7);
		trackMap.draw(m, 0, 0);
		m.dispose();
		trackMap.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
		trackMap.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
		trackMapMinX = minX;
		trackMapMinY = minY;
		trackMapDim = mD;
	}

	public Texture getTrackMap() {
		return trackMap;
	}

	private final Vector3 tmpVec7 = new Vector3();

	public void getTrackeeTrackMapLoc(ITrackee trackee, Vector3 trackMapPos) {
		trackee.getTrackeePos(tmpVec7);
		float tX = (tmpVec7.x - trackMapMinX) / trackMapDim;
		float tY = (tmpVec7.z - trackMapMinY) / trackMapDim;
		trackMapPos.x = tX;
		trackMapPos.y = 0;
		trackMapPos.z = tY;
	}

	public float getTrackeeTrackPercentage(ITrackee trackee) {
		TrackSegment ts = getTrackeeTrackSegment(trackee);
		return (Float) ts.attributes.get("percentage");
	}

	private final Vector3 tmpVec = new Vector3();
	private final Matrix4 tmpMat = new Matrix4();
	private final Matrix4 propSegMat = new Matrix4();

	private void renderTS(TrackSegment ts, boolean decorate,
			int trackSkeMatsOffset,
			int lampSkeMatsOffset) {
		float ox = (ts.x1 + ts.x2) * 0.5f;
		float oy = (ts.y1 + ts.y2) * 0.5f;
		tmpVec.set(ts.y2 - ts.y1, ts.x2 - ts.x1, 0).nor();
		float or = (float) (Math.atan2(tmpVec.y, tmpVec.x) * (180 / Math.PI)) + 90 + trackModelRot;
		float p1Len = tmpVec.set(ox - ts.x1, oy - ts.y1, 0).len();
		float p2Len = tmpVec.set(ox - ts.x2, oy - ts.y2, 0).len();

		tmpMat.set(trackScaleMat);
		tmpMat.translate(ox, 0, oy);
		tmpMat.rotate(0, 1, 0, or);
		Matrix4 trackSkeMat0 = trackModelISkeMats[trackSkeMatsOffset];
		Matrix4 trackSkeMat1 = trackModelISkeMats[trackSkeMatsOffset + 1];
		trackSkeMat0.set(tmpMat);
		trackSkeMat0.translate(0, 0, -p1Len);
		trackSkeMat0.rotate(0, 1, 0, -(or + ts.w1));
		trackSkeMat0.scale((-ts.l1 + ts.r1) * 0.5f, 1, 1);
		trackSkeMat0.translate(0, 0, trackModelLen);
		trackSkeMat1.set(tmpMat);
		trackSkeMat1.translate(0, 0, p2Len);
		trackSkeMat1.rotate(0, 1, 0, -(or + ts.w2));
		trackSkeMat1.scale((-ts.l2 + ts.r2) * 0.5f, 1, 1);
		trackSkeMat1.translate(0, 0, -trackModelLen);

		if (decorate) {
			tmpVec.set(0, 0, 0);
			tmpMat.idt();
			tmpMat.mul(trackScaleMat);
			tmpMat.translate(ox, 0, oy);
			tmpMat.rotate(0, 1, 0, or);
			tmpMat.translate(1.2f, 0, 0);
			tmpVec.mul(tmpMat);
			Matrix4 lampSkeMat0 = lampModelISkeMats[lampSkeMatsOffset];
			lampSkeMat0.idt();
			lampSkeMat0.trn(tmpVec);
			lampSkeMat0.rotate(0, 1, 0, or + 180);
			lampSkeMat0.mul(lampScaleMat);

			tmpVec.set(0, 0, 0);
			tmpMat.idt();
			tmpMat.mul(trackScaleMat);
			tmpMat.translate(ox, 0, oy);
			tmpMat.rotate(0, 1, 0, or);
			tmpMat.translate(-1.2f, 0, 0);
			tmpVec.mul(tmpMat);
			Matrix4 lampSkeMat1 = lampModelISkeMats[lampSkeMatsOffset + 1];
			lampSkeMat1.idt();
			lampSkeMat1.trn(tmpVec);
			lampSkeMat1.rotate(0, 1, 0, or);
			lampSkeMat1.mul(lampScaleMat);

			Object idx = ts.attributes.get("idx");
			propSegMat.idt().mul(trackScaleMat).translate(ox, 0, oy).rotate(0, 1, 0, or);
			TrackProps.decorate(propSegMat, or, idx instanceof Integer ? (Integer) idx : 0);
		}
	}

	private final Vector3 tmpVec4 = new Vector3();

	private float getTrackSegmentDistance2(TrackSegment ts, float px, float py, float pz) {
		float ox = (ts.x1 + ts.x2) * 0.5f;
		float oy = (ts.y1 + ts.y2) * 0.5f;
		return tmpVec4.set(ox, 0, oy).mul(trackScaleMat).sub(px, py, pz).len2();
	}

	private TrackSegment getNearestTrackSegment(float px, float py, float pz) {
		TrackSegment nearestTS = trackSegments.isEmpty() ? null : trackSegments.get(0);
		float nearestTSDis = Float.POSITIVE_INFINITY;
		for (int i = 0; i < trackSegments.size(); ++i) {
			TrackSegment ts = trackSegments.get(i);
			float dis = getTrackSegmentDistance2(ts, px, py, pz);
			if (dis <= nearestTSDis) {
				nearestTS = ts;
				nearestTSDis = dis;
			}
		}
		return nearestTS;
	}

	private final Vector3 tmpVec3 = new Vector3();

	private TrackSegment getTrackeeTrackSegment(ITrackee trackee) {
		trackee.getTrackeePos(tmpVec3);
		tmpVec3.y = 0;
		TrackSegment lastTS = trackee.getLastTrackSegment();
		if (lastTS == null) {
			return getNearestTrackSegment(tmpVec3.x, tmpVec3.y, tmpVec3.z);
		}

		TrackSegment nearestTS = lastTS;
		float nearestTSDis = getTrackSegmentDistance2(lastTS, tmpVec3.x, tmpVec3.y, tmpVec3.z);
		if (lastTS.next != null) {
			float dis = getTrackSegmentDistance2(lastTS.next, tmpVec3.x, tmpVec3.y, tmpVec3.z);
			if (dis < nearestTSDis) {
				nearestTSDis = dis;
				nearestTS = lastTS.next;
			}
		}
		if (lastTS.prev != null) {
			float dis = getTrackSegmentDistance2(lastTS.prev, tmpVec3.x, tmpVec3.y, tmpVec3.z);
			if (dis < nearestTSDis) {
				nearestTSDis = dis;
				nearestTS = lastTS.prev;
			}
		}

		if (nearestTSDis <= trackTSLen * trackTSLen)
			return nearestTS;
		else
			return getNearestTrackSegment(tmpVec3.x, tmpVec3.y, tmpVec3.z);
	}

	public void updateCurrentTrackSegment(ITrackee trackee) {
		trackee.setLastTrackSegment(getTrackeeTrackSegment(trackee));
	}

	public boolean isInTrackEnd(ITrackee trackee) {
		TrackSegment ts = getTrackeeTrackSegment(trackee);
		return ts == tsEnd;
	}

	public Matrix4 getStartSpawnPosition() {
		return getSpawnPosition(tsStart);
	}

	public Matrix4 getSpawnPosition(ITrackee trackee) {
		TrackSegment ts = getTrackeeTrackSegment(trackee);
		return getSpawnPosition(ts);
	}

	private Matrix4 getSpawnPosition(TrackSegment ts) {
		Vector3 tmpVec = new Vector3();

		tmpVec.set((ts.x1 + ts.x2) * 0.5f, 0, (ts.y1 + ts.y2) * 0.5f);
		Matrix4 pos = new Matrix4();
		pos.mul(trackScaleMat);
		tmpVec.mul(pos);
		pos.idt();
		pos.trn(tmpVec);

		tmpVec.set(ts.y2 - ts.y1, ts.x2 - ts.x1, 0).nor();
		float or = (float) (Math.atan2(tmpVec.y, tmpVec.x) * (180 / Math.PI));
		pos.rotate(0, 1, 0, or);

		return pos;
	}

	public TrackDirection getTrackeeDirectionNotice(ITrackee trackee) {
		TrackSegment ts = getTrackeeTrackSegment(trackee);
		return (TrackDirection) ts.attributes.get("directionNotice");
	}

	public TrackDirection getTrackeeDirectionChange(ITrackee trackee, int forseen) {
		TrackSegment ts = getTrackeeTrackSegment(trackee);
		for (int i = 0; i < forseen; ++i) if (ts.next != null) ts = ts.next;
		return (TrackDirection) ts.attributes.get("directionChange");
	}

	private final BoundingBox tmpBB = new BoundingBox();

	private boolean isTrackSegmentInsideCamera(TrackSegment ts, Frustum f) {
		TrackSegLines tsl = (TrackSegLines) ts.attributes.get("linesS");
		tmpBB.inf();
		tmpBB.ext(tsl.h.x1, 0, tsl.h.y1);
		tmpBB.ext(tsl.h.x2, 0, tsl.h.y2);
		tmpBB.ext(tsl.t.x1, 0, tsl.t.y1);
		tmpBB.ext(tsl.t.x2, 0, tsl.t.y2);
		tmpBB.ext(tsl.h.x1, trackSegHeight, tsl.h.y1);
		tmpBB.ext(tsl.h.x2, trackSegHeight, tsl.h.y2);
		tmpBB.ext(tsl.t.x1, trackSegHeight, tsl.t.y1);
		tmpBB.ext(tsl.t.x2, trackSegHeight, tsl.t.y2);
		return f.boundsInFrustum(tmpBB);
	}

	private final float[] tmpPP = new float[4 * 3];

	private void constructPortalFrustum(Camera c, TrackPortalFrustum f, Frustum f2, TrackSegment ts, boolean isNextTS) {
		TrackSegLines tsl = (TrackSegLines) ts.attributes.get("linesS");
		float x1, y1;
		float x2, y2;
		if (isNextTS) {
			x1 = tsl.t.x1;
			y1 = tsl.t.y1;
			x2 = tsl.t.x2;
			y2 = tsl.t.y2;
		} else {
			x1 = tsl.h.x1;
			y1 = tsl.h.y1;
			x2 = tsl.h.x2;
			y2 = tsl.h.y2;
		}
		tmpPP[0] = x1; tmpPP[1] = 2 * trackSegHeight; tmpPP[2] = y1;
		tmpPP[3] = x1; tmpPP[4] = -trackSegHeight; tmpPP[5] = y1;
		tmpPP[6] = x2; tmpPP[7] = 2 * trackSegHeight; tmpPP[8] = y2;
		tmpPP[9] = x2; tmpPP[10] = -trackSegHeight; tmpPP[11] = y2;

		f.update(c, f2, tmpPP);
	}

	private void renderTrackModelI(ShaderProgram shader, Camera camera, int nInst) {
		shader.setUniformMatrix("modelviewproj", camera.combined);
		shader.setUniformMatrix("modelview", camera.view);
		int nSkeMats = nInst * 2;
		for (int i = 0; i < nSkeMats; ++i) {
			System.arraycopy(trackModelISkeMats[i].val, 0, trackModelISkeMatsFlat, i * 16, 16);
		}
		shader.setUniformi("uEmissiveMode", 1);
		shader.setUniformMatrix4fv("skeletonmat", trackModelISkeMatsFlat, 0, nSkeMats * 16);
		trackModelMeshContext.render(shader, nInst);
	}

	private void renderLampModelI(ShaderProgram shader, Camera camera, int nInst) {
		shader.setUniformMatrix("modelviewproj", camera.combined);
		shader.setUniformMatrix("modelview", camera.view);
		for (int i = 0; i < nInst; ++i) {
			System.arraycopy(lampModelISkeMats[i].val, 0, lampModelISkeMatsFlat, i * 16, 16);
		}
		shader.setUniformi("uEmissiveMode", 2);
		shader.setUniformMatrix4fv("skeletonmat", lampModelISkeMatsFlat, 0, nInst * 16);
		lampModelMeshContext.render(shader, nInst);
		if (SceneryManager.current() != Scenery.PESISIR && ConfigHelper.getRideTime() == ConfigHelper.RideTime.NIGHT) {
			shader.setUniformi("uEmissiveMode", 7);
			shader.setUniformMatrix("modelviewproj", camera.projection);
			Gdx.gl.glDepthMask(false);
			Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE);
			lampHalo.render(shader, nInst);
			Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
			Gdx.gl.glDepthMask(true);
		}
	}

	private boolean wasUseTmpTPF1 = false;
	private final TrackPortalFrustum tmpTPF1 = new TrackPortalFrustum();
	private final TrackPortalFrustum tmpTPF2 = new TrackPortalFrustum();

	private TrackPortalFrustum getNextTmpTPF() {
		if (wasUseTmpTPF1) {
			wasUseTmpTPF1 = false;
			return tmpTPF2;
		} else {
			wasUseTmpTPF1 = true;
			return tmpTPF1;
		}
	}

	public void updateVanishingPoint(MotomanCamera camera) {
		TrackSegment nearestTS = getTrackeeTrackSegment(camera);

		TrackSegment vanishingTS = nearestTS;
		TrackSegment ts = nearestTS;
		Frustum f = camera.frustum;
		while ((ts = ts.next) != null) {
			if (isTrackSegmentInsideCamera(ts, f)) {
				vanishingTS = ts;
			} else {
				break;
			}
			TrackPortalFrustum tmpTPF = getNextTmpTPF();
			constructPortalFrustum(camera, tmpTPF, f, ts, true);
			f = tmpTPF;
		}

		if (vanishingTS == nearestTS) {
			tmpVec8.set(vanishingTS.x2, 0, vanishingTS.y2).mul(trackScaleMat);
			tmpMat2.idt().trn(tmpVec8.x, 0, tmpVec8.z).rotate(0, 1, 0, vanishingTS.w2);
			tmpVec8.set(0, 0, trackTSLen * 0.5f).mul(tmpMat2);
		} else if (nearestTS.next != null &&
				vanishingTS == nearestTS.next)
			tmpVec8.set(vanishingTS.x2, 0, vanishingTS.y2).mul(trackScaleMat);
		else
			tmpVec8.set(vanishingTS.x1, 0, vanishingTS.y1).mul(trackScaleMat);
		tmpVec8.y = trackSegHeight;
		camera.updateVanishingPoint(tmpVec8);
	}

	private final Vector3 tmpVec8 = new Vector3();
	private final Matrix4 tmpMat2 = new Matrix4();

	public void render(ShaderProgram shader, MotomanCamera camera) {
		int nTrackInst = 0;
		int nLampInst = 0;
		TrackProps.begin(shader, camera);

		TrackSegment nearestTS = getTrackeeTrackSegment(camera);

		boolean decorateNearestTS = this.decorationQuota > 0;
		renderTS(nearestTS, decorateNearestTS, 0, 0);
		if (++nTrackInst >= trackModelMeshContext.getNCopies()) {
			renderTrackModelI(shader, camera, nTrackInst);
			nTrackInst = 0;
		}
		if (decorateNearestTS &&
			(nLampInst += 2) >= lampModelMeshContext.getNCopies()) {
			renderLampModelI(shader, camera, nLampInst);
			nLampInst = 0;
		}

		TrackSegment ts = nearestTS;
		Frustum f = camera.frustum;
		int decorationQuta = this.decorationQuota - 1;
		boolean isThisWay = false;
		boolean seeEnd = nearestTS == tsEnd;
		while ((ts = ts.next) != null) {
			if (isTrackSegmentInsideCamera(ts, f)) {
				if (ts == tsEnd) seeEnd = true;
			} else {
				if (!isThisWay) break;
				if (decorationQuta <= 0) break;
			}
			TrackPortalFrustum tmpTPF = getNextTmpTPF();
			constructPortalFrustum(camera, tmpTPF, f, ts, true);
			f = tmpTPF;
			isThisWay = true;
			boolean decorateThisTS = --decorationQuta >= 0;
			renderTS(ts, decorateThisTS, nTrackInst * 2, nLampInst);
			if (++nTrackInst >= trackModelMeshContext.getNCopies()) {
				renderTrackModelI(shader, camera, nTrackInst);
				nTrackInst = 0;
			}
			if (decorateThisTS)
				if ((nLampInst += 2) >= lampModelMeshContext.getNCopies()) {
					renderLampModelI(shader, camera, nLampInst);
					nLampInst = 0;
				}
		}
		if (seeEnd) {
			for (int i = 0; i < trackSegmentsOfEnd.size(); ++i) {
				renderTS(trackSegmentsOfEnd.get(i), false, nTrackInst * 2, nLampInst);
				if (++nTrackInst >= trackModelMeshContext.getNCopies()) {
					renderTrackModelI(shader, camera, nTrackInst);
					nTrackInst = 0;
				}
			}
		}

		ts = nearestTS;
		f = camera.frustum;
		decorationQuta = this.decorationQuota - 1;
		isThisWay = false;
		boolean seeStart = nearestTS == tsStart;
		while ((ts = ts.prev) != null) {
			if (isTrackSegmentInsideCamera(ts, f)) {
				if (ts == tsStart) seeStart = true;
			} else {
				if (!isThisWay) break;
				if (decorationQuta <= 0) break;
			}
			TrackPortalFrustum tmpTPF = getNextTmpTPF();
			constructPortalFrustum(camera, tmpTPF, f, ts, false);
			f = tmpTPF;
			isThisWay = true;
			boolean decorateThisTS = --decorationQuta >= 0;
			renderTS(ts, decorateThisTS, nTrackInst * 2, nLampInst);
			if (++nTrackInst >= trackModelMeshContext.getNCopies()) {
				renderTrackModelI(shader, camera, nTrackInst);
				nTrackInst = 0;
			}
			if (decorateThisTS)
				if ((nLampInst += 2) >= lampModelMeshContext.getNCopies()) {
					renderLampModelI(shader, camera, nLampInst);
					nLampInst = 0;
				}
		}
		if (seeStart) {
			for (int i = 0; i < trackSegmentsOfStart.size(); ++i) {
				renderTS(trackSegmentsOfStart.get(i), false, nTrackInst * 2, nLampInst);
				if (++nTrackInst >= trackModelMeshContext.getNCopies()) {
					renderTrackModelI(shader, camera, nTrackInst);
					nTrackInst = 0;
				}
			}
		}

		if (nTrackInst != 0)
			renderTrackModelI(shader, camera, nTrackInst);
		if (nLampInst != 0)
			renderLampModelI(shader, camera, nLampInst);
		TrackProps.end();
	}

	/** Renders all frustum-visible segments without portal clipping for wide orbiting cameras. */
	public void renderOrbitScene(ShaderProgram shader, Camera camera) {
		int nTrackInst = 0;
		int nLampInst = 0;
		TrackProps.begin(shader, camera);
		for (int i = 0; i < trackSegments.size(); i++) {
			TrackSegment ts = trackSegments.get(i);
			if (!isTrackSegmentInsideCamera(ts, camera.frustum)) {
				continue;
			}
			boolean decorate = (i % 2) == 0;
			renderTS(ts, decorate, nTrackInst * 2, nLampInst);
			if (++nTrackInst >= trackModelMeshContext.getNCopies()) {
				renderTrackModelI(shader, camera, nTrackInst);
				nTrackInst = 0;
			}
			if (decorate && (nLampInst += 2) >= lampModelMeshContext.getNCopies()) {
				renderLampModelI(shader, camera, nLampInst);
				nLampInst = 0;
			}
		}
		if (nTrackInst != 0) {
			renderTrackModelI(shader, camera, nTrackInst);
		}
		if (nLampInst != 0) {
			renderLampModelI(shader, camera, nLampInst);
		}
		TrackProps.end();
	}

	private final Vector3 tmpVec5 = new Vector3();
	private final TrackSegLine[] tmpTSL = new TrackSegLine[4];

	private boolean isInsideTrackInternal(ITrackee trackee, TrackSegment ts) {
		trackee.getTrackeePos(tmpVec5);
		TrackSegLines tsl = (TrackSegLines) ts.attributes.get("linesS");
		tmpTSL[0] = tsl.h;
		tmpTSL[1] = tsl.l;
		tmpTSL[2] = tsl.r;
		tmpTSL[3] = tsl.t;
		for (int i = 0; i < 4; ++i) {
			boolean outside = Intersector.pointLineSide(
					tmpTSL[i].x1, tmpTSL[i].y1,
					tmpTSL[i].x2, tmpTSL[i].y2, tmpVec5.x, tmpVec5.z) < 0;
			if (outside) return false;
		}
		return true;
	}

	public boolean isInsideTrack(ITrackee trackee) {
		TrackSegment ts = getTrackeeTrackSegment(trackee);
		return isInsideTrackInternal(trackee, ts) ||
				((ts.next != null) && isInsideTrackInternal(trackee, ts.next)) ||
				((ts.prev != null) && isInsideTrackInternal(trackee, ts.prev));
	}

	private final Vector3 tmpVec10 = new Vector3();

	private static boolean projectPointOntoLine(
			float x1, float y1, float x2, float y2,
			float px, float py, float pz,
			Vector3 collisionPos, Vector3 collisionNor) {
		float dx = x2 - x1;
		float dy = y2 - y1;
		float len2 = dx * dx + dy * dy;
		if (len2 <= 1e-8f) {
			return false;
		}
		float t = ((px - x1) * dx + (pz - y1) * dy) / len2;
		collisionPos.set(x1 + t * dx, py, y1 + t * dy);
		collisionNor.set(-dy, 0f, dx).nor();
		return true;
	}

	private boolean getTrackCollisionVectorInternal(ITrackee trackee, TrackSegment ts, Vector3 collisionPos, Vector3 collisionNor) {
		if (ts == null) return false;
		trackee.getTrackeePos(tmpVec10);
		TrackSegLines tsl = (TrackSegLines) ts.attributes.get("linesS");
		boolean notThisSegment =
				Intersector.pointLineSide(tsl.h.x1, tsl.h.y1, tsl.h.x2, tsl.h.y2, tmpVec10.x, tmpVec10.z) < 0 ||
				Intersector.pointLineSide(tsl.t.x1, tsl.t.y1, tsl.t.x2, tsl.t.y2, tmpVec10.x, tmpVec10.z) < 0;
		if (notThisSegment)
			return false;
		if (Intersector.pointLineSide(tsl.l.x1, tsl.l.y1, tsl.l.x2, tsl.l.y2, tmpVec10.x, tmpVec10.z) < 0) {
			return projectPointOntoLine(
					tsl.l.x1, tsl.l.y1, tsl.l.x2, tsl.l.y2,
					tmpVec10.x, tmpVec10.y, tmpVec10.z,
					collisionPos, collisionNor);
		}
		if (Intersector.pointLineSide(tsl.r.x1, tsl.r.y1, tsl.r.x2, tsl.r.y2, tmpVec10.x, tmpVec10.z) < 0) {
			return projectPointOntoLine(
					tsl.r.x1, tsl.r.y1, tsl.r.x2, tsl.r.y2,
					tmpVec10.x, tmpVec10.y, tmpVec10.z,
					collisionPos, collisionNor);
		}
		return false;
	}

	private final Vector3 tmpVec9 = new Vector3();
	private final Vector3 tmpVec11 = new Vector3();

	public boolean getTrackCollisionVector(ITrackee trackee, Vector3 collisionPos, Vector3 collisionNor) {
		TrackSegment ts = getTrackeeTrackSegment(trackee);
		collisionPos.set(0, 0, 0);
		collisionNor.set(0, 0, 0);
		int collisionCount = 0;
		if (getTrackCollisionVectorInternal(trackee, ts, tmpVec9, tmpVec11)) {
			++collisionCount;
			collisionPos.add(tmpVec9);
			collisionNor.add(tmpVec11);
		}
		if (ts.next != null && getTrackCollisionVectorInternal(trackee, ts.next, tmpVec9, tmpVec11)) {
			++collisionCount;
			collisionPos.add(tmpVec9);
			collisionNor.add(tmpVec11);
		}
		if (ts.prev != null && getTrackCollisionVectorInternal(trackee, ts.prev, tmpVec9, tmpVec11)) {
			++collisionCount;
			collisionPos.add(tmpVec9);
			collisionNor.add(tmpVec11);
		}
		if (collisionCount > 1) {
			collisionPos.scl(1f / collisionCount);
			collisionNor.nor();
			return true;
		} else if (collisionCount == 1)
			return true;
		else
			return false;
	}

	public List<TrackSegment> getTrackSegments() {
		return trackSegments;
	}

	public Matrix4 getTrackScaleMat() {
		return trackScaleMat;
	}

	public static float getTrackScaleFactor() {
		return trackScaleFactor;
	}

	public void dispose() {
		if (trackMap != null) {
			trackMap.dispose();
			trackMap = null;
		}
	}
}
