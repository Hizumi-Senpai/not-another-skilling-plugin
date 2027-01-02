package com.keida.naspsailing;

import com.keida.naspsailing.core.Supply;
import com.keida.naspsailing.sailing.Chart;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Says so when there's something to chart right here, or something else to know about at sea: the screen lights up once, with a sign. */
class SpotAlert extends Overlay
{
	/** One slow fade and no blinking, so it's easy on the eyes. */
	private static final int FADE_MILLIS = 900;
	private static final int STRONGEST = 90;
	/** How long a sign that isn't about charting stays up, and how long until it can be about the same thing again. */
	private static final int SIGN_MILLIS = 5_000;
	private static final int AGAIN_MILLIS = 60_000;

	private final Client client;
	private final Deck deck;
	private final SailingConfig config;
	private final ItemManager itemManager;
	private Chart shown;
	private long since;
	private volatile String title;
	private volatile String todo;
	private volatile long said;

	@Inject
	SpotAlert(Client client, Deck deck, SailingConfig config, ItemManager itemManager)
	{
		this.client = client;
		this.deck = deck;
		this.config = config;
		this.itemManager = itemManager;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	/** Puts up a sign for a moment. The same one doesn't come back right away. */
	void say(String title, String todo)
	{
		long now = System.currentTimeMillis();
		if (!todo.equals(this.todo) || now - said > AGAIN_MILLIS)
		{
			this.title = title;
			this.todo = todo;
			said = now;
		}
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Chart ready = deck.getReady();
		long now = System.currentTimeMillis();
		if (ready == null || !config.sailAlert())
		{
			if (todo != null && now - said < SIGN_MILLIS)
			{
				draw(graphics, client.getCanvasWidth(), client.getCanvasHeight(), strength(now - said), title, null, todo);
			}
			return null;
		}
		// Drifting off a spot and back on doesn't count as new.
		if (ready != shown)
		{
			shown = ready;
			since = now;
		}
		Supply tool = deck.getTool();
		draw(graphics, client.getCanvasWidth(), client.getCanvasHeight(), strength(now - since),
			deck.getStep() == Deck.Step.DRINK ? "You've got the bottle!" : "You're at the spot!", tool == null ? null : itemManager.getImage(tool.getItemId()), deck.getClose());
		return null;
	}

	/** How strong the light is this long after getting there. */
	static int strength(long millis)
	{
		return millis < 0 || millis >= FADE_MILLIS ? 0 : (int) (STRONGEST * (FADE_MILLIS - millis) / FADE_MILLIS);
	}

	static void draw(Graphics2D graphics, int width, int height, int strength, String title, BufferedImage icon, String todo)
	{
		if (strength > 0)
		{
			graphics.setColor(new Color(Sign.GOLD.getRed(), Sign.GOLD.getGreen(), Sign.GOLD.getBlue(), strength));
			graphics.fillRect(0, 0, width, height);
		}
		Sign.draw(graphics, icon, title, todo, width / 2, height / 3);
	}
}
