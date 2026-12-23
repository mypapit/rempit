/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;

/** The real rider and bike models turning on the spot, drawn into a texture for the menus. */
final class RiderPreview implements Disposable {
	/** Starts behind the rider, the side seen while riding. */
	private static final float START_ANGLE = 215f;

	private final PerspectiveCamera camera = new PerspectiveCamera(34f, 1f, 1f);
	final TextureRegion region = new TextureRegion();
	private final Rider rider = new Rider(null);
	private Motorcycle bike;
	private FrameBuffer buffer;
	private float angle = START_ANGLE;

	void resize(int width, int height) {
		if (buffer != null && buffer.getWidth() == width && buffer.getHeight() == height) return;
		dispose();
		buffer = new FrameBuffer(Pixmap.Format.RGBA8888, width, height, true);
		Texture texture = buffer.getColorBufferTexture();
		texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
		region.setRegion(texture);
		region.flip(false, true);
		camera.viewportWidth = width;
		camera.viewportHeight = height;
	}

	void reset() {
		angle = START_ANGLE;
	}

	void turn(float degrees) {
		angle += degrees;
	}

	/** Call outside any batch or framebuffer. */
	void render(ShaderProgram shader, RiderOutfit outfit, ConfigHelper.BikeClass bikeClass) {
		if (buffer == null || shader == null) return;
		if (bike == null || bike.getBikeClass() != bikeClass) {
			bike = new MainMotorcycle(null, new NoInput(), bikeClass);
			bike.rider = rider;
			rider.motorcycle = bike;
		}
		rider.outfit = outfit;
		double a = Math.toRadians(angle);
		camera.position.set((float) Math.sin(a) * 10.5f, 4.6f, (float) Math.cos(a) * 10.5f);
		camera.up.set(0, 1, 0);
		camera.direction.set(-camera.position.x, 2.35f - camera.position.y, -camera.position.z).nor();
		camera.update();

		buffer.begin();
		Gdx.gl.glClearColor(.09f, .08f, .19f, 1f);
		Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
		Gdx.gl.glEnable(GL20.GL_CULL_FACE);
		Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
		Gdx.gl.glEnable(GL20.GL_BLEND);
		Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		shader.begin();
		shader.setUniformf("uGhost", 0f);
		shader.setUniformf("uNightFactor", 0f);
		shader.setUniformf("uFogDensity", 0f);
		shader.setUniformi("isNoLightEffect", 0);
		shader.setUniformi("uEmissiveMode", 3);
		rider.render(shader, camera);
		bike.render(shader, camera);
		shader.setUniformi("uEmissiveMode", 0);
		shader.end();
		Gdx.gl.glDisable(GL20.GL_CULL_FACE);
		Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
		Gdx.gl.glDisable(GL20.GL_BLEND);
		buffer.end();
	}

	@Override
	public void dispose() {
		if (buffer != null) buffer.dispose();
		buffer = null;
	}

	private static final class NoInput implements IMotorcycleInputMeters {
		@Override public float getEngineAndBrakeMeter() { return 0; }
		@Override public float getCounterSteeringMeter() { return 0; }
		@Override public float getLeanMeter() { return 0; }
		@Override public void setMotorcycle(Motorcycle motorcycle) { }
	}
}
