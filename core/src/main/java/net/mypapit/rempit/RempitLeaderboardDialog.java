/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.List;
import java.util.Locale;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.GameMode;
import net.mypapit.rempit.RempitLeaderboardStore.Entry;
import net.mypapit.rempit.RempitUiTheme.SpringState;
import net.mypapit.rempit.track.CircuitPreset;

/**
 * Arcade highscore board. Tabs filter by mode, circuit and bike; every row has a RACE
 * button that loads that exact track, circuit, mode and bike.
 */
public class RempitLeaderboardDialog {
	public interface RaceListener {
		void onRaceTrack(Entry entry);
	}

	private final RempitUiTheme theme;
	private Runnable onClickSound;
	private RaceListener raceListener;

	private final Table scrimRoot;
	private final Table card;
	private final Label headingLabel;
	private final Table filterTable;
	private final Table rowsTable;
	private final TextButton doneButton;

	private final SpringState openSpring = new SpringState();
	private boolean open = false;
	private int highlightedRank = -1;
	private int lastWidth = 800;
	private int lastHeight = 480;
	private float lastSafeLeft, lastSafeTop, lastSafeRight, lastSafeBottom;

	private GameMode filterMode = GameMode.STUNTS;
	private CircuitPreset filterCircuit = CircuitPreset.CLASSIC;
	/** Null shows all bikes merged. */
	private BikeClass filterBike = null;

