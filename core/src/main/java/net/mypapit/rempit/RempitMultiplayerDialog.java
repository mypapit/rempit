/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.Locale;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.RempitTitleMenu.Selector;
import net.mypapit.rempit.net.ClockSync;
import net.mypapit.rempit.net.RaceLobby;
import net.mypapit.rempit.net.RaceSetup;
import net.mypapit.rempit.net.Wire;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.CircuitPreset;

/** Multiplayer screens: rider name, finding the other phone, matching the code and the race lobby. */
public class RempitMultiplayerDialog {
	private static final float W = 580f;
	private static final int MAX_FOUND = 4;
	/** Milliseconds of delay from which the other bike visibly corrects itself. */
	private static final int SLOW = 150;

	private final RempitUiTheme theme;
	private final RaceLobby lobby;
	private final Runnable onTrackCode;
	private Runnable onClickSound;

	private Stage stage;
	private final Table scrimRoot = new Table();
	private final Table card = new Table();
	private final TextField nameField;
	private final Selector circuitSelector, scenerySelector, bikeSelector;
	private Label delayLabel;

	private boolean open;
	private int shownRevision = -1;
	private float u = 1f, pad;

	/**
	 * @param lobby       null when this device has no way to link phones
	 * @param onTrackCode opens the track code screen; {@link #trackCodeChanged} follows if a code is saved
	 */
	public RempitMultiplayerDialog(RempitUiTheme theme, RaceLobby lobby, Runnable onTrackCode) {
		this.theme = theme;
		this.lobby = lobby;
		this.onTrackCode = onTrackCode;

		scrimRoot.setFillParent(true);
		scrimRoot.setBackground(theme.scrimDrawable);
		scrimRoot.setTouchable(Touchable.enabled);
		scrimRoot.addListener(new InputListener() {
			@Override
			public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
				return true;
			}
		});
		scrimRoot.setVisible(false);
		card.setBackground(theme.panelHotDrawable);
		scrimRoot.add(card);

		nameField = new TextField("", theme.textFieldStyle);
		nameField.setMessageText("Your name");
		nameField.setMaxLength(14); // same limit as the highscores
		nameField.setAlignment(Align.center);

