package com.keida.naspconstruction;

import static com.keida.naspconstruction.Ui.label;
import static com.keida.naspconstruction.Ui.line;

import java.awt.Container;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.PluginPanel;

/** The side panel, with the Construction page in it. */
class Pages extends PluginPanel
{
	/** Always on screen, so a screenshot or recording shows which version it's about. */
	private static final String VERSION = "0.1.14";

	/** Whether the player is looking at it. */
	private volatile boolean open;

	Pages(Page page)
	{
		setBackground(Ui.BACK);
		JPanel top = line(label("NASP-Construction", Ui.DIM), null, label(VERSION, Ui.DIM));
		top.setBorder(new EmptyBorder(0, 2, 3, 2));
		add(top);
		add(page);
	}

	boolean isOpen()
	{
		return open;
	}

	@Override
	public void onActivate()
	{
		open = true;
	}

	@Override
	public void onDeactivate()
	{
		open = false;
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
