package com.keida.nasp;

import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;

/** One skill's page in the side panel. */
abstract class Page extends JPanel
{
	Page()
	{
		super(new DynamicGridLayout(0, 1, 0, 3));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
	}
}
