package com.keida.naspconstruction;

import java.awt.event.KeyEvent;
import net.runelite.client.input.KeyListener;

/** In the furniture menu 1 picks what's outlined there, so removing and building take the same key. Every press is still a press of the player's, and only ever one key. */
final class BuildKey implements KeyListener
{
	/** What to press for what's outlined, or 0 when that menu isn't open. Its rows are numbered from 1. */
	private volatile char wanted;
	/** What the last press of 1 went in as, or 0 if that was a 1. */
	private char sent;

	void want(int row)
	{
		wanted = row > 0 && row <= 9 ? (char) ('0' + row) : 0;
	}

	@Override
	public void keyPressed(KeyEvent event)
	{
		if (isOne(event))
		{
			sent = wanted;
			change(event);
		}
	}

	@Override
	public void keyTyped(KeyEvent event)
	{
		if (event.getKeyChar() == '1' && sent != 0)
		{
			event.setKeyChar(sent);
		}
	}

	@Override
	public void keyReleased(KeyEvent event)
	{
		if (isOne(event))
		{
			change(event);
			sent = 0;
		}
	}

	/** In the top row, or on the number pad. */
	private static boolean isOne(KeyEvent event)
	{
		return event.getKeyCode() == KeyEvent.VK_1 || event.getKeyCode() == KeyEvent.VK_NUMPAD1;
	}

	private void change(KeyEvent event)
	{
		if (sent != 0)
		{
			// The number keys have the same codes as their characters.
			event.setKeyCode(sent);
			event.setKeyChar(sent);
		}
	}
}