		circuitSelector = new Selector(theme, "CIRCUIT", () -> cycleCircuit(-1), () -> cycleCircuit(1));
		scenerySelector = new Selector(theme, "SCENERY", () -> cycleScenery(-1), () -> cycleScenery(1));
		bikeSelector = new Selector(theme, "YOUR BIKE", () -> cycleBike(-1), () -> cycleBike(1));
	}

	public void setOnClickSound(Runnable sound) {
		onClickSound = sound;
	}

	private void click() {
		if (onClickSound != null) onClickSound.run();
	}

	public void addToStage(Stage s) {
		stage = s;
		s.addActor(scrimRoot);
	}

	public void show() {
		nameField.setText(RempitLeaderboardStore.getLastPlayerName());
		open = true;
		scrimRoot.setVisible(true);
		scrimRoot.toFront();
		rebuild();
	}

	public boolean isOpen() {
		return open;
	}

	/** One step back: from pairing or the lobby to the first screen, then out. */
	public void back() {
		if (lobby != null && lobby.state() != RaceLobby.State.IDLE) lobby.leave();
		else hide();
	}

	private void hide() {
		open = false;
		scrimRoot.setVisible(false);
		closeKeyboard();
	}

	private void closeKeyboard() {
		Gdx.input.setOnscreenKeyboardVisible(false);
		if (stage != null) stage.setKeyboardFocus(null);
	}

	public void update() {
		if (!open || lobby == null) return;
		if (lobby.revision() != shownRevision) rebuild();
		else if (delayLabel != null) showDelay();
	}

	/** The host saved a code on the track code screen. */
	public void trackCodeChanged() {
		if (!open || lobby == null || !lobby.isHost() || lobby.state() != RaceLobby.State.LOBBY) return;
		lobby.setup().seed = chosenSeed();
		lobby.setupChanged();
	}

	private static int chosenSeed() {
		return ConfigHelper.isUseCustomSeed() ? ConfigHelper.getTrackSeed()
				: 100000 + new java.util.Random().nextInt(900000);
	}

	private String saveName() {
		RempitLeaderboardStore.setLastPlayerName(Wire.cleanName(nameField.getText()));
		closeKeyboard();
		return RempitLeaderboardStore.getLastPlayerName();
	}

	private void host() {
		RaceSetup setup = new RaceSetup();
		setup.circuit = ConfigHelper.getCircuit();
		setup.seed = chosenSeed();
		setup.scenery = ConfigHelper.getActiveScenery();
		setup.time = ConfigHelper.getRideTime();
		lobby.host(saveName(), setup, ConfigHelper.getBikeClass(), ConfigHelper.getRiderOutfit());
	}

	private void cycleCircuit(int dir) {
		click();
		CircuitPreset[] all = CircuitPreset.values();
		RaceSetup s = lobby.setup();
		s.circuit = all[Math.floorMod(s.circuit.ordinal() + dir, all.length)];
		lobby.setupChanged();
	}

	private void cycleScenery(int dir) {
		click();
		Scenery[] all = Scenery.values();
		RaceSetup s = lobby.setup();
		s.scenery = all[Math.floorMod(s.scenery.ordinal() + dir, all.length)];
		lobby.setupChanged();
	}

	private void cycleBike(int dir) {
		click();
		BikeClass[] all = BikeClass.values();
		lobby.setBike(all[Math.floorMod(lobby.bike().ordinal() + dir, all.length)]);
	}

	public void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		u = theme.resizeMenus(width - safeLeft - safeRight, height - safeTop - safeBottom);
		pad = 6f * u;
		nameField.setStyle(theme.textFieldStyle);
		scrimRoot.pad(safeTop, safeLeft, safeBottom, safeRight);
		rebuild();
	}

	private void rebuild() {
		card.clearChildren();
		card.pad(10f * u, 14f * u, 10f * u, 14f * u);
		delayLabel = null;
		if (lobby == null) {
			message("MULTIPLAYER", "Two-player racing is not available on this device.", "BACK", null);
			return;
		}
		shownRevision = lobby.revision();
		switch (lobby.state()) {
		case IDLE:
			first();
			break;
		case WAITING:
			message("HOST A RACE", "Waiting for a rider nearby.\nAsk them to open Multiplayer and tap Join a race.", "CANCEL", null);
			break;
		case SEARCHING:
			search();
			break;
		case CONNECTING:
			message("JOIN A RACE", "Connecting to " + lobby.peerName() + "...", "CANCEL", null);
			break;
		case CONFIRMING:
			confirm();
			break;
		case LOBBY:
			lobby();
			break;
		default:
			message("MULTIPLAYER", lobby.problem(), "BACK", null);
		}
		card.pack();
	}

	private Label label(String text, Label.LabelStyle style, float size, float width, int align) {
		Label l = new Label(text, style);
		l.setAlignment(align);
		theme.fit(l, size, width);
		return l;
	}

	private void paragraph(String text) {
		Label l = new Label(text, theme.menuBodyStyle);
		l.setAlignment(Align.center);
		l.setWrap(true);
		theme.size(l, 15f);
		card.add(l).colspan(2).width(W * .8f * u).padTop(pad).padBottom(pad * 2f).row();
	}

	private void heading(String text) {
		card.add(label(text, theme.menuHotStyle, 20f, W * u, Align.center)).colspan(2).width(W * u).padBottom(pad).row();
	}

	private TextButton button(String text, TextButtonStyle style, float width, Runnable action) {
		TextButton b = new TextButton(text, style);
		RempitUiTheme.attachMenuButtonSpring(b);
		theme.fit(b, 16f, width);
		b.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				action.run();
			}
		});
		return b;
	}

	private void buttons(TextButton left, TextButton right) {
		float half = (W * u - pad) / 2f;
		if (right == null) {
			card.add(left).colspan(2).width(half).height(46f * u).row();
			return;
		}
		card.add(left).width(half).height(46f * u).padRight(pad);
		card.add(right).width(half).height(46f * u).row();
	}

	private float half() {
		return (W * u - pad) / 2f;
	}

	private void message(String title, String text, String close, TextButton other) {
		heading(title);
		paragraph(text);
		buttons(button(close, theme.buttonStyle, half(), this::back), other);
	}

	private void first() {
		heading("MULTIPLAYER");
		paragraph("Race one friend next to you. No internet needed. Both phones need Bluetooth and Wi-Fi turned on.");
		card.add(nameField).colspan(2).width(half()).height(46f * u).padBottom(pad * 2f).row();
		buttons(button("HOST A RACE", theme.primaryButtonStyle, half(), this::host),
				button("JOIN A RACE", theme.primaryButtonStyle, half(),
						() -> lobby.search(saveName(), ConfigHelper.getBikeClass(), ConfigHelper.getRiderOutfit())));
		card.add().height(pad).row();
		buttons(button("BACK", theme.buttonStyle, half(), this::back), null);
	}

	private void search() {
		if (lobby.found().isEmpty()) {
			message("JOIN A RACE", "Looking for a race nearby...\nAsk the other rider to tap Host a race.", "CANCEL", null);
			return;
		}
		heading("TAP A RIDER");
		int n = 0;
		for (RaceLobby.Found f : lobby.found()) {
			if (n++ == MAX_FOUND) break;
			card.add(button(f.name, theme.primaryButtonStyle, half(), () -> lobby.connect(f)))
					.colspan(2).width(half()).height(46f * u).padBottom(pad).row();
		}
		buttons(button("CANCEL", theme.buttonStyle, half(), this::back), null);
	}

	private void confirm() {
		String peer = lobby.peerName();
		heading("RACE WITH " + peer.toUpperCase(Locale.ROOT) + "?");
		card.add(label(lobby.digits(), theme.menuTitleStyle, 44f, W * u, Align.center)).colspan(2).row();
		if (lobby.isAccepted()) {
			paragraph("Waiting for " + peer + " to accept...");
			buttons(button("CANCEL", theme.buttonStyle, half(), this::back), null);
			return;
		}
		paragraph("Check that both phones show this code.");
		buttons(button("NO", theme.buttonStyle, half(), () -> lobby.confirm(false)),
				button("SAME CODE", theme.primaryButtonStyle, half(), () -> lobby.confirm(true)));
	}

	private void lobby() {
		RaceSetup s = lobby.setup();
		boolean host = lobby.isHost();
		float left = 310f * u, right = W * u - left - pad * 2f, row = 48f * u;

		Table top = new Table();
		top.add(label("RACE LOBBY", theme.menuHotStyle, 18f, left, Align.left)).expandX().left();
		delayLabel = new Label("", theme.menuAccentStyle);
		delayLabel.setAlignment(Align.right);
		top.add(delayLabel).width(W * .6f * u).right();
		card.add(top).colspan(2).width(W * u).padBottom(pad).row();

		Table setup = new Table();
		circuitSelector.setValue(s.circuit.displayName.toUpperCase(Locale.US), "", RempitTitleMenu.colorFor(s.circuit));
		scenerySelector.setValue(s.scenery.displayName.toUpperCase(Locale.US), "", RempitTitleMenu.colorFor(s.scenery));
		selector(setup, circuitSelector, left, row, host);
		selector(setup, scenerySelector, left, row, host);

		Table track = new Table();
		float text = host ? left * .68f : left;
		Table names = new Table();
		int align = host ? Align.left : Align.center;
		names.add(label(RempitSeedCodes.name(s.seed).toUpperCase(Locale.US), theme.menuTitleStyle, 16f, text, align)).width(text).row();
		names.add(label("CODE " + RempitSeedCodes.format(s.seed), theme.menuAccentStyle, 13f, text, align)).width(text);
		track.add(names).width(text);
		if (host) track.add(button("CHANGE", theme.chipButtonStyle, left - text, onTrackCode)).width(left - text).height(44f * u);
		setup.add(track).width(left).height(row).padBottom(pad).row();

		float chip = (left - pad) / 2f;
		String time = s.time == RideTime.DAY ? "DAY RIDE" : "NIGHT RIDE";
		String bikes = s.sameBike ? "SAME BIKE" : "FREE CHOICE";
		Table chips = new Table();
		if (host) {
			chips.add(button(time, theme.chipButtonStyle, chip, () -> {
				s.time = s.time == RideTime.DAY ? RideTime.NIGHT : RideTime.DAY;
				lobby.setupChanged();
			})).width(chip).height(44f * u).padRight(pad);
			chips.add(button(bikes, theme.chipButtonStyle, chip, () -> {
				s.sameBike = !s.sameBike;
				lobby.setupChanged();
			})).width(chip).height(44f * u);
		} else {
			chips.add(label(time, theme.menuMutedStyle, 15f, chip, Align.center)).width(chip).height(44f * u).padRight(pad);
			chips.add(label(bikes, theme.menuMutedStyle, 15f, chip, Align.center)).width(chip).height(44f * u);
		}
		setup.add(chips);

		Table riders = new Table();
		rider(riders, lobby.name() + " (you)", lobby.bike(), lobby.isReady(), right);
		rider(riders, lobby.peerName(), lobby.peerBike(), lobby.isPeerReady(), right);
		bikeSelector.setValue(lobby.bike().displayName.toUpperCase(Locale.US), "", RempitTitleMenu.colorFor(lobby.bike()));
		selector(riders, bikeSelector, right, row, lobby.canChooseBike());
		boolean both = lobby.isReady() && lobby.isPeerReady();
		riders.add(label(!both ? "Both riders tap Ready" : host ? "Both ready!" : "Waiting for " + lobby.peerName() + " to start", theme.menuMutedStyle, 13f, right, Align.center))
				.width(right).height(20f * u);

		card.add(setup).width(left).padRight(pad * 2f).top();
		card.add(riders).width(right).top().row();
		card.add().height(pad).row();

		Table bottom = new Table();
		bottom.add(button("LEAVE", theme.buttonStyle, half(), this::back)).width(half()).height(46f * u).padRight(pad);
		if (lobby.canStart()) bottom.add(button("START RACE", theme.primaryButtonStyle, half(), lobby::start)).width(half()).height(46f * u);
		else bottom.add(button(lobby.isReady() ? "NOT READY" : "READY", lobby.isReady() ? theme.buttonStyle : theme.primaryButtonStyle,
				half(), () -> lobby.setReady(!lobby.isReady()))).width(half()).height(46f * u);
		card.add(bottom).colspan(2);
		showDelay();
	}

	private void selector(Table to, Selector selector, float width, float height, boolean enabled) {
		selector.layoutCompact(theme, width, height, 44f * u);
		for (Actor arrow : new Actor[] { selector.prev, selector.next }) arrow.setVisible(enabled);
		to.add(selector.table).width(width).height(height).padBottom(pad).row();
	}

	private void rider(Table to, String name, BikeClass bike, boolean ready, float width) {
		Table row = new Table();
		float text = width * .68f;
		Table names = new Table();
		names.add(label(name, theme.menuTitleStyle, 16f, text, Align.left)).width(text).row();
		names.add(label(bike.displayName, theme.menuMutedStyle, 13f, text, Align.left)).width(text);
		row.add(names).width(text);
		row.add(label(ready ? "READY" : "...", ready ? theme.menuAccentStyle : theme.menuMutedStyle, 15f, width - text, Align.right))
				.width(width - text);
		to.add(row).width(width).height(48f * u).padBottom(pad).row();
	}

	private void showDelay() {
		ClockSync sync = lobby.sync();
		delayLabel.setText(sync.count() < 10 ? "Measuring delay..."
				: "Delay " + sync.delayMs() + " ms, worst " + sync.worstMs() + " ms"
						+ (sync.worstMs() > SLOW ? "  MOVE CLOSER" : ""));
		theme.fit(delayLabel, 14f, W * .6f * u);
	}
}
