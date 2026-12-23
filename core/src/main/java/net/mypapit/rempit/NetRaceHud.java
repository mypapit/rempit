/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.Locale;

import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import net.mypapit.rempit.net.RaceSession;
import net.mypapit.rempit.net.RaceSession.Result;

/** Countdown and result card of a two-player race. */
final class NetRaceHud {
	private static final float W = 420f;
	private static final float GO_SHOWN = 1f;

	private final RempitUiTheme theme;
	private final RaceSession race;
	private final MotomanGame game;
	private final Label countdown;
	private final Table overlay = new Table(), card = new Table();
	private String shown = "";
	private float u = 1, countScale = 1;
	private int lastCount;

	NetRaceHud(RempitUiTheme theme, RaceSession race, MotomanGame game) {
		this.theme = theme;
		this.race = race;
		this.game = game;
		countdown = new Label("", theme.heroStyle);
		countdown.setAlignment(Align.center);
		countdown.setTouchable(Touchable.disabled);
		overlay.setFillParent(true);
		overlay.setBackground(theme.scrimDrawable);
		overlay.setTouchable(Touchable.enabled);
		overlay.setVisible(false);
		card.setBackground(theme.panelHotDrawable);
		overlay.add(card);
	}

	void addCountdown(Stage stage) {
		stage.addActor(countdown);
	}

	void addResult(Stage stage) {
		stage.addActor(overlay);
	}

	void resize(int width, int height, float left, float top, float right, float bottom, float unit) {
		u = unit;
		// setFontScale is absolute, so measure the font at its unscaled size.
		float h = height * .3f;
		countdown.setBounds(0, height * .42f, width, h);
		countScale = h * .6f * theme.heroFont.getScaleY() / theme.heroFont.getLineHeight();
		fitCountdown();
		overlay.pad(top, left, bottom, right);
		shown = "";
	}

	/** @param now race time in seconds */
	void update(float now) {
		String text = "";
		int count = 0;
		if (!race.isScheduled()) {
			text = "WAITING FOR " + race.peerName().toUpperCase(Locale.ROOT);
		} else if (now < 0) {
			count = (int) Math.ceil(-now);
			text = count > 3 ? "GET READY" : Integer.toString(count);
		} else if (now < GO_SHOWN) {
			text = "GO!";
		}
		if (count != lastCount) {
			lastCount = count;
			if (count > 0 && count <= 3) game.getAudioEngine().playUiClick();
		}
		if (countdown.textEquals(text)) return;
		countdown.setText(text);
		fitCountdown();
	}

	private void fitCountdown() {
		countdown.setFontScale(countScale);
		float room = countdown.getWidth() * .5f, needed = countdown.getPrefWidth();
		if (needed > room && room > 0) countdown.setFontScale(countScale * room / needed);
	}

	boolean isResultOpen() {
		return overlay.isVisible();
	}

	/** Shows the result card, or brings it up to date. */
	void showResult() {
		String key = race.result() + " " + race.isPeerGone();
		if (overlay.isVisible() && key.equals(shown)) return;
		shown = key;
		overlay.setVisible(true);
		boolean open = race.result() == Result.OPEN, connected = !race.isPeerGone();
		card.clearChildren();
		card.pad(12f * u, 16f * u, 12f * u, 16f * u);
		String title = open ? "WAITING FOR " + race.peerName().toUpperCase(Locale.ROOT)
				: race.result() == Result.UNKNOWN ? "CONNECTION LOST"
				: race.result() == Result.WON ? "YOU WIN!" : race.result() == Result.LOST ? "YOU LOSE" : "DRAW";
		card.add(label(title, theme.menuHotStyle, 24f, W, Align.center)).colspan(2).width(W * u).padBottom(10f * u).row();
		boolean second = race.result() == Result.LOST;
		row(second ? race.peerName() : race.name() + " (you)", second ? race.peerFinishMs() : race.finishMs());
		row(second ? race.name() + " (you)" : race.peerName(), second ? race.finishMs() : race.peerFinishMs());
		card.add().height(8f * u).row();
		if (!open && connected) {
			button("BACK TO LOBBY", theme.primaryButtonStyle, game::returnToLobby);
			button("LEAVE", theme.buttonStyle, game::leaveNetRace);
		} else {
			button("LEAVE", open ? theme.buttonStyle : theme.primaryButtonStyle, game::leaveNetRace);
		}
		card.pack();
	}

	private void row(String name, int ms) {
		String time = ms >= 0 ? RempitLeaderboardStore.formatTime(ms) : race.hasPeerLeft() ? "LEFT" : race.isPeerGone() ? "no time" : "riding...";
		card.add(label(name, theme.menuTitleStyle, 18f, W * .62f, Align.left)).width(W * .62f * u).height(34f * u);
		card.add(label(time, theme.menuBodyStyle, 18f, W * .38f, Align.right)).width(W * .38f * u).height(34f * u).row();
	}

	private Label label(String text, Label.LabelStyle style, float size, float width, int align) {
		Label l = new Label(text, style);
		l.setAlignment(align);
		theme.fit(l, size, width * u);
		return l;
	}

	private void button(String text, TextButton.TextButtonStyle style, Runnable action) {
		TextButton b = new TextButton(text, style);
		RempitUiTheme.attachMenuButtonSpring(b);
		theme.fit(b, 17f, W * u);
		b.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				game.getAudioEngine().playUiClick();
				action.run();
			}
		});
		card.add(b).colspan(2).width(W * .7f * u).height(RempitUiTheme.TOUCH * u).padTop(6f * u).row();
	}
}
