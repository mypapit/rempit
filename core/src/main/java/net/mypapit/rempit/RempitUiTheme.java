/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

/**
 * Arcade neon theme for Rempit!: dark indigo panels with glowing cyan and magenta borders,
 * hot pink-to-orange primary buttons, outlined Roboto display type and spring motion.
 */
public class RempitUiTheme {
	/** Arcade neon accents used across menus and HUD. */
	public static final Color NEON_CYAN = new Color(0.10f, 0.93f, 1.00f, 1f);
	public static final Color NEON_MAGENTA = new Color(1.00f, 0.20f, 0.78f, 1f);
	public static final Color NEON_YELLOW = new Color(1.00f, 0.86f, 0.18f, 1f);
	public static final Color NEON_LIME = new Color(0.55f, 1.00f, 0.30f, 1f);
	public static final Color NEON_ORANGE = new Color(1.00f, 0.55f, 0.12f, 1f);

	/** Riding HUD fonts, sized by the race screen. Menus use {@link #menuFont} and {@link #menuMediumFont}. */
	public final BitmapFont font;
	public final BitmapFont mediumFont;
	/** Menu fonts, rasterised large enough to stay sharp at phone resolutions. */
	public final BitmapFont menuFont;
	public final BitmapFont menuMediumFont;
	/** Large outlined display font for the logo and big numbers. */
	public final BitmapFont logoFont;
	/** White outlined display font for hero buttons and big result numbers. */
	public final BitmapFont heroFont;

	public final Texture panelTex;
	public final Texture panelHotTex;
	public final Texture chipSelectedTex;
	public final Texture primaryUpTex;
	public final Texture primaryDownTex;
	public final Texture buttonUpTex;
	public final Texture buttonDownTex;
	public final Texture chipUpTex;
	public final Texture chipDownTex;
	public final Texture fieldUpTex;
	public final Texture fieldFocusedTex;
	public final Texture cursorTex;
	public final Texture selectionTex;
	public final Texture scrimTex;
	public final Texture whiteTex;
	public final TextureRegion whiteRegion;

	public final NinePatchDrawable panelDrawable;
	public final NinePatchDrawable panelHotDrawable;
	public final NinePatchDrawable chipSelectedDrawable;
	public final NinePatchDrawable primaryUpDrawable;
	public final NinePatchDrawable primaryDownDrawable;
	public final NinePatchDrawable buttonUpDrawable;
	public final NinePatchDrawable buttonDownDrawable;
	public final NinePatchDrawable chipUpDrawable;
	public final NinePatchDrawable chipDownDrawable;
	public final TextureRegionDrawable scrimDrawable;

	public final LabelStyle logoStyle;
	public final LabelStyle heroStyle;
	public final LabelStyle titleStyle;
	public final LabelStyle hotStyle;
	public final LabelStyle mutedStyle;
	public final LabelStyle headingStyle;
	public final LabelStyle bodyStyle;
	public final LabelStyle accentStyle;
	public final LabelStyle hudStyle;

	public final LabelStyle menuTitleStyle;
	public final LabelStyle menuHotStyle;
	public final LabelStyle menuBodyStyle;
	public final LabelStyle menuAccentStyle;
	public final LabelStyle menuMutedStyle;

	/** Pause button on the riding HUD. */
	public final TextButtonStyle hudButtonStyle;

	public final TextButtonStyle primaryButtonStyle;
	/** Hero button using the outlined logo font (RIDE!). */
	public final TextButtonStyle primaryBigButtonStyle;
	public final TextButtonStyle buttonStyle;
	public final TextButtonStyle chipButtonStyle;
	public final TextButtonStyle chipSelectedStyle;
	public final TextFieldStyle textFieldStyle;

