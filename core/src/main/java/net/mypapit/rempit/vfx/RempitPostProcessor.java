/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.vfx;

import java.nio.IntBuffer;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.Texture.TextureWrap;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer.FrameBufferBuilder;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.Disposable;
import com.crashinvaders.vfx.VfxManager;
import com.crashinvaders.vfx.VfxRenderContext;
import com.crashinvaders.vfx.effects.BloomEffect;
import com.crashinvaders.vfx.effects.ChainVfxEffect;
import com.crashinvaders.vfx.effects.CompositeVfxEffect;
import com.crashinvaders.vfx.effects.FxaaEffect;
import com.crashinvaders.vfx.effects.GaussianBlurEffect;
import com.crashinvaders.vfx.effects.GaussianBlurEffect.BlurType;
import com.crashinvaders.vfx.effects.util.CopyEffect;
import com.crashinvaders.vfx.effects.util.MixEffect;
import com.crashinvaders.vfx.effects.util.MixEffect.Method;
import com.crashinvaders.vfx.framebuffer.VfxFrameBuffer;
import com.crashinvaders.vfx.framebuffer.VfxFrameBufferQueue;
import com.crashinvaders.vfx.framebuffer.VfxPingPongWrapper;

import net.mypapit.rempit.ConfigHelper;
import net.mypapit.rempit.ConfigHelper.EffectsQuality;

/**
 * GLES 3.0 MRT scene target + gdx-vfx post-processing pipeline
 * (selective emissive glow, bloom, speed-driven motion blur, and FXAA).
 */
public class RempitPostProcessor implements Disposable {
	private static final IntBuffer DRAW_BUFFERS_2 = BufferUtils.newIntBuffer(2);
	private static final IntBuffer DRAW_BUFFERS_1 = BufferUtils.newIntBuffer(1);

	static {
		DRAW_BUFFERS_2.put(GL30.GL_COLOR_ATTACHMENT0);
		DRAW_BUFFERS_2.put(GL30.GL_COLOR_ATTACHMENT1);
		DRAW_BUFFERS_2.flip();
		DRAW_BUFFERS_1.put(GL30.GL_COLOR_ATTACHMENT0);
		DRAW_BUFFERS_1.flip();
	}

	private static final String QUAD_VERT =
			"#version 300 es\n"
			+ "in vec4 a_position;\n"
			+ "in vec2 a_texCoord0;\n"
			+ "out vec2 v_texCoord0;\n"
			+ "void main() {\n"
			+ "  v_texCoord0 = a_texCoord0;\n"
			+ "  gl_Position = a_position;\n"
			+ "}\n";

	private static final String COPY_FRAG =
			"#version 300 es\n"
			+ "precision mediump float;\n"
			+ "in vec2 v_texCoord0;\n"
			+ "uniform sampler2D u_texture0;\n"
			+ "out vec4 fragColor;\n"
			+ "void main() {\n"
			+ "  fragColor = texture(u_texture0, v_texCoord0);\n"
			+ "}\n";

	private static final String ADD_GLOW_FRAG =
			"#version 300 es\n"
			+ "precision mediump float;\n"
			+ "in vec2 v_texCoord0;\n"
			+ "uniform sampler2D u_scene;\n"
			+ "uniform sampler2D u_glow;\n"
			+ "uniform float u_intensity;\n"
			+ "out vec4 fragColor;\n"
			+ "void main() {\n"
			+ "  vec4 base = texture(u_scene, v_texCoord0);\n"
			+ "  vec3 glow = texture(u_glow, v_texCoord0).rgb * u_intensity;\n"
			+ "  vec3 combined = base.rgb + glow;\n"
			+ "  // Soft highlight compression so bright emissives keep color\n"
			+ "  combined = combined / (1.0 + max(vec3(0.0), combined - 0.85) * 0.35);\n"
			+ "  fragColor = vec4(clamp(combined, 0.0, 1.0), base.a);\n"
			+ "}\n";

	private FrameBuffer sceneFbo;
	private Texture sceneColorTex;
	private Texture sceneEmissiveTex;

	private final VfxManager vfxManager;
	private final SelectiveGlowEffect selectiveGlowEffect;
	private final BloomEffect bloomEffect;
	private final SpeedMotionBlurEffect speedMotionBlurEffect;
	private final FxaaEffect fxaaEffect;
	private final ShaderProgram blitShader;
	private final ShaderProgram sunShader;
	private final Vector3 projectedSun = new Vector3();
	private final Mesh quadMesh;

	private int screenWidth = 1;
	private int screenHeight = 1;
	private int scaledWidth = -1;
	private int scaledHeight = -1;

