package com.keida.nasp;

import java.awt.Color;

/** How the side panel looks. Every page is made of the same pieces, arranged and coloured by one of these. */
public enum Look
{
	MINIMAL("Minimalist", 0x282828, 0x282828, 0x3f3f3f, 0xc6c6c6, 0xffffff, 0xa5a5a5, 0xffffff, 0x9a9a9a, 0x4a4a4a),
	TIDY("Tidy", 0x282828, 0x1e1e1e, 0x3f3f3f, 0xffffff, 0xffffff, 0xa5a5a5, 0xf0c85a, 0xdc8a00, 0xb46f00),
	BOARD("Patch board", 0x282828, 0x1e1e1e, 0x3f3f3f, 0xffffff, 0xffffff, 0xa5a5a5, 0xf0c85a, 0, 0),
	ALMANAC("Almanac", 0x2a2119, 0x3a2d20, 0x7a5530, 0xf6ead0, 0xf6ead0, 0xc9b48a, 0xf6d463, 0xd9a328, 0x3f6b2c);

	private final String label;
	final Color back;
	final Color card;
	final Color line;
	final Color title;
	final Color text;
	final Color dim;
	/** What to do now. */
	final Color now;
	/** Bars and the main button, or black to use the skill's own colour. */
	final Color bar;
	final Color button;

	Look(String label, int back, int card, int line, int title, int text, int dim, int now, int bar, int button)
	{
		this.label = label;
		this.back = new Color(back);
		this.card = new Color(card);
		this.line = new Color(line);
		this.title = new Color(title);
		this.text = new Color(text);
		this.dim = new Color(dim);
		this.now = new Color(now);
		this.bar = new Color(bar);
		this.button = new Color(button);
	}

	Look next()
	{
		return values()[(ordinal() + 1) % values().length];
	}

	@Override
	public String toString()
	{
		return label;
	}
}
