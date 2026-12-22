package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.utils.MeshBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

/** The patrol bike's panniers, reflective bands and light bar, plus the glow around the lights. */
final class PatrolKit implements Disposable {
	/**
	 * Length of one blue-red cycle in seconds. Each colour flashes once per cycle, which keeps the
	 * total below the three flashes per second that can trigger photosensitive seizures.
	 */
	static final float CYCLE = .72f;

	private final Mesh mesh, glow;
	private final Matrix4 matrix = new Matrix4(), ground = new Matrix4();

	PatrolKit() {
		MeshBuilder b = new MeshBuilder();
		b.begin(Usage.Position | Usage.Normal | Usage.TextureCoordinates, GL20.GL_TRIANGLES);
		for (int s = -1; s <= 1; s += 2) {
			// Constant U selects a finish in the patrol shader.
			b.setUVRange(0,0,0,0);
			BoxShapeBuilder.build(b,s*.84f,1.62f,-2.04f,.64f,1.15f,1.64f);
			b.setUVRange(1,0,1,0);
			BoxShapeBuilder.build(b,s*.84f,1.88f,-2.04f,.66f,.24f,1.66f);
			BoxShapeBuilder.build(b,s*.67f,2.56f,-2.35f,.13f,.84f,.16f);
			float light = s < 0 ? 2 : 3;
			b.setUVRange(light,0,light,0);
			BoxShapeBuilder.build(b,s*.69f,3.02f,-2.41f,.78f,.34f,.46f);
		}
		mesh = b.end();
		// Normal X selects blue or red. Normal Y selects a halo facing the camera or a pool on the road.
		glow = new Mesh(true,16,24,VertexAttribute.Position(),VertexAttribute.Normal(),VertexAttribute.TexCoords(0));
		float[] v = new float[16*8];
		short[] index = new short[24];
		int n = 0;
		for (int quad = 0; quad < 4; quad++) {
			float s = quad%2 == 0 ? -1 : 1;
			boolean road = quad > 1;
			for (int c = 0; c < 4; c++) {
				v[n++] = s*(road ? 2.4f : .69f);
				v[n++] = road ? .04f : 3.02f;
				v[n++] = -2.41f;
				v[n++] = s < 0 ? 0 : 1;
				v[n++] = road ? 1 : 0;
				v[n++] = 0;
				v[n++] = c == 1 || c == 2 ? 1 : -1;
				v[n++] = c > 1 ? 1 : -1;
			}
			int o = quad*6, first = quad*4;
			index[o] = (short)first;
			index[o+1] = (short)(first+1);
			index[o+2] = (short)(first+2);
			index[o+3] = (short)(first+2);
			index[o+4] = (short)(first+3);
			index[o+5] = (short)first;
		}
		glow.setVertices(v);
		glow.setIndices(index);
	}

	void render(ShaderProgram shader, Camera camera, Matrix4 body) {
		shader.setUniformMatrix("modelviewproj",matrix.set(camera.combined).mul(body));
		shader.setUniformMatrix("modelview",matrix.set(camera.view).mul(body));
		shader.setUniformi("uEmissiveMode",10);
		mesh.render(shader,GL20.GL_TRIANGLES);
		shader.setUniformi("uEmissiveMode",3);
	}

	/** Brightness 0..1 of a light: a quick rise, a short hold, then a fade before the other side fires. */
	static float strobe(float clock, float offset) {
		float t = clock/CYCLE+offset;
		t -= (float)Math.floor(t);
		return Math.min(1,t/.05f)*(t < .34f ? 1 : (float)Math.exp((.34f-t)*18));
	}

	/** Adds the halos and the light on the road. Draw after every opaque model. */
	void renderGlow(ShaderProgram shader, Camera camera, OutlawRace.Rival police) {
		if (camera.position.dst(police.x,2,police.z) > 420 || !camera.frustum.sphereInFrustum(police.x,2,police.z,18)) return;
		ground.setToTranslation(police.x,0,police.z).rotate(0,1,0,police.yaw);
		Gdx.gl.glDepthMask(false);
		Gdx.gl.glBlendFunc(GL20.GL_ONE,GL20.GL_ONE);
		shader.setUniformi("uEmissiveMode",11);
		shader.setUniformMatrix("modelviewproj",camera.projection);
		shader.setUniformMatrix("modelview",matrix.set(camera.view).mul(ground));
		glow.render(shader,GL20.GL_TRIANGLES,12,12);
		shader.setUniformMatrix("modelview",matrix.set(camera.view).mul(ground).rotate(0,0,1,police.lean));
		glow.render(shader,GL20.GL_TRIANGLES,0,12);
		shader.setUniformi("uEmissiveMode",3);
		Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA);
		Gdx.gl.glDepthMask(true);
	}

	@Override public void dispose() {
		mesh.dispose();
		glow.dispose();
	}
}
