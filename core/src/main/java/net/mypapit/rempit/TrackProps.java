/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.io.DataInputStream;
import java.io.IOException;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.GdxRuntimeException;
import net.mypapit.rempit.SceneryLayout.Item;
import net.mypapit.rempit.SceneryLayout.Kind;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.TrackData;

/** Independent of the road portal and lamp quota. All GPU resources are shared between screens. */
public final class TrackProps {
	private static final int COPIES = 8;
	private static final Batch[] batches = new Batch[Kind.values().length*3];
	private static Texture atlas;
	private static ShaderProgram shader;
	private final TrackData data;
	private final float scale;
	private SceneryLayout layout;
	private float time;

	TrackProps(TrackData data, float scale) {
		this.data = data;
		this.scale = scale;
	}

	// Non-indexed static triangles avoid the shared mesh's 16-bit index budget.
	private static final class Batch {
		final Mesh mesh;
		final int vertices;
		final float[] frames = new float[COPIES*4], params = new float[COPIES*4];
		int count;

		Batch(DataInputStream input) throws IOException {
			vertices = input.readInt();
			float[] buffer = new float[vertices*8*COPIES];
			for (int v = 0; v < vertices; v++) {
				for (int j = 0; j < 7; j++) buffer[v*8+j] = input.readFloat();
			}
			for (int i = 1; i < COPIES; i++) {
				int offset = vertices*8*i;
				System.arraycopy(buffer, 0, buffer, offset, vertices*8);
				for (int v = 0; v < vertices; v++) buffer[offset+v*8+7] = i;
			}
			mesh = new Mesh(true, vertices*COPIES, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0),
					new VertexAttribute(Usage.Generic,3,"a_surface"));
			mesh.setVertices(buffer);
		}

		void enqueue(Item item, float coverage) {
			int i = count++ * 4;
			frames[i] = item.x();
			frames[i+1] = item.z();
			frames[i+2] = (float)Math.cos(item.yaw());
			frames[i+3] = (float)Math.sin(item.yaw());
			params[i] = item.heightScale();
			params[i+1] = item.lengthScale();
			params[i+2] = item.seed() & 1023;
			params[i+3] = coverage;
			if (count == COPIES) flush();
		}

		void flush() {
			if (count == 0) return;
			shader.setUniform4fv("uFrame[0]",frames,0,count*4);
			shader.setUniform4fv("uParams[0]",params,0,count*4);
			mesh.render(shader, GL20.GL_TRIANGLES, 0, vertices*count);
			count = 0;
		}
	}

	public static void initResource() {
		String path = "data/scenery/";
		shader = new ShaderProgram(Gdx.files.internal(path+"district.vert"),Gdx.files.internal(path+"district.frag"));
		if (!shader.isCompiled()) throw new GdxRuntimeException(shader.getLog());
		atlas = new Texture(Gdx.files.internal(path+"district.png"),true);
		atlas.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
		try (DataInputStream input = new DataInputStream(Gdx.files.internal(path+"district.bin").read(16384))) {
			for (Kind kind : Kind.values()) {
				if (!kind.name().equals(input.readUTF())) throw new IOException("Missing scenery mesh " + kind);
				for (int lod = 0; lod < 3; lod++) batches[kind.ordinal()*3+lod] = new Batch(input);
			}
		} catch (IOException ex) {
			throw new GdxRuntimeException(ex);
		}
	}

	public static void disposeResource() {
		for (int i = 0; i < batches.length; i++) {
			if (batches[i] != null) batches[i].mesh.dispose();
			batches[i] = null;
		}
		if (atlas != null) atlas.dispose();
		if (shader != null) shader.dispose();
		atlas = null;
		shader = null;
	}

	void advance(float delta) {
		if (!ConfigHelper.isReducedMotion()) time += Math.min(delta,.1f);
	}

	void render(ShaderProgram standard, Camera camera, boolean orbit) {
		Scenery s = SceneryManager.current();
		if (layout == null || layout.theme != s) layout = new SceneryLayout(data,s,scale);
		SceneryQuality q = SceneryQuality.from(ConfigHelper.getEffectsQuality(), orbit);
		boolean night = ConfigHelper.getRideTime() == ConfigHelper.RideTime.NIGHT;
		shader.bind();
		atlas.bind(0);
		shader.setUniformi("uAtlas",0);
		shader.setUniformMatrix("uCamera",camera.combined);
		shader.setUniformf("uEye",camera.position);
		shader.setUniformf("uStyle",time,q.motion,night ? q.lights : 0,q.shadow);
		if (night) shader.setUniformf("uHaze",s.nightFogR,s.nightFogG,s.nightFogB,s.nightFogDensity);
		else shader.setUniformf("uHaze",s.dayFogR,s.dayFogG,s.dayFogB,s.dayFogDensity);
		Gdx.gl.glDisable(GL20.GL_CULL_FACE);
		for (int i = 0; i < layout.items.size(); i++) {
			Item p = layout.items.get(i);
			if (!p.landmark() && !p.kind().span() && hash(p.seed())%100 >= q.density) continue;
			float dist2 = camera.position.dst2(p.x(),0,p.z());
			int limit = q.limit(p.landmark());
			if (dist2 >= limit*limit) continue;
			float half = p.kind().height*p.heightScale()*.5f;
			if (!camera.frustum.sphereInFrustum(p.x(),half,p.z(),half+p.radius())) continue;
			float d = (float)Math.sqrt(dist2);
			int index = p.kind().ordinal()*3;
			// Complementary screen-door masks keep depth writes correct during a transition.
			if (d > 140 && d < 180) blend(index,p,SceneryQuality.smooth(d,140,180));
			else if (d > 360 && d < 440 && limit > 400) blend(index+1,p,SceneryQuality.smooth(d,360,440));
			else batches[index+SceneryQuality.lod(d)].enqueue(p,1-SceneryQuality.smooth(d,limit*.84f,limit));
		}
		for (Batch b : batches) b.flush();
		Gdx.gl.glEnable(GL20.GL_CULL_FACE);
		standard.bind();
	}

	private static void blend(int index, Item item, float t) {
		batches[index].enqueue(item,1-t);
		batches[index+1].enqueue(item,-t);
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