	public RempitLeaderboardDialog(RempitUiTheme theme) {
		this.theme = theme;

		scrimRoot = new Table();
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

		card = new Table();
		card.setBackground(theme.panelDrawable);
		card.setTransform(true);

		headingLabel = new Label("HIGHSCORES", theme.hotStyle);
		headingLabel.setAlignment(Align.center);

		filterTable = new Table();
		rowsTable = new Table();

		doneButton = new TextButton("BACK", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(doneButton);
		doneButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				hide();
			}
		});

		scrimRoot.add(card);
	}

	private void click() {
		if (onClickSound != null) onClickSound.run();
	}

	public void setOnClickSound(Runnable onClickSound) {
		this.onClickSound = onClickSound;
	}

	public void setRaceListener(RaceListener raceListener) {
		this.raceListener = raceListener;
	}

	public void addToStage(Stage stage) {
		stage.addActor(scrimRoot);
	}

	/** Opens on the current race setup; highlightRank marks a just-saved run (1-based) or -1. */
	public void show(int highlightRank) {
		this.highlightedRank = highlightRank;
		filterMode = ConfigHelper.getGameMode();
		filterCircuit = ConfigHelper.getCircuit();
		filterBike = highlightRank > 0 ? ConfigHelper.getBikeClass() : null;
		resize(lastWidth, lastHeight, lastSafeLeft, lastSafeTop, lastSafeRight, lastSafeBottom);
		open = true;
		scrimRoot.setVisible(true);
		scrimRoot.toFront();
		if (ConfigHelper.isReducedMotion()) {
			openSpring.snap(1f);
			card.setScale(1f);
			scrimRoot.getColor().a = 1f;
		} else {
			openSpring.snap(0.86f);
			openSpring.velocity = 1.6f;
		}
	}

	public void hide() {
		if (!open) return;
		open = false;
		scrimRoot.setVisible(false);
	}

	public boolean isOpen() {
		return open;
	}

	public void update(float delta) {
		if (!open) return;
		float s = openSpring.step(1f, delta);
		card.setOrigin(Align.center);
		card.setScale(s);
		float a = Math.max(0f, Math.min(1f, (s - 0.84f) / 0.16f));
		Color c = scrimRoot.getColor();
		c.a = ConfigHelper.isReducedMotion() ? 1f : a;
	}

	private float cardWidth() {
		return Math.min(lastWidth - lastSafeLeft - lastSafeRight - lastHeight * 0.06f, Math.max(560f, lastHeight * 1.9f));
	}

	private TextButton chip(String text, boolean selected, final Runnable action) {
		TextButton b = new TextButton(text, selected ? theme.chipSelectedStyle : theme.chipButtonStyle);
		b.getLabel().setFontScale(0.70f);
		b.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				highlightedRank = -1;
				action.run();
				rebuild();
			}
		});
		return b;
	}

	private void rebuildFilters() {
		filterTable.clearChildren();
		float cardW = cardWidth();
		float pad = Math.max(5f, lastHeight * 0.010f);
		float chipH = Math.max(30f, lastHeight * 0.062f);

		Table modes = new Table();
		for (final GameMode m : GameMode.values()) {
			modes.add(chip(m.displayName.toUpperCase(Locale.US), m == filterMode, new Runnable() {
				@Override
				public void run() {
					filterMode = m;
				}
			})).width(cardW * 0.24f).height(chipH).padRight(pad);
		}
		filterTable.add(modes).padBottom(pad).row();

		Table circuits = new Table();
		final int circuitCount = CircuitPreset.values().length;
		final float circuitChipW = Math.min(cardW * 0.225f, (cardW * 0.97f - pad * circuitCount) / circuitCount);
		for (final CircuitPreset c : CircuitPreset.values()) {
			circuits.add(chip(c.displayName.toUpperCase(Locale.US), c == filterCircuit, new Runnable() {
				@Override
				public void run() {
					filterCircuit = c;
				}
			})).width(circuitChipW).height(chipH).padRight(pad);
		}
		filterTable.add(circuits).padBottom(pad).row();

		Table bikes = new Table();
		bikes.add(chip("ALL BIKES", filterBike == null, new Runnable() {
			@Override
			public void run() {
				filterBike = null;
			}
		})).width(cardW * 0.18f).height(chipH).padRight(pad);
		for (final BikeClass b : BikeClass.values()) {
			bikes.add(chip(b.displayName.toUpperCase(Locale.US), b == filterBike, new Runnable() {
				@Override
				public void run() {
					filterBike = b;
				}
			})).width(cardW * 0.22f).height(chipH).padRight(pad);
		}
		filterTable.add(bikes);
	}

	private void rebuildRows() {
		rowsTable.clearChildren();
		float cardW = cardWidth();
		float wRank = cardW * 0.06f;
		float wName = cardW * 0.20f;
		float wScore = cardW * 0.15f;
		float wTrack = cardW * 0.30f;
		float wBike = cardW * 0.15f;
		float wRace = cardW * 0.11f;
		float rowPad = Math.max(3f, lastHeight * 0.006f);
		float raceH = Math.max(26f, lastHeight * 0.052f);
		boolean time = filterMode == GameMode.TIME;
		boolean outlaw = filterMode == GameMode.OUTLAW;

		addHeaderCell("#", wRank, Align.center, rowPad);
		addHeaderCell("RIDER", wName, Align.left, rowPad);
		addHeaderCell(outlaw ? "POS / TIME" : time ? "TIME" : "MARKS", wScore, Align.right, rowPad);
		addHeaderCell("TRACK", wTrack, Align.center, rowPad);
		addHeaderCell("BIKE", wBike, Align.left, rowPad);
		addHeaderCell("", wRace, Align.center, rowPad);
		rowsTable.row();

		List<Entry> entries = RempitLeaderboardStore.query(filterMode, filterCircuit, filterBike, null);
		if (entries.isEmpty()) {
			Label empty = new Label(outlaw ? "Finish an Outlaw race to set the first record!" : time
					? "No times yet. Finish a Time Attack run to set the first record!"
					: "No marks yet. Pull some stunts and set the first record!", theme.accentStyle);
			empty.setAlignment(Align.center);
			empty.setFontScale(0.8f);
			rowsTable.add(empty).colspan(6).padTop(rowPad * 6f).padBottom(rowPad * 6f).row();
			return;
		}

		int limit = Math.min(8, entries.size());
		for (int i = 0; i < limit; i++) {
			int rank = i + 1;
			final Entry e = entries.get(i);
			boolean highlight = rank == highlightedRank;
			Label.LabelStyle style = highlight ? theme.titleStyle : (rank == 1 ? theme.hotStyle : theme.bodyStyle);
			addValueCell(Integer.toString(rank), wRank, Align.center, rowPad, style);
			addValueCell(e.name, wName, Align.left, rowPad, style);
			addValueCell(outlaw ? e.marks + " / " + RempitLeaderboardStore.formatTime(e.timeMs) : time ? RempitLeaderboardStore.formatTime(e.timeMs) : Integer.toString(e.marks), wScore, Align.right,
					rowPad, style);
			addValueCell(RempitSeedCodes.name(e.seed) + "  " + RempitSeedCodes.format(e.seed), wTrack, Align.center, rowPad,
					theme.mutedStyle);
			addValueCell(e.bike.displayName, wBike, Align.left, rowPad, theme.mutedStyle);
			TextButton race = new TextButton("RACE", theme.chipButtonStyle);
			race.getLabel().setFontScale(0.66f);
			race.addListener(new ClickListener() {
				@Override
				public void clicked(InputEvent event, float x, float y) {
					click();
					if (raceListener != null) {
						hide();
						raceListener.onRaceTrack(e);
					}
				}
			});
			rowsTable.add(race).width(wRace).height(raceH).padBottom(rowPad);
			rowsTable.row();
		}
	}

	private void addHeaderCell(String text, float width, int align, float padBottom) {
		Label lbl = new Label(text, theme.accentStyle);
		lbl.setAlignment(align);
		lbl.setFontScale(0.72f);
		rowsTable.add(lbl).width(width).padBottom(padBottom * 1.6f);
	}

	private void addValueCell(String text, float width, int align, float padBottom, Label.LabelStyle style) {
		Label lbl = new Label(text, style);
		lbl.setAlignment(align);
		lbl.setFontScale(0.78f);
		lbl.setEllipsis(true);
		rowsTable.add(lbl).width(width).padBottom(padBottom);
	}

	private void rebuild() {
		resize(lastWidth, lastHeight, lastSafeLeft, lastSafeTop, lastSafeRight, lastSafeBottom);
	}

	public void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		this.lastWidth = width;
		this.lastHeight = height;
		this.lastSafeLeft = safeLeft;
		this.lastSafeTop = safeTop;
		this.lastSafeRight = safeRight;
		this.lastSafeBottom = safeBottom;

		float cardW = cardWidth();
		float btnH = Math.max(38f, height * 0.08f);
		float pad = Math.max(6f, height * 0.013f);

		headingLabel.setFontScale(1.05f);
		scrimRoot.pad(safeTop + pad, safeLeft + pad, safeBottom + pad, safeRight + pad);

		rebuildFilters();
		rebuildRows();

		card.clearChildren();
		card.pad(pad * 1.2f, pad * 1.6f, pad * 1.2f, pad * 1.6f);
		card.add(headingLabel).padBottom(pad * 0.6f).row();
		card.add(filterTable).padBottom(pad).row();
		card.add(rowsTable).width(cardW).top().padBottom(pad).row();
		card.add(doneButton).width(Math.min(cardW * 0.3f, 260f)).height(btnH).row();
		card.pack();
	}
}
