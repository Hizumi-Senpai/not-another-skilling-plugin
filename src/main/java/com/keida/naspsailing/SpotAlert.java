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

/** Says so when there's something to chart right here: the screen lights up once, and a sign stays up until it's done. */
class SpotAlert extends Overlay
{
	/** One slow fade and no blinking, so it's easy on the eyes. */
	private static final int FADE_MILLIS = 900;
	private static final int STRONGEST = 90;

	private final Client client;
	private final Deck deck;
	private final SailingConfig config;
	private final ItemManager itemManager;
	private Chart shown;
	private long since;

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

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Chart ready = deck.getReady();
		if (ready == null || !config.sailAlert())
		{
			return null;
		}
		long now = System.currentTimeMillis();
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
