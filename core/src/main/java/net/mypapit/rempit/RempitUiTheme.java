package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

/**
 * Material 3 inspired dark theme for Rempit! using upright sans-serif Roboto typography,
 * rounded NinePatch containers/pills, and spring-based interactive motion.
 */
public class RempitUiTheme {
	/** Arcade neon accents used across menus and HUD. */
	public static final Color NEON_CYAN = new Color(0.10f, 0.93f, 1.00f, 1f);
	public static final Color NEON_MAGENTA = new Color(1.00f, 0.20f, 0.78f, 1f);
	public static final Color NEON_YELLOW = new Color(1.00f, 0.86f, 0.18f, 1f);
	public static final Color NEON_LIME = new Color(0.55f, 1.00f, 0.30f, 1f);
	public static final Color NEON_ORANGE = new Color(1.00f, 0.55f, 0.12f, 1f);

	public final BitmapFont font;
	public final BitmapFont mediumFont;

	public final Texture panelTex;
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
	public final NinePatchDrawable primaryUpDrawable;
	public final NinePatchDrawable primaryDownDrawable;
	public final NinePatchDrawable buttonUpDrawable;
	public final NinePatchDrawable buttonDownDrawable;
	public final NinePatchDrawable chipUpDrawable;
	public final NinePatchDrawable chipDownDrawable;
	public final TextureRegionDrawable scrimDrawable;

	public final LabelStyle titleStyle;
	public final LabelStyle headingStyle;
	public final LabelStyle bodyStyle;
	public final LabelStyle accentStyle;
	public final LabelStyle hudStyle;

	public final TextButtonStyle primaryButtonStyle;
	public final TextButtonStyle buttonStyle;
	public final TextButtonStyle chipButtonStyle;
	public final TextFieldStyle textFieldStyle;