	public RempitPostProcessor() {
		sunShader = compile(Gdx.files.internal("data/shader.sun.vertex.txt").readString(),
				Gdx.files.internal("data/shader.sun.fragment.txt").readString(), "Pesisir flare");
		blitShader = compile(QUAD_VERT, COPY_FRAG, "rempit blit");
		quadMesh = new Mesh(true, 4, 4,
				new VertexAttribute(Usage.Position, 3, "a_position"),
				new VertexAttribute(Usage.TextureCoordinates, 2, "a_texCoord0"));
		quadMesh.setVertices(new float[] {
				1, 1, 0, 1, 1,
				-1, 1, 0, 0, 1,
				1, -1, 0, 1, 0,
				-1, -1, 0, 0, 0
		});
		quadMesh.setIndices(new short[] { 0, 1, 2, 3 });

		vfxManager = new VfxManager(Format.RGBA8888);
		selectiveGlowEffect = new SelectiveGlowEffect(quadMesh, blitShader);
		bloomEffect = new BloomEffect();
		speedMotionBlurEffect = new SpeedMotionBlurEffect(Format.RGBA8888, Method.MIX, 0f);
		fxaaEffect = new FxaaEffect();

		vfxManager.addEffect(selectiveGlowEffect, 0);
		vfxManager.addEffect(bloomEffect, 1);
		vfxManager.addEffect(speedMotionBlurEffect, 2);
		vfxManager.addEffect(fxaaEffect, 3);
	}

	private static ShaderProgram compile(String vert, String frag, String name) {
		ShaderProgram sp = new ShaderProgram(vert, frag);
		if (!sp.isCompiled()) {
			throw new IllegalStateException(name + " shader compile failed: " + sp.getLog());
		}
		return sp;
	}

	public void resize(int width, int height) {
		this.screenWidth = Math.max(1, width);
		this.screenHeight = Math.max(1, height);
		float scale = ConfigHelper.getResolutionReduction();
		int fbW = Math.max(1, Math.round(this.screenWidth * scale));
		int fbH = Math.max(1, Math.round(this.screenHeight * scale));

		if (sceneFbo == null || fbW != scaledWidth || fbH != scaledHeight) {
			scaledWidth = fbW;
			scaledHeight = fbH;
			if (sceneFbo != null) {
				sceneFbo.dispose();
			}
			FrameBufferBuilder builder = new FrameBufferBuilder(fbW, fbH);
			builder.addColorTextureAttachment(GL30.GL_RGBA8, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE);
			builder.addColorTextureAttachment(GL30.GL_RGBA8, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE);
			builder.addDepthRenderBuffer(GL30.GL_DEPTH_COMPONENT24);
			sceneFbo = builder.build();

			sceneColorTex = sceneFbo.getTextureAttachments().get(0);
			sceneEmissiveTex = sceneFbo.getTextureAttachments().get(1);
			configureTexture(sceneColorTex);
			configureTexture(sceneEmissiveTex);

			vfxManager.resize(fbW, fbH);
			selectiveGlowEffect.setEmissiveTexture(sceneEmissiveTex);
		}
		syncSettings();
	}

	private static void configureTexture(Texture tex) {
		tex.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		tex.setWrap(TextureWrap.ClampToEdge, TextureWrap.ClampToEdge);
	}

	/** Re-reads ConfigHelper settings and updates quality, toggles, and resolution if changed. */
	public void syncSettings() {
		float scale = ConfigHelper.getResolutionReduction();
		int desiredW = Math.max(1, Math.round(screenWidth * scale));
		int desiredH = Math.max(1, Math.round(screenHeight * scale));
		if (sceneFbo != null && (desiredW != scaledWidth || desiredH != scaledHeight)) {
			resize(screenWidth, screenHeight);
			return;
		}

		EffectsQuality q = ConfigHelper.getEffectsQuality();
		boolean bloomOn = ConfigHelper.turnOnBloomEffect();
		boolean blurOn = ConfigHelper.isEffectiveMotionBlurEnabled();
		boolean aaOn = ConfigHelper.turnOnAntiAliasing();

		selectiveGlowEffect.setDisabled(!bloomOn);
		selectiveGlowEffect.setBlurPasses(q.blurPasses);
		selectiveGlowEffect.setIntensity(ConfigHelper.getRideTime() == ConfigHelper.RideTime.NIGHT ? 1.15f : 0.70f);

		boolean extraPeakBloom = bloomOn && q == EffectsQuality.HIGH;
		bloomEffect.setDisabled(!extraPeakBloom);
		bloomEffect.setBlurPasses(q.blurPasses);
		bloomEffect.setThreshold(0.84f);
		bloomEffect.setBaseIntensity(1.0f);
		bloomEffect.setBloomIntensity(extraPeakBloom ? (ConfigHelper.getRideTime() == ConfigHelper.RideTime.NIGHT ? 0.55f : 0.35f) : 0f);

		speedMotionBlurEffect.setDisabled(!blurOn);
		if (!blurOn) {
			speedMotionBlurEffect.resetHistory();
		}
		fxaaEffect.setDisabled(!aaOn);
	}

