package com.keida.nasp;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.KeyCode;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Says what the outlines in the inventory are for when there's something to drop, or a stamina potion to drink. Over the player's head, until they drag it somewhere else. */
class DropSign extends SignBox
{
	private final Client client;
	private final NaspPlugin plugin;
	private final NaspConfig config;

	@Inject
	DropSign(Client client, NaspPlugin plugin, NaspConfig config)
	{
		super(plugin);
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DETACHED);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		boolean drink = plugin.shouldDrink();
		String drop = plugin.getDropping();
		if (drop == null && !drink && plugin.getRun() != null && client.isKeyPressed(KeyCode.KC_ALT))
		{
			// Alt is for dragging things around, and there isn't always something to do just then.
			drop = "empty buckets";
		}
		if (drop == null && !drink || !config.highlightItems())
		{
			return null;
		}
		boolean placed = getPreferredLocation() != null || getPreferredPosition() != null;
		Point usual = new Point(client.getViewportXOffset() + (client.getViewportWidth() - getBounds().width) / 2, client.getViewportYOffset() + client.getViewportHeight() / 4);
		if (!placed && !usual.equals(getBounds().getLocation()))
		{
			// Goes there from the next frame on, and by then its size is known.
			getBounds().setLocation(usual);
			graphics.setClip(0, 0, 0, 0);
		}
		if (drink && drop != null)
		{
			line("Drop your " + drop);
		}
		line("Highlighted in your bag", Sign.GOLD);
		return draw(graphics, drink ? "Low energy: drink stamina" : "Drop your " + drop, Color.WHITE);
	}
}
