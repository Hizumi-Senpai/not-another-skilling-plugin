package com.keida.nasp;

import static com.keida.nasp.Ui.label;
import static com.keida.nasp.Ui.line;

import java.awt.Container;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.PluginPanel;

/** The side panel, with the Farming page in it. */
class Pages extends PluginPanel
{
	/** Always on screen, so a screenshot or recording shows which version it's about. */
	private static final String VERSION = "0.36.0";

	Pages(Page page)
	{
		setBackground(Ui.BACK);
		JPanel top = line(label("NASP-Farming", Ui.DIM), null, label(VERSION, Ui.DIM));
		top.setBorder(new EmptyBorder(0, 2, 3, 2));
		add(top);
		add(page);
	}

	@Override
	public void addNotify()
	{
		super.addNotify();
		// What's below the page when it's a short one.
		Container parent = getParent();
		parent.setBackground(Ui.BACK);
	}
}
