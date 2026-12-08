/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.scenes.scene2d.Stage;

public interface IMotorcycleControlButtonUI {
	public void addToUI(Stage stage);
	public void resize(int width, int height);
	public void update();
}