	public void resetTemporalHistory() {
		vfxManager.cleanUpBuffers();
		speedMotionBlurEffect.resetHistory();
	}

	public void beginScene() {
		sceneFbo.begin();
		if (Gdx.gl30 != null) {
			Gdx.gl30.glDrawBuffers(2, DRAW_BUFFERS_2);
		}
		Gdx.gl20.glClearColor(0f, 0f, 0f, 1f);
		Gdx.gl20.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
	}

	/** Restricts forward transparent particles/decals to Attachment 0 so Attachment 1 stays selective. */
	public void beginForwardTransparentPass() {
		if (Gdx.gl30 != null) {
			Gdx.gl30.glDrawBuffers(1, DRAW_BUFFERS_1);
		}
	}

	public void endSceneAndRenderToScreen(float delta, float speedKmh) {
		if (Gdx.gl30 != null) {
			Gdx.gl30.glDrawBuffers(1, DRAW_BUFFERS_1);
		}
		sceneFbo.end();

		Gdx.gl20.glDisable(GL20.GL_CULL_FACE);
		Gdx.gl20.glDisable(GL20.GL_DEPTH_TEST);
		Gdx.gl20.glDisable(GL20.GL_BLEND);

		if (vfxManager.anyEnabledEffects()) {
			if (ConfigHelper.isEffectiveMotionBlurEnabled()) {
				float speedT = MathUtils.clamp((speedKmh - 90f) / 150f, 0f, 1f);
				float mix = speedT * ConfigHelper.getEffectsQuality().maxMotionBlur;
				speedMotionBlurEffect.setMixFactor(mix);
			} else {
				speedMotionBlurEffect.setMixFactor(0f);
			}
			vfxManager.useAsInput(sceneColorTex);
			vfxManager.update(delta);
			vfxManager.applyEffects();
			vfxManager.renderToScreen(0, 0, screenWidth, screenHeight);
		} else {
			Gdx.gl20.glViewport(0, 0, screenWidth, screenHeight);
			blitShader.begin();
			sceneColorTex.bind(0);
			blitShader.setUniformi("u_texture0", 0);
			quadMesh.render(blitShader, GL20.GL_TRIANGLE_STRIP);
			blitShader.end();
		}
	}

