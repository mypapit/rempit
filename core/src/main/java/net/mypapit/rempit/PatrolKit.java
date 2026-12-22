package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.utils.MeshBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

/** A single draw for the patrol bike's panniers, reflective bands and light bar. */
final class PatrolKit implements Disposable {
	private final Mesh mesh;
	private final Matrix4 matrix = new Matrix4();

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
	}

	void render(ShaderProgram shader, Camera camera, Matrix4 body) {
		shader.setUniformMatrix("modelviewproj",matrix.set(camera.combined).mul(body));
		shader.setUniformMatrix("modelview",matrix.set(camera.view).mul(body));
		shader.setUniformi("uEmissiveMode",10);
		mesh.render(shader,GL20.GL_TRIANGLES);
		shader.setUniformi("uEmissiveMode",3);
	}

	@Override public void dispose() { mesh.dispose(); }
}