	public RempitUiTheme() {
		font = generateRoboto("fonts/Roboto-Bold.ttf", 28, 0f, null, null, Color.WHITE);
		mediumFont = generateRoboto("fonts/Roboto-Medium.ttf", 26, 0f, null, null, Color.WHITE);
		menuFont = generateRoboto("fonts/Roboto-Bold.ttf", MENU_FONT_PX, 0f, null, null, Color.WHITE);
		menuMediumFont = generateRoboto("fonts/Roboto-Medium.ttf", MENU_FONT_PX, 0f, null, null, Color.WHITE);
		logoFont = generateRoboto("fonts/Roboto-Bold.ttf", 112, 5f, new Color(1.00f, 0.12f, 0.62f, 1f),
				"ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?.:-+x# ", NEON_YELLOW);
		heroFont = generateRoboto("fonts/Roboto-Bold.ttf", 72, 3.5f, new Color(0.30f, 0.02f, 0.28f, 1f),
				"ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?.:-+x# ", Color.WHITE);

		Color panelFill = new Color(0.035f, 0.025f, 0.09f, 0.93f);
		panelTex = createNeonTexture(72, 72, 16, 2.2f, 7, panelFill, NEON_CYAN, 0.55f);
		panelHotTex = createNeonTexture(72, 72, 16, 2.2f, 7, panelFill, NEON_MAGENTA, 0.65f);
		primaryUpTex = createNeonGradientTexture(72, 72, 20, 2.2f, 7,
				new Color(1.00f, 0.16f, 0.62f, 1f), new Color(1.00f, 0.52f, 0.10f, 1f), NEON_YELLOW, 0.70f);
		primaryDownTex = createNeonGradientTexture(72, 72, 20, 2.2f, 7,
				new Color(0.78f, 0.08f, 0.46f, 1f), new Color(0.86f, 0.36f, 0.04f, 1f), Color.WHITE, 0.90f);
		buttonUpTex = createNeonTexture(72, 72, 20, 2.0f, 6,
				new Color(0.07f, 0.05f, 0.17f, 0.94f), NEON_CYAN, 0.45f);
		buttonDownTex = createNeonTexture(72, 72, 20, 2.0f, 6,
				new Color(0.06f, 0.34f, 0.42f, 0.98f), Color.WHITE, 0.80f);
		chipUpTex = createNeonTexture(60, 60, 16, 1.6f, 5,
				new Color(0.06f, 0.045f, 0.14f, 0.92f), new Color(0.50f, 0.38f, 0.95f, 1f), 0.30f);
		chipDownTex = createNeonTexture(60, 60, 16, 1.8f, 5,
				new Color(0.20f, 0.06f, 0.20f, 0.98f), NEON_MAGENTA, 0.70f);
		chipSelectedTex = createNeonTexture(60, 60, 16, 1.8f, 5,
				new Color(0.10f, 0.80f, 0.92f, 0.98f), Color.WHITE, 0.75f);
		fieldUpTex = createNeonTexture(64, 64, 14, 1.8f, 5,
				new Color(0.02f, 0.02f, 0.06f, 0.98f), NEON_CYAN, 0.40f);
		fieldFocusedTex = createNeonTexture(64, 64, 14, 2.2f, 5,
				new Color(0.05f, 0.03f, 0.10f, 1.00f), NEON_MAGENTA, 0.80f);
		cursorTex = createSolidTexture(NEON_MAGENTA);
		selectionTex = createSolidTexture(new Color(1.00f, 0.20f, 0.78f, 0.35f));
		scrimTex = createSolidTexture(new Color(0.01f, 0.00f, 0.04f, 0.74f));
		whiteTex = createSolidTexture(Color.WHITE);
		whiteRegion = new TextureRegion(whiteTex, 1, 1, 2, 2);

		panelDrawable = createNinePatch(panelTex, 24);
		panelHotDrawable = createNinePatch(panelHotTex, 24);
		primaryUpDrawable = createNinePatch(primaryUpTex, 28);
		primaryDownDrawable = createNinePatch(primaryDownTex, 28);
		buttonUpDrawable = createNinePatch(buttonUpTex, 27);
		buttonDownDrawable = createNinePatch(buttonDownTex, 27);
		chipUpDrawable = createNinePatch(chipUpTex, 22);
		chipDownDrawable = createNinePatch(chipDownTex, 22);
		chipSelectedDrawable = createNinePatch(chipSelectedTex, 22);
		scrimDrawable = new TextureRegionDrawable(new TextureRegion(scrimTex));

		// Colours are baked into the logo glyphs (yellow fill, magenta outline, cyan drop),
		// so the label tint stays white.
		logoStyle = new LabelStyle(logoFont, Color.WHITE);
		heroStyle = new LabelStyle(heroFont, Color.WHITE);
		primaryBigButtonStyle = new TextButtonStyle();
		titleStyle = new LabelStyle(font, NEON_YELLOW);
		headingStyle = new LabelStyle(font, new Color(0.96f, 0.97f, 1.00f, 1f));
		bodyStyle = new LabelStyle(mediumFont, new Color(0.92f, 0.94f, 0.99f, 1f));
		accentStyle = new LabelStyle(mediumFont, NEON_CYAN);
		hotStyle = new LabelStyle(font, NEON_MAGENTA);
		mutedStyle = new LabelStyle(mediumFont, new Color(0.62f, 0.60f, 0.82f, 1f));
		hudStyle = new LabelStyle(mediumFont, NEON_YELLOW);

		menuTitleStyle = new LabelStyle(menuFont, titleStyle.fontColor);
		menuHotStyle = new LabelStyle(menuFont, hotStyle.fontColor);
		menuBodyStyle = new LabelStyle(menuMediumFont, bodyStyle.fontColor);
		menuAccentStyle = new LabelStyle(menuMediumFont, accentStyle.fontColor);
		menuMutedStyle = new LabelStyle(menuMediumFont, new Color(0.74f, 0.72f, 0.92f, 1f));

		primaryBigButtonStyle.font = heroFont;
		primaryBigButtonStyle.fontColor = Color.WHITE;
		primaryBigButtonStyle.downFontColor = Color.WHITE;
		primaryBigButtonStyle.up = primaryUpDrawable;
		primaryBigButtonStyle.down = primaryDownDrawable;
		primaryBigButtonStyle.over = primaryUpDrawable;

		primaryButtonStyle = new TextButtonStyle();
		primaryButtonStyle.font = menuFont;
		primaryButtonStyle.fontColor = Color.WHITE;
		primaryButtonStyle.downFontColor = NEON_YELLOW;
		primaryButtonStyle.up = primaryUpDrawable;
		primaryButtonStyle.down = primaryDownDrawable;
		primaryButtonStyle.over = primaryUpDrawable;

		buttonStyle = new TextButtonStyle();
		buttonStyle.font = menuMediumFont;
		buttonStyle.fontColor = new Color(0.93f, 0.97f, 1.00f, 1f);
		buttonStyle.downFontColor = Color.WHITE;
		buttonStyle.up = buttonUpDrawable;
		buttonStyle.down = buttonDownDrawable;
		buttonStyle.over = buttonUpDrawable;

		hudButtonStyle = new TextButtonStyle(buttonStyle);
		hudButtonStyle.font = mediumFont;

		chipButtonStyle = new TextButtonStyle();
		chipButtonStyle.font = menuMediumFont;
		chipButtonStyle.fontColor = new Color(0.84f, 0.82f, 1.00f, 1f);
		chipButtonStyle.downFontColor = NEON_MAGENTA;
		chipButtonStyle.up = chipUpDrawable;
		chipButtonStyle.down = chipDownDrawable;
		chipButtonStyle.over = chipUpDrawable;

		chipSelectedStyle = new TextButtonStyle();
		chipSelectedStyle.font = menuMediumFont;
		chipSelectedStyle.fontColor = new Color(0.02f, 0.03f, 0.08f, 1f);
		chipSelectedStyle.downFontColor = Color.BLACK;
		chipSelectedStyle.up = chipSelectedDrawable;
		chipSelectedStyle.down = chipSelectedDrawable;
		chipSelectedStyle.over = chipSelectedDrawable;

		NinePatchDrawable fieldUpDrawable = createNinePatch(fieldUpTex, 20);
		fieldUpDrawable.setLeftWidth(16f);
		fieldUpDrawable.setRightWidth(16f);
		NinePatchDrawable fieldFocusedDrawable = createNinePatch(fieldFocusedTex, 20);
		fieldFocusedDrawable.setLeftWidth(16f);
		fieldFocusedDrawable.setRightWidth(16f);

		textFieldStyle = new TextFieldStyle();
		textFieldStyle.font = menuFont;
		textFieldStyle.fontColor = NEON_YELLOW;
		textFieldStyle.messageFont = menuMediumFont;
		textFieldStyle.messageFontColor = new Color(0.52f, 0.50f, 0.74f, 1f);
		textFieldStyle.background = fieldUpDrawable;
		textFieldStyle.focusedBackground = fieldFocusedDrawable;
		textFieldStyle.cursor = new TextureRegionDrawable(new TextureRegion(cursorTex));
		textFieldStyle.selection = new TextureRegionDrawable(new TextureRegion(selectionTex));
	}

