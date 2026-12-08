/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;

public interface IMeshContext {
	public int getNCopies();
	public void render(ShaderProgram shader);
	public void render(ShaderProgram shader, int copies);
}
