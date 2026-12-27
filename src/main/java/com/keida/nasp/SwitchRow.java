package com.keida.nasp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;

/** A name, a line about it, and an on-off switch. Clicking anywhere on the row flips it. */
class SwitchRow extends JPanel
{
	private static final Color ON = new Color(85, 145, 60);
	private static final int TRACK_WIDTH = 26;
	private static final int TRACK_HEIGHT = 14;

	/** @param flip called on a click, or null if the row is locked */
	SwitchRow(JComponent text, boolean on, Runnable flip)
	{
		super(new BorderLayout(6, 0));
		setOpaque(false);
		add(text, BorderLayout.CENTER);
		add(new Knob(on && flip != null, flip != null), BorderLayout.EAST);
		if (flip == null)
		{
			return;
		}
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseReleased(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1 && contains(e.getPoint()))
				{
					flip.run();
				}
			}
		});
	}

	private static final class Knob extends JComponent
	{
		private final boolean on;
		private final boolean usable;
		private final Color off = Ui.look().line;

		Knob(boolean on, boolean usable)
		{
			this.on = on;
			this.usable = usable;
			setPreferredSize(new Dimension(TRACK_WIDTH, TRACK_HEIGHT));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D graphics = (Graphics2D) g.create();
			graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			int top = (getHeight() - TRACK_HEIGHT) / 2;
			graphics.setColor(on ? ON : off);
			graphics.fillRoundRect(0, top, TRACK_WIDTH, TRACK_HEIGHT, TRACK_HEIGHT, TRACK_HEIGHT);
			graphics.setColor(on ? Color.WHITE : usable ? ColorScheme.LIGHT_GRAY_COLOR : ColorScheme.MEDIUM_GRAY_COLOR);
			graphics.fillOval(on ? TRACK_WIDTH - TRACK_HEIGHT + 2 : 2, top + 2, TRACK_HEIGHT - 4, TRACK_HEIGHT - 4);
			graphics.dispose();
		}
	}
}