	private static BitmapFont generateRoboto(String path, int sizePx, float borderWidth, Color borderColor, String characters,
			Color fillColor) {
		FreeTypeFontGenerator gen = new FreeTypeFontGenerator(Gdx.files.internal(path));
		FreeTypeFontParameter p = new FreeTypeFontParameter();
		p.size = sizePx;
		if (sizePx == MENU_FONT_PX) {
			// Menus draw these below their native size on most phones.
			p.genMipMaps = true;
			p.minFilter = TextureFilter.MipMapLinearLinear;
		} else {
			p.minFilter = TextureFilter.Linear;
		}
		p.magFilter = TextureFilter.Linear;
		p.color = fillColor;
		if (characters != null) p.characters = characters;
		if (borderWidth > 0f && borderColor != null) {
			p.borderWidth = borderWidth;
			p.borderColor = borderColor;
			p.borderStraight = false;
			p.shadowOffsetX = 0;
			p.shadowOffsetY = Math.round(borderWidth * 1.6f);
			p.shadowColor = fillColor == Color.WHITE ? new Color(0.05f, 0f, 0.08f, 0.6f) : new Color(0.10f, 0.90f, 1.00f, 0.85f);
			p.spaceX = 1;
		}
		BitmapFont f = gen.generateFont(p);
		gen.dispose();
		return f;
	}

