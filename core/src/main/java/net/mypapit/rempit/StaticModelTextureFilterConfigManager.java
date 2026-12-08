/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.ArrayList;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;

public class StaticModelTextureFilterConfigManager {
	private static final ArrayList<Texture> textures = new ArrayList<Texture>();

	public static void add(Texture t) {
		if (t != null && !textures.contains(t)) {
			textures.add(t);
		}
	}

	public static void remove(Texture t) {
		textures.remove(t);
	}

	public static void add(LegacyModel m) {
		if (m == null) return;
		for (LegacySubMesh mesh : m.getSubMeshes()) {
			if (mesh.material != null && mesh.material.diffuseTexture != null) {
				add(mesh.material.diffuseTexture);
			}
		}
	}

	public static void remove(LegacyModel m) {
		if (m == null) return;
		for (LegacySubMesh mesh : m.getSubMeshes()) {
			if (mesh.material != null && mesh.material.diffuseTexture != null) {
				remove(mesh.material.diffuseTexture);
			}
		}
	}

	public static void updateFilter() {
		boolean linear = ConfigHelper.turnOnModelTextureLinearFilter();
		for (Texture t : textures) {
			if (linear) {
				TextureFilter min = t.getTextureData().useMipMaps()
						? TextureFilter.MipMapLinearLinear
						: TextureFilter.Linear;
				t.setFilter(min, TextureFilter.Linear);
			} else {
				t.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
			}
		}
	}

	public static void disposeAll() {
		textures.clear();
	}
}
