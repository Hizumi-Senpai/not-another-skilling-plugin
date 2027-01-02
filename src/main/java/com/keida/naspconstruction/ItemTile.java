package com.keida.naspconstruction;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** A square with an item's picture in it, and a bar at the bottom for how far along it is. */
class ItemTile extends JPanel
{
	private static final float FADED = 0.35f;
	private static final int BAR = 3;

	private final boolean faded;
	private final double part;

	/**
	 * @param icons puts an item's picture on a label
	 * @param part how full the bar is, or 0 for no bar
	 */
	ItemTile(BiConsumer<JLabel, Integer> icons, int item, int height, Color back, Color line, boolean faded, double part)
	{
		super(new BorderLayout());
		this.faded = faded;
		this.part = part;
		setBackground(back);
		setBorder(BorderFactory.createLineBorder(line));
		setPreferredSize(new Dimension(0, height));
		JLabel icon = new JLabel();
		icon.setHorizontalAlignment(JLabel.CENTER);
		icons.accept(icon, item);
		add(icon);
	}

	@Override
	protected void paintChildren(Graphics g)
	{
		Graphics2D graphics = (Graphics2D) g.create();
		if (faded)
		{
			graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, FADED));
		}
		super.paintChildren(graphics);
		graphics.dispose();
		if (part > 0)
		{
			g.setColor(Ui.BLUE);
			g.fillRect(1, getHeight() - 1 - BAR, (int) ((getWidth() - 2) * part), BAR);
		}
	}
}
