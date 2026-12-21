/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;

/**
 * Floating thumb stick in the style of mobile sandbox games: touch anywhere inside the
 * zone and the stick base appears under the thumb. Dragging sideways steers. Optionally,
 * pushing up past a threshold opens the throttle and pulling down brakes, so the bike can
 * be ridden with one thumb. Releasing returns the stick to its resting hint position.
 */
public class FloatingStick extends Actor {
	/** Fraction of the radius ignored around the centre. */
	public static final float DEAD_ZONE = 0.12f;
	/** Vertical deflection needed for throttle (up) or brake (down). */
	public static final float PEDAL_THRESHOLD = 0.45f;

	private static Texture baseTexture;
	private static Texture knobTexture;

	public static void initResource() {
		baseTexture = createRing(256, 0.10f);
		knobTexture = createKnob(128);
	}

	public static void disposeResource() {
		if (baseTexture != null) { baseTexture.dispose(); baseTexture = null; }
		if (knobTexture != null) { knobTexture.dispose(); knobTexture = null; }
	}

	private static Texture createRing(int size, float thickness) {
		Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
		pm.setBlending(Pixmap.Blending.None);
		float c = (size - 1) * 0.5f;
		float outer = size * 0.5f - 2f;
		float inner = outer * (1f - thickness);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				float d = (float) Math.hypot(x - c, y - c);
				float a;
				if (d > outer + 1f) a = 0f;
				else if (d >= inner) a = Math.min(1f, outer + 1f - d) * Math.min(1f, d - inner + 1f);
				else a = 0.22f * (d / inner); // faint filled disc, darker at the centre
				pm.drawPixel(x, y, Color.rgba8888(0.16f, 0.90f, 1f, Math.max(0f, Math.min(1f, a))));
			}
		}
		Texture t = new Texture(pm, true);
		t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
		pm.dispose();
		return t;
	}

	private static Texture createKnob(int size) {
		Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
		pm.setBlending(Pixmap.Blending.None);
		float c = (size - 1) * 0.5f;
		float r = size * 0.5f - 2f;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				float d = (float) Math.hypot(x - c, y - c);
				float a = Math.max(0f, Math.min(1f, r + 1f - d));
				float rim = d > r * 0.82f ? 1f : 0f;
				float shade = 1f - 0.35f * (d / r);
				float red = rim > 0 ? 1f : 1f * shade;
				float green = rim > 0 ? 1f : 0.24f * shade;
				float blue = rim > 0 ? 1f : 0.78f * shade;
				pm.drawPixel(x, y, Color.rgba8888(red, green, blue, a * 0.95f));
			}
		}
		Texture t = new Texture(pm, true);
		t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
		pm.dispose();
		return t;
	}

	/** Pure stick maths, kept separate so it can be unit tested without a GL context. */
	public static final class Reading {
		public float x;
		public float y;
		/** Steering response curve. 1 = linear; higher = gentler near the centre. */
		public float steerExpo = 1f;

		/**
		 * Converts a thumb offset from the stick centre into -1..1 axes. The knob is clamped
		 * to the radius, a dead zone removes jitter near the centre, and the remaining
		 * range is rescaled so full deflection still reaches 1.
		 */
		public Reading set(float dx, float dy, float radius) {
			float len = (float) Math.hypot(dx, dy);
			if (radius <= 0f || len <= 0f) {
				x = 0f;
				y = 0f;
				return this;
			}
			float clamped = Math.min(len, radius) / radius;
			float scaled = clamped <= DEAD_ZONE ? 0f : (clamped - DEAD_ZONE) / (1f - DEAD_ZONE);
			x = dx / len * scaled;
			y = dy / len * scaled;
			if (steerExpo != 1f && x != 0f) {
				x = Math.signum(x) * (float) Math.pow(Math.abs(x), steerExpo);
			}
			return this;
		}

		public boolean throttle() {
			return y >= PEDAL_THRESHOLD;
		}

		public boolean brake() {
			return y <= -PEDAL_THRESHOLD;
		}
	}

	private final Reading reading = new Reading();
	private int activePointer = -1;
	private float centerX, centerY, originX, originY;
	private boolean mirrored;
	private float knobX, knobY;
	private float restX, restY;
	private float radius = 100f;
	private float baseRadius = 100f;
	private boolean pedals = true;
	private int sensitivity = ConfigHelper.STICK_SENSITIVITY_DEFAULT;

	/** Steering curve exponent for a sensitivity level: 1 -> 2.4 (very gentle), 10 -> 1.0 (linear). */
	public static float expoFor(int level) {
		float t = (ConfigHelper.clampStickSensitivity(level) - 1) / 9f;
		return 2.4f - 1.4f * t;
	}

	/** Thumb travel multiplier for a sensitivity level: low sensitivity needs a longer push. */
	public static float radiusScaleFor(int level) {
		float t = (ConfigHelper.clampStickSensitivity(level) - 1) / 9f;
		return 1.35f - 0.45f * t;
	}

	public void setSensitivity(int level) {
		sensitivity = ConfigHelper.clampStickSensitivity(level);
		reading.steerExpo = expoFor(sensitivity);
		radius = baseRadius * radiusScaleFor(sensitivity);
		restX = mirrored ? getWidth() - radius * 1.25f : radius * 1.25f;
		restY = radius * 1.25f;
		if (!isActive()) release();
	}

	public FloatingStick() {
		addListener(new InputListener() {
			@Override
			public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
				if (activePointer != -1) return false;
				activePointer = pointer;
				// The drawing may move inwards near an edge. The input origin stays under the finger.
				originX = x;
				originY = y;
				centerX = Math.max(radius, Math.min(getWidth() - radius, x));
				centerY = Math.max(radius, Math.min(getHeight() - radius, y));
				moveKnob(x, y);
				return true;
			}

			@Override
			public void touchDragged(InputEvent event, float x, float y, int pointer) {
				if (pointer == activePointer) moveKnob(x, y);
			}

			@Override
			public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
				if (pointer == activePointer) release();
			}
		});
	}

	private void moveKnob(float x, float y) {
		float dx = x - originX;
		float dy = pedals ? y - originY : 0;
		reading.set(dx, dy, radius);
		float len = (float) Math.hypot(dx, dy);
		if (len > radius) {
			dx = dx / len * radius;
			dy = dy / len * radius;
		}
		knobX = centerX + dx;
		knobY = centerY + dy;
	}

	public void release() {
		activePointer = -1;
		reading.set(0f, 0f, radius);
		centerX = knobX = restX;
		centerY = knobY = restY;
	}

	/** Lays out the touch zone and the resting hint position. Coordinates are stage units. */
	public void layout(float zoneX, float zoneY, float zoneW, float zoneH, float stickRadius, boolean mirrored) {
		this.mirrored = mirrored;
		setBounds(zoneX, zoneY, zoneW, zoneH);
		baseRadius = stickRadius;
		activePointer = -1;
		setSensitivity(sensitivity);
	}

	public void setPedalsEnabled(boolean pedals) {
		this.pedals = pedals;
	}

	public float getSteer() {
		return reading.x;
	}

	public boolean isThrottle() {
		return pedals && reading.throttle();
	}

	public boolean isBrake() {
		return pedals && reading.brake();
	}

	public boolean isActive() {
		return activePointer != -1;
	}

	@Override
	public void draw(Batch batch, float parentAlpha) {
		if (baseTexture == null) return;
		Color c = getColor();
		float alpha = (isActive() ? 0.85f : 0.35f) * c.a * parentAlpha;
		float ox = getX(), oy = getY();
		batch.setColor(1f, 1f, 1f, alpha);
		batch.draw(baseTexture, ox + centerX - radius, oy + centerY - radius, radius * 2f, radius * 2f);
		float kr = radius * 0.42f;
		batch.setColor(1f, 1f, 1f, Math.min(1f, alpha * 1.15f));
		batch.draw(knobTexture, ox + knobX - kr, oy + knobY - kr, kr * 2f, kr * 2f);
		batch.setColor(Color.WHITE);
	}
}
