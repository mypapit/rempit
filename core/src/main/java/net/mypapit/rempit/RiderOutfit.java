/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

/**
 * The colours one rider wears. Immutable. {@link #pack()} fits in 16 bits, for saving and for
 * sending to another phone.
 */
public final class RiderOutfit {
	/** Packed values store the order: add new garments at the end. */
	public enum Garment {
		SHIRT("Shirt", "uShirt", Dye.WHITE),
		TROUSERS("Trousers", "uTrousers", Dye.BLACK),
		HELMET("Helmet", "uHelmet", Dye.BLACK),
		GLOVES_BOOTS("Gloves & Boots", "uGlovesBoots", Dye.BLACK);

		public final String displayName;
		final String uniform;
		/** What the rider's texture already shows. */
		final Dye stock;

		Garment(String displayName, String uniform, Dye stock) {
			this.displayName = displayName;
			this.uniform = uniform;
			this.stock = stock;
		}
	}

	/** Packed values store the order: add new colours at the end, up to 16. */
	public enum Dye {
		WHITE("White", 1f, 1f, 1f),
		BLACK("Black", .05f, .05f, .06f),
		RED("Red", .86f, .05f, .07f),
		ORANGE("Orange", 1f, .40f, .02f),
		YELLOW("Yellow", 1f, .82f, .05f),
		GREEN("Green", .05f, .62f, .20f),
		CYAN("Cyan", .05f, .78f, .88f),
		BLUE("Blue", .07f, .22f, .85f),
		PURPLE("Purple", .48f, .12f, .78f),
		PINK("Pink", 1f, .30f, .62f);

		public final String displayName;
		public final Color color;

		Dye(String displayName, float r, float g, float b) {
			this.displayName = displayName;
			this.color = new Color(r, g, b, 1f);
		}

		/** Hard to tell apart on another rider at some distance, by day or at night. */
		boolean looksLike(Dye other) {
			return this == other || alike(this, other) || alike(other, this);
		}

		private static boolean alike(Dye a, Dye b) {
			switch (a) {
			case WHITE:
				return b == CYAN || b == BLUE;
			case CYAN:
				return b == BLUE;
			case BLUE:
				return b == PURPLE;
			case ORANGE:
				return b == YELLOW || b == RED;
			default:
				return false;
			}
		}
	}

	private static final int BITS = 4;
	private static final int MASK = (1 << BITS) - 1;
	private static final Garment[] GARMENTS = Garment.values();
	private static final Dye[] DYES = Dye.values();

	/** White shirt with black trousers, helmet, gloves and boots, as in the original game. */
	public static final RiderOutfit STOCK = stock();

	private final int packed;

	private RiderOutfit(int packed) {
		this.packed = packed;
	}

	private static RiderOutfit stock() {
		int packed = 0;
		for (Garment g : GARMENTS) packed |= g.stock.ordinal() << g.ordinal() * BITS;
		return new RiderOutfit(packed);
	}

	public int pack() {
		return packed;
	}

	/** Any int is safe: a colour this version does not know becomes the garment's stock colour. */
	public static RiderOutfit unpack(int packed) {
		RiderOutfit outfit = STOCK;
		for (Garment g : GARMENTS) {
			int dye = packed >>> g.ordinal() * BITS & MASK;
			if (dye < DYES.length) outfit = outfit.with(g, DYES[dye]);
		}
		return outfit;
	}

	public Dye get(Garment garment) {
		return DYES[packed >>> garment.ordinal() * BITS & MASK];
	}

	public RiderOutfit with(Garment garment, Dye dye) {
		int shift = garment.ordinal() * BITS;
		return new RiderOutfit(packed & ~(MASK << shift) | dye.ordinal() << shift);
	}

	/**
	 * These clothes, or the same with another shirt when the two shirts are hard to tell apart.
	 * The shirt is what shows most from behind.
	 */
	public RiderOutfit apartFrom(RiderOutfit other) {
		Dye theirs = other.get(Garment.SHIRT);
		if (!get(Garment.SHIRT).looksLike(theirs)) return this;
		return with(Garment.SHIRT, Dye.RED.looksLike(theirs) ? Dye.WHITE : Dye.RED);
	}

	/** Colours the rider drawn next. Call {@link #clear} afterwards: every model shares the shader. */
	void apply(ShaderProgram shader) {
		shader.setUniformi("uOutfit", 1);
		for (Garment g : GARMENTS) {
			Dye dye = get(g);
			// Alpha 0 leaves the texture as it is, so stock clothes look exactly as before.
			shader.setUniformf(g.uniform, dye.color.r, dye.color.g, dye.color.b, dye == g.stock ? 0f : 1f);
		}
	}

	static void clear(ShaderProgram shader) {
		shader.setUniformi("uOutfit", 0);
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof RiderOutfit && ((RiderOutfit) o).packed == packed;
	}

	@Override
	public int hashCode() {
		return packed;
	}
}
