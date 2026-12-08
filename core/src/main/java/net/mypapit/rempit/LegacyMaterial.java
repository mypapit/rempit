/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureWrap;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

public class LegacyMaterial {
	public final String name;
	public Texture diffuseTexture;
	public TextureWrap uWrap = TextureWrap.ClampToEdge;
	public TextureWrap vWrap = TextureWrap.ClampToEdge;
	public Color ambientColor = new Color(Color.WHITE);
	public Color diffuseColor = new Color(Color.WHITE);
	public Color specularColor = new Color(Color.WHITE);
	public Color shininessColor = new Color(Color.WHITE);

	public LegacyMaterial(String name) {
		this.name = name;
	}

	public void setTextureWrap(TextureWrap uWrap, TextureWrap vWrap) {
		this.uWrap = uWrap;
		this.vWrap = vWrap;
		if (diffuseTexture != null) {
			diffuseTexture.setWrap(uWrap, vWrap);
		}
	}

	public void bind(ShaderProgram shader) {
		if (diffuseTexture != null) {
			Gdx.gl20.glActiveTexture(GL20.GL_TEXTURE0);
			diffuseTexture.setWrap(uWrap, vWrap);
			diffuseTexture.bind(0);
			shader.setUniformi("diffuseTexture", 0);
		}
		shader.setUniformf("ambientColor", ambientColor);
		shader.setUniformf("diffuseColor", diffuseColor);
		shader.setUniformf("specularColor", specularColor);
		shader.setUniformf("shininessColor", shininessColor);
	}
}
