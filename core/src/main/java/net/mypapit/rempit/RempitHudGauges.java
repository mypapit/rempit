/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.utils.Align;

/** Arcade HUD gauges drawn with a white pixel: segmented rev bar with gear, and combo meter. */
public final class RempitHudGauges {
	private RempitHudGauges() {
	}

	/** Segmented neon rev bar with the current gear number. Shift light flashes near the top. */
	public static final class TachBar extends Actor {
		private static final int SEGMENTS = 14;
		private final TextureRegion white;
		private final BitmapFont font;
		private final GlyphLayout layout = new GlyphLayout();
		private final Color tmp = new Color();
		private float rev = 0;
		private float shownRev = 0;
		private int gear = 1;
		private String gearText = "1";
		boolean reducedMotion;
		private float flashT = 0;

		public TachBar(TextureRegion white, BitmapFont font) {
			this.white = white;
			this.font = font;
			setTouchable(Touchable.disabled);
		}

		public void setState(int gear, float revFraction) {
			if (this.gear != gear) gearText = Integer.toString(gear);
			this.gear = gear;
			this.rev = Math.max(0f, Math.min(1f, revFraction));
		}

		@Override
		public void act(float delta) {
			super.act(delta);
			shownRev += (rev - shownRev) * Math.min(1f, delta * 18f);
			flashT += delta;
		}

		@Override
		public void draw(Batch batch, float parentAlpha) {
			float x = getX(), y = getY(), w = getWidth(), h = getHeight();
			float gearBox = h * 1.25f;
			float barX = x + gearBox + h * 0.25f;
			float barW = w - gearBox - h * 0.25f;
			float gap = Math.max(1f, barW * 0.012f);
			float segW = (barW - gap * (SEGMENTS - 1)) / SEGMENTS;
			int lit = Math.round(shownRev * SEGMENTS);
			boolean shift = shownRev >= 0.92f && gear < MotorcycleSFX.getGearCount();
			boolean flashOn = reducedMotion || !shift || ((int) (flashT * 12f) % 2 == 0);

			// gear plate
			tmp.set(0.03f, 0.02f, 0.08f, 0.78f * parentAlpha);
			batch.setColor(tmp);
			batch.draw(white, x, y - h * 0.15f, gearBox, h * 1.3f);
			tmp.set(RempitUiTheme.NEON_CYAN);
			tmp.a = parentAlpha;
			batch.setColor(tmp);
			batch.draw(white, x, y - h * 0.15f, gearBox, Math.max(2f, h * 0.08f));

			for (int i = 0; i < SEGMENTS; i++) {
				float t = i / (float) (SEGMENTS - 1);
				segmentColor(t, tmp);
				boolean on = i < lit;
				if (!on) {
					tmp.r *= 0.18f;
					tmp.g *= 0.18f;
					tmp.b *= 0.22f;
					tmp.a = 0.55f;
				} else if (shift && !flashOn) {
					tmp.set(1f, 1f, 1f, 0.9f);
				}
				tmp.a *= parentAlpha;
				batch.setColor(tmp);
				float segH = h * (0.55f + 0.45f * t);
				batch.draw(white, barX + i * (segW + gap), y, segW, segH);
			}
			batch.setColor(Color.WHITE);

			float oldSx = font.getData().scaleX, oldSy = font.getData().scaleY;
			float baseLine = font.getLineHeight() / oldSy;
			font.getData().setScale(h / baseLine * 1.15f);
			layout.setText(font, gearText, shift && !flashOn ? RempitUiTheme.NEON_MAGENTA : Color.WHITE,
					gearBox, Align.center, false);
			font.draw(batch, layout, x, y + h * 0.5f + layout.height * 0.5f);
			font.getData().setScale(oldSx, oldSy);
		}

		private static void segmentColor(float t, Color out) {
			if (t < 0.6f) {
				out.set(RempitUiTheme.NEON_CYAN).lerp(RempitUiTheme.NEON_LIME, t / 0.6f);
			} else if (t < 0.85f) {
				out.set(RempitUiTheme.NEON_YELLOW);
			} else {
				out.set(RempitUiTheme.NEON_MAGENTA);
			}
		}
	}

	/** "x3 COMBO +450" with a draining window bar. Hidden when no chain is open. */
	public static final class ComboMeter extends Actor {
		private final TextureRegion white;
		private final BitmapFont font;
		private final GlyphLayout layout = new GlyphLayout();
		private final Color tmp = new Color();
		private int multiplier = 1;
		private int pending = 0;
		private float window = 0;
		private float alpha = 0;
		private float pulse = 0;
		private String text = "";
		boolean reducedMotion;

		/** font should be the outlined hero font so the combo pops over the road. */
		public ComboMeter(TextureRegion white, BitmapFont font) {
			this.white = white;
			this.font = font;
			setTouchable(Touchable.disabled);
		}

		boolean isShowing() { return alphaTarget > 0 || alpha >= .02f; }

		public void setState(StuntCombo combo) {
			boolean show = combo.getChain() > 0 || (combo.isStuntActive() && combo.getPending() > 0);
			if (multiplier < combo.getMultiplier() && !reducedMotion) pulse = 1f;
			if (multiplier != combo.getMultiplier() || pending != combo.getPending() || text.isEmpty()) {
				multiplier = combo.getMultiplier();
				pending = combo.getPending();
				text = (multiplier >= 2 ? "x" + multiplier + " COMBO  " : "COMBO  ") + "+" + pending;
			}
			window = combo.getWindowFraction();
			if (reducedMotion) pulse = 0;
			alphaTarget = show ? 1f : 0f;
		}

		private float alphaTarget = 0;

		@Override
		public void act(float delta) {
			super.act(delta);
			alpha += (alphaTarget - alpha) * Math.min(1f, delta * 10f);
			pulse = Math.max(0f, pulse - delta * 3f);
		}

		@Override
		public void draw(Batch batch, float parentAlpha) {
			float a = alpha * parentAlpha;
			if (a < 0.02f) return;
			float x = getX(), y = getY(), w = getWidth(), h = getHeight();
			Color accent = multiplier >= 4 ? RempitUiTheme.NEON_MAGENTA
					: multiplier >= 2 ? RempitUiTheme.NEON_YELLOW : RempitUiTheme.NEON_CYAN;

			float oldSx = font.getData().scaleX, oldSy = font.getData().scaleY;
			float baseLine = font.getLineHeight() / oldSy;
			float scale = h * 0.62f / baseLine * (1f + pulse * 0.25f);
			font.getData().setScale(scale);
			tmp.set(accent);
			tmp.a = a;
			layout.setText(font, text, tmp, w, Align.center, false);
			font.draw(batch, layout, x, y + h * 0.95f);
			font.getData().setScale(oldSx, oldSy);

			float barH = Math.max(3f, h * 0.12f);
			float barW = w * 0.55f;
			float bx = x + (w - barW) * 0.5f;
			tmp.set(0.05f, 0.04f, 0.12f, 0.7f * a);
			batch.setColor(tmp);
			batch.draw(white, bx, y, barW, barH);
			tmp.set(accent);
			tmp.a = a;
			batch.setColor(tmp);
			batch.draw(white, bx, y, barW * window, barH);
			batch.setColor(Color.WHITE);
		}
	}
}