	private static NinePatchDrawable createNinePatch(Texture tex, int inset) {
		return new NinePatchDrawable(new NinePatch(tex, inset, inset, inset, inset));
	}


	/**
	 * Rounded panel with a crisp neon border and a soft outer glow. The glow lives in a
	 * transparent margin, so nine-patch insets must cover radius + glow.
	 */
	static Texture createNeonTexture(int w, int h, int radius, float borderPx, int glowPx,
			Color fill, Color neon, float glowAlpha) {
		return createNeonGradientTexture(w, h, radius, borderPx, glowPx, fill, fill, neon, glowAlpha);
	}

	/** As {@link #createNeonTexture} with a vertical fill gradient (top colour, bottom colour). */
	static Texture createNeonGradientTexture(int w, int h, int radius, float borderPx, int glowPx,
			Color fillTop, Color fillBottom, Color neon, float glowAlpha) {
		Pixmap pm = new Pixmap(w, h, Format.RGBA8888);
		pm.setBlending(Pixmap.Blending.None);
		pm.setColor(0f, 0f, 0f, 0f);
		pm.fill();
		Color tmp = new Color();
		Color fill = new Color();
		float cx = (w - 1) * 0.5f;
		float cy = (h - 1) * 0.5f;
		float bx = cx - radius - glowPx;
		float by = cy - radius - glowPx;
		for (int y = 0; y < h; y++) {
			float t = h <= 1 ? 0f : y / (float) (h - 1);
			fill.set(fillTop).lerp(fillBottom, t);
			for (int x = 0; x < w; x++) {
				float qx = Math.max(Math.abs(x - cx) - bx, 0f);
				float qy = Math.max(Math.abs(y - cy) - by, 0f);
				float dist = (float) Math.sqrt(qx * qx + qy * qy) - radius;
				if (dist > glowPx) continue;
				if (dist > 0.5f) {
					float g = 1f - (dist - 0.5f) / Math.max(1f, glowPx - 0.5f);
					tmp.set(neon);
					tmp.a = glowAlpha * g * g;
				} else if (dist > -borderPx) {
					float cov = Math.max(0f, Math.min(1f, 0.5f - dist));
					tmp.set(neon);
					tmp.a *= cov;
				} else {
					tmp.set(fill);
					// faint inner sheen near the top edge
					if (t > 0.80f) tmp.lerp(neon, (t - 0.80f) * 0.25f);
				}
				pm.drawPixel(x, y, Color.rgba8888(tmp));
			}
		}
		Texture tex = new Texture(pm, false);
		tex.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		pm.dispose();
		return tex;
	}

	static Texture createSolidTexture(Color color) {
		Pixmap pm = new Pixmap(4, 4, Format.RGBA8888);
		pm.setColor(color);
		pm.fill();
		Texture tex = new Texture(pm, false);
		pm.dispose();
		return tex;
	}

	/** Size in pixels at which the menu fonts are rasterised. */
	private static final int MENU_FONT_PX = 56;
	/** Smallest menu text, in menu units. */
	static final float MIN_TEXT = 12f;
	/** Smallest height of a menu touch target, in menu units. */
	static final float TOUCH = 44f;
	/** Panel textures keep this many pixels of glow outside the border at every resolution. */
	static final float PANEL_GLOW = 7f;

	private float menuUnit = 1f;
	private final GlyphLayout measure = new GlyphLayout();