	/** Composite after motion blur, before the HUD. The light rotates with the camera. */
	public void renderSunFlare(Vector3 sunView, Matrix4 projection) {
		if (sunView.z >= -0.01f) return;
		projectedSun.set(sunView).prj(projection);
		if (Math.abs(projectedSun.x) >= 1f || Math.abs(projectedSun.y) >= 1f) return;
		Gdx.gl.glViewport(0, 0, screenWidth, screenHeight);
		Gdx.gl.glEnable(GL20.GL_BLEND);
		Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE);
		sunShader.begin();
		sceneEmissiveTex.bind(0);
		sunShader.setUniformi("u_emissive", 0);
		sunShader.setUniformf("u_sun", projectedSun.x * .5f + .5f, projectedSun.y * .5f + .5f);
		sunShader.setUniformf("u_aspect", screenWidth / (float) screenHeight);
		quadMesh.render(sunShader, GL20.GL_TRIANGLE_STRIP);
		sunShader.end();
		Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		Gdx.gl.glDisable(GL20.GL_BLEND);
	}

	@Override
	public void dispose() {
		if (sceneFbo != null) {
			sceneFbo.dispose();
			sceneFbo = null;
		}
		vfxManager.dispose();
		selectiveGlowEffect.dispose();
		bloomEffect.dispose();
		speedMotionBlurEffect.dispose();
		fxaaEffect.dispose();
		sunShader.dispose();
		blitShader.dispose();
		quadMesh.dispose();
	}

	private static final class SelectiveGlowEffect extends CompositeVfxEffect implements ChainVfxEffect {
		private final Mesh quad;
		private final ShaderProgram copyShader;
		private final ShaderProgram addShader;
		private final GaussianBlurEffect gaussianBlur;
		private final VfxFrameBuffer blurPing;
		private final VfxFrameBuffer blurPong;
		private final VfxPingPongWrapper blurWrapper;

		private Texture emissiveTexture;
		private float intensity = 0.85f;
		private int blurW = 1;
		private int blurH = 1;

		SelectiveGlowEffect(Mesh quad, ShaderProgram copyShader) {
			this.quad = quad;
			this.copyShader = copyShader;
			this.addShader = compile(QUAD_VERT, ADD_GLOW_FRAG, "rempit selective glow");
			this.gaussianBlur = register(new GaussianBlurEffect(BlurType.Gaussian5x5b));
			this.gaussianBlur.setAmount(1.6f);
			this.gaussianBlur.setPasses(2);
			this.blurPing = new VfxFrameBuffer(Format.RGBA8888);
			this.blurPong = new VfxFrameBuffer(Format.RGBA8888);
			this.blurWrapper = new VfxPingPongWrapper(blurPing, blurPong);
		}

		void setEmissiveTexture(Texture emissiveTexture) {
			this.emissiveTexture = emissiveTexture;
		}

		void setBlurPasses(int passes) {
			gaussianBlur.setPasses(Math.max(1, passes));
		}

		void setIntensity(float intensity) {
			this.intensity = intensity;
		}

		@Override
		public void resize(int width, int height) {
			blurW = Math.max(1, width / 4);
			blurH = Math.max(1, height / 4);
			blurPing.initialize(blurW, blurH);
			blurPong.initialize(blurW, blurH);
			blurPing.getTexture().setFilter(TextureFilter.Linear, TextureFilter.Linear);
			blurPong.getTexture().setFilter(TextureFilter.Linear, TextureFilter.Linear);
			gaussianBlur.resize(blurW, blurH);
			rebind();
		}

		@Override
		public void rebind() {
			super.rebind();
			gaussianBlur.rebind();
		}

		@Override
		public void render(VfxRenderContext context, VfxPingPongWrapper buffers) {
			if (emissiveTexture == null) {
				buffers.swap();
				return;
			}
			buffers.end();

			// Copy selective emissive MRT attachment into quarter-res ping buffer.
			VfxFrameBuffer blurSrc = blurWrapper.getSrcBuffer();
			blurSrc.begin();
			Gdx.gl20.glClearColor(0f, 0f, 0f, 1f);
			Gdx.gl20.glClear(GL20.GL_COLOR_BUFFER_BIT);
			copyShader.begin();
			emissiveTexture.bind(0);
			copyShader.setUniformi("u_texture0", 0);
			quad.render(copyShader, GL20.GL_TRIANGLE_STRIP);
			copyShader.end();
			blurSrc.end();

			// Blur selective emissives in quarter-res ping-pong buffers (result lands in dst).
			blurWrapper.begin();
			gaussianBlur.render(context, blurWrapper);
			blurWrapper.end();

			// Resume VfxManager ping-pong target and composite scene + blurred emissives.
			buffers.begin();
			addShader.begin();
			buffers.getSrcTexture().bind(0);
			addShader.setUniformi("u_scene", 0);
			blurWrapper.getDstTexture().bind(1);
			addShader.setUniformi("u_glow", 1);
			addShader.setUniformf("u_intensity", intensity);
			quad.render(addShader, GL20.GL_TRIANGLE_STRIP);
			addShader.end();
		}

		@Override
		public void dispose() {
			super.dispose();
			blurPing.dispose();
			blurPong.dispose();
			addShader.dispose();
		}
	}

	private static final class SpeedMotionBlurEffect extends CompositeVfxEffect implements ChainVfxEffect {
		private final MixEffect mixFilter;
		private final CopyEffect copyFilter;
		private final VfxFrameBufferQueue localBuffer;
		private boolean firstFrameRendered = false;
		private float mixFactor;

		SpeedMotionBlurEffect(Format format, Method method, float initialMix) {
			this.mixFilter = register(new MixEffect(method));
			this.mixFactor = initialMix;
			this.mixFilter.setMixFactor(initialMix);
			this.copyFilter = register(new CopyEffect());
			this.localBuffer = new VfxFrameBufferQueue(format, 1);
		}

		void setMixFactor(float mixFactor) {
			this.mixFactor = MathUtils.clamp(mixFactor, 0f, 0.75f);
			this.mixFilter.setMixFactor(this.mixFactor);
		}

		void resetHistory() {
			this.firstFrameRendered = false;
		}

		@Override
		public void resize(int width, int height) {
			super.resize(width, height);
			localBuffer.resize(width, height);
			firstFrameRendered = false;
		}

		@Override
		public void rebind() {
			super.rebind();
			localBuffer.rebind();
		}

		@Override
		public void render(VfxRenderContext context, VfxPingPongWrapper buffers) {
			VfxFrameBuffer prevBuf = localBuffer.changeToNext();
			if (!firstFrameRendered || mixFactor <= 0.005f) {
				copyFilter.render(context, buffers.getSrcBuffer(), prevBuf);
				buffers.swap();
				firstFrameRendered = true;
				return;
			}
			mixFilter.render(context, buffers.getSrcBuffer(), prevBuf, buffers.getDstBuffer());
			copyFilter.render(context, buffers.getDstBuffer(), prevBuf);
		}

		@Override
		public void dispose() {
			super.dispose();
			localBuffer.dispose();
		}
	}
}