	public RempitUiTheme() {
		font = generateRoboto("fonts/Roboto-Bold.ttf", 28);
		mediumFont = generateRoboto("fonts/Roboto-Medium.ttf", 26);

		panelTex = createRoundedRectTexture(56, 56, 18,
				new Color(0.10f, 0.12f, 0.16f, 0.94f),
				new Color(0.28f, 0.33f, 0.42f, 0.90f));
		primaryUpTex = createRoundedRectTexture(56, 56, 22,
				new Color(1.00f, 0.72f, 0.30f, 0.98f),
				new Color(1.00f, 0.80f, 0.45f, 1.00f));
		primaryDownTex = createRoundedRectTexture(56, 56, 22,
				new Color(0.92f, 0.54f, 0.08f, 1.00f),
				new Color(1.00f, 0.68f, 0.25f, 1.00f));
		buttonUpTex = createRoundedRectTexture(56, 56, 22,
				new Color(0.17f, 0.21f, 0.29f, 0.94f),
				new Color(0.30f, 0.36f, 0.48f, 0.90f));
		buttonDownTex = createRoundedRectTexture(56, 56, 22,
				new Color(0.28f, 0.35f, 0.47f, 0.98f),
				new Color(0.48f, 0.58f, 0.75f, 0.95f));
		chipUpTex = createRoundedRectTexture(48, 48, 16,
				new Color(0.13f, 0.16f, 0.22f, 0.95f),
				new Color(0.38f, 0.44f, 0.56f, 0.95f));
		chipDownTex = createRoundedRectTexture(48, 48, 16,
				new Color(0.23f, 0.28f, 0.38f, 0.98f),
				new Color(1.00f, 0.72f, 0.30f, 0.95f));
		fieldUpTex = createRoundedRectTexture(56, 56, 16,
				new Color(0.06f, 0.09f, 0.14f, 0.98f),
				new Color(0.30f, 0.37f, 0.49f, 0.95f));
		fieldFocusedTex = createRoundedRectTexture(56, 56, 16,
				new Color(0.09f, 0.13f, 0.20f, 1.00f),
				new Color(1.00f, 0.76f, 0.28f, 1.00f));
		cursorTex = createSolidTexture(new Color(1.00f, 0.76f, 0.28f, 1.00f));
		selectionTex = createSolidTexture(new Color(1.00f, 0.72f, 0.30f, 0.35f));
		scrimTex = createSolidTexture(new Color(0.02f, 0.03f, 0.05f, 0.70f));
		whiteTex = createSolidTexture(Color.WHITE);
		whiteRegion = new TextureRegion(whiteTex, 1, 1, 2, 2);

		panelDrawable = createNinePatch(panelTex, 19);
		primaryUpDrawable = createNinePatch(primaryUpTex, 23);
		primaryDownDrawable = createNinePatch(primaryDownTex, 23);
		buttonUpDrawable = createNinePatch(buttonUpTex, 23);
		buttonDownDrawable = createNinePatch(buttonDownTex, 23);
		chipUpDrawable = createNinePatch(chipUpTex, 17);
		chipDownDrawable = createNinePatch(chipDownTex, 17);
		scrimDrawable = new TextureRegionDrawable(new TextureRegion(scrimTex));

		titleStyle = new LabelStyle(font, new Color(1.00f, 0.76f, 0.28f, 1f));
		headingStyle = new LabelStyle(font, new Color(0.95f, 0.96f, 0.98f, 1f));
		bodyStyle = new LabelStyle(mediumFont, new Color(0.92f, 0.94f, 0.97f, 1f));
		accentStyle = new LabelStyle(mediumFont, new Color(0.68f, 0.78f, 0.94f, 1f));
		hudStyle = new LabelStyle(mediumFont, new Color(1.00f, 0.80f, 0.24f, 1f));

		primaryButtonStyle = new TextButtonStyle();
		primaryButtonStyle.font = font;
		primaryButtonStyle.fontColor = new Color(0.14f, 0.09f, 0.01f, 1f);
		primaryButtonStyle.downFontColor = Color.BLACK;
		primaryButtonStyle.up = primaryUpDrawable;
		primaryButtonStyle.down = primaryDownDrawable;
		primaryButtonStyle.over = primaryUpDrawable;

		buttonStyle = new TextButtonStyle();
		buttonStyle.font = mediumFont;
		buttonStyle.fontColor = new Color(0.93f, 0.95f, 0.98f, 1f);
		buttonStyle.downFontColor = Color.WHITE;
		buttonStyle.up = buttonUpDrawable;
		buttonStyle.down = buttonDownDrawable;
		buttonStyle.over = buttonUpDrawable;

		chipButtonStyle = new TextButtonStyle();
		chipButtonStyle.font = mediumFont;
		chipButtonStyle.fontColor = new Color(0.90f, 0.93f, 0.98f, 1f);
		chipButtonStyle.downFontColor = new Color(1.00f, 0.78f, 0.35f, 1f);
		chipButtonStyle.up = chipUpDrawable;
		chipButtonStyle.down = chipDownDrawable;
		chipButtonStyle.over = chipUpDrawable;

		NinePatchDrawable fieldUpDrawable = createNinePatch(fieldUpTex, 17);
		fieldUpDrawable.setLeftWidth(16f);
		fieldUpDrawable.setRightWidth(16f);
		NinePatchDrawable fieldFocusedDrawable = createNinePatch(fieldFocusedTex, 17);
		fieldFocusedDrawable.setLeftWidth(16f);
		fieldFocusedDrawable.setRightWidth(16f);

		textFieldStyle = new TextFieldStyle();
		textFieldStyle.font = mediumFont;
		textFieldStyle.fontColor = new Color(0.95f, 0.97f, 0.99f, 1f);
		textFieldStyle.messageFont = mediumFont;
		textFieldStyle.messageFontColor = new Color(0.52f, 0.60f, 0.74f, 1f);
		textFieldStyle.background = fieldUpDrawable;
		textFieldStyle.focusedBackground = fieldFocusedDrawable;
		textFieldStyle.cursor = new TextureRegionDrawable(new TextureRegion(cursorTex));
		textFieldStyle.selection = new TextureRegionDrawable(new TextureRegion(selectionTex));
	}

	private static BitmapFont generateRoboto(String path, int sizePx) {
		FreeTypeFontGenerator gen = new FreeTypeFontGenerator(Gdx.files.internal(path));
		FreeTypeFontParameter p = new FreeTypeFontParameter();
		p.size = sizePx;
		p.minFilter = TextureFilter.Linear;
		p.magFilter = TextureFilter.Linear;
		p.color = Color.WHITE;
		BitmapFont f = gen.generateFont(p);
		gen.dispose();
		return f;
	}

	private static NinePatchDrawable createNinePatch(Texture tex, int inset) {
		return new NinePatchDrawable(new NinePatch(tex, inset, inset, inset, inset));
	}

	private static Texture createRoundedRectTexture(int w, int h, int radius, Color fill, Color border) {
		Pixmap pm = new Pixmap(w, h, Format.RGBA8888);
		pm.setColor(0f, 0f, 0f, 0f);
		pm.fill();
		Color tmp = new Color();
		float cx = (w - 1) * 0.5f;
		float cy = (h - 1) * 0.5f;
		float bx = cx - radius;
		float by = cy - radius;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				float qx = Math.max(Math.abs(x - cx) - bx, 0f);
				float qy = Math.max(Math.abs(y - cy) - by, 0f);
				float dist = (float) Math.sqrt(qx * qx + qy * qy) - radius;
				if (dist <= 0.5f) {
					float cov = Math.max(0f, Math.min(1f, 0.5f - dist));
					if (dist > -1.35f) {
						tmp.set(border);
					} else {
						tmp.set(fill);
					}
					tmp.a *= cov;
					pm.drawPixel(x, y, Color.rgba8888(tmp));
				}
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
		panelTex.dispose();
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