	/**
	 * Pixels per menu unit. Menus are laid out on a 640 x 360 unit canvas, the dp size of a small
	 * landscape phone, so sizes in units follow the screen instead of its pixel count.
	 */
	public static float menuUnit(float safeWidth, float safeHeight) {
		return Math.max(1f, Math.min(safeWidth / 640f, safeHeight / 360f));
	}

	/** Sets the menu scale for the area inside the display cutouts, and returns pixels per unit. */
	public float resizeMenus(float safeWidth, float safeHeight) {
		menuUnit = menuUnit(safeWidth, safeHeight);
		menuFont.getData().setScale(textScale(16f));
		menuMediumFont.getData().setScale(textScale(15f));
		return menuUnit;
	}

	private float textScale(float size) {
		return size * menuUnit / MENU_FONT_PX;
	}

	/** Sets a menu label's text size in menu units. The label must use one of the menu styles. */
	public void size(Label label, float size) {
		label.setFontScale(textScale(size));
	}

	/** As {@link #size}, shrinking long text down to {@link #MIN_TEXT} to fit a width in pixels. */
	public void fit(Label label, float size, float width) {
		BitmapFont f = label.getStyle().font;
		float oldX = f.getScaleX();
		float oldY = f.getScaleY();
		f.getData().setScale(textScale(size));
		measure.setText(f, label.getText());
		f.getData().setScale(oldX, oldY);
		float fitted = measure.width > width ? size * width / measure.width * 0.99f : size;
		size(label, Math.max(Math.min(size, MIN_TEXT), fitted));
	}

	/** Fits a button's text inside its width in pixels. */
	public void fit(TextButton button, float size, float width) {
		button.pad(0f);
		fit(button.getLabel(), size, width - 18f * menuUnit);
	}

	public static float uiScaleForHeight(int height) {
		return Math.max(0.70f, height / 720f);
	}

	/** Simple damped spring state for Material 3 interactive motion; snaps if Reduced Motion is on. */
	public static final class SpringState {
		public float value = 1f;
		public float velocity = 0f;

		public void snap(float v) {
			this.value = v;
			this.velocity = 0f;
		}

		public float step(float target, float delta) {
			if (ConfigHelper.isReducedMotion()) {
				snap(target);
				return value;
			}
			float dt = Math.min(delta, 0.05f);
			final float stiffness = 360f;
			final float damping = 26f;
			float accel = (target - value) * stiffness - velocity * damping;
			velocity += accel * dt;
			value += velocity * dt;
			if (Math.abs(target - value) < 0.001f && Math.abs(velocity) < 0.01f) {
				snap(target);
			}
			return value;
		}
	}

	/** Attaches spring press feedback for menus/dialogs only (never race controls). */
	public static void attachMenuButtonSpring(final Button button) {
		button.setTransform(true);
		button.setOrigin(Align.center);
		final SpringState spring = new SpringState();
		button.addListener(new InputListener() {
			@Override
			public boolean touchDown(InputEvent event, float x, float y, int pointer, int btn) {
				if (ConfigHelper.isReducedMotion()) {
					button.setScale(0.97f);
				} else {
					spring.velocity -= 2.4f;
				}
				return false;
			}

			@Override
			public void touchUp(InputEvent event, float x, float y, int pointer, int btn) {
				if (ConfigHelper.isReducedMotion()) {
					button.setScale(1f);
				} else {
					spring.velocity += 2.2f;
				}
			}
		});
		button.addAction(new com.badlogic.gdx.scenes.scene2d.Action() {
			@Override
			public boolean act(float delta) {
				Actor a = getActor();
				if (a == null) return true;
				float target = (a instanceof Button && ((Button) a).isPressed()) ? 0.95f : 1.0f;
				float s = spring.step(target, delta);
				a.setOrigin(Align.center);
				a.setScale(s);
				return false;
			}
		});
	}

	public void dispose() {
		font.dispose();
		mediumFont.dispose();
		menuFont.dispose();
		menuMediumFont.dispose();
		logoFont.dispose();
		heroFont.dispose();
		panelTex.dispose();
		panelHotTex.dispose();
		chipSelectedTex.dispose();
		primaryUpTex.dispose();
		primaryDownTex.dispose();
		buttonUpTex.dispose();
		buttonDownTex.dispose();
		chipUpTex.dispose();
		chipDownTex.dispose();
		fieldUpTex.dispose();
		fieldFocusedTex.dispose();
		cursorTex.dispose();
		selectionTex.dispose();
		scrimTex.dispose();
		whiteTex.dispose();
	}
}
