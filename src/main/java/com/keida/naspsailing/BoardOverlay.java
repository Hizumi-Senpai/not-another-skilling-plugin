package com.keida.naspsailing;

import com.keida.naspsailing.sailing.Courier;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** On a port's notice board: what every courier task gives, with the best ones to take outlined. In the cargo hold: the tools. */
class BoardOverlay extends Overlay
{
	private static final Color SHADE = new Color(0, 0, 0, 170);

	private final Client client;
	private final SailingGuide guide;

	@Inject
	BoardOverlay(Client client, SailingGuide guide)
	{
		this.client = client;
		this.guide = guide;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Widget tools = guide.isGuiding() && guide.getHoldTools() != null ? client.getWidget(InterfaceID.SailingBoatCargohold.TOOLS) : null;
		if (tools != null && !tools.isHidden())
		{
			Rectangle spot = tools.getBounds();
			graphics.setColor(Sign.GOLD);
			graphics.setStroke(new BasicStroke(3));
			graphics.drawRect(spot.x, spot.y, spot.width - 1, spot.height - 1);
		}
		Map<Integer, Courier> offers = guide.getOffers();
		Widget board = offers.isEmpty() ? null : client.getWidget(InterfaceID.PortTaskBoard.CONTAINER);
		Widget details = client.getWidget(InterfaceID.PortTaskInfo.WINDOW);
		Widget[] notes = board == null || board.isHidden() || (details != null && !details.isHidden()) ? null : board.getDynamicChildren();
		if (notes == null)
		{
			return null;
		}
		graphics.setFont(FontManager.getRunescapeSmallFont());
		for (Widget note : notes)
		{
			Courier task = offers.get(SailingGuide.rowOf(note));
			if (task != null && !note.isHidden())
			{
				draw(graphics, note.getBounds(), task, guide.getPicks().contains(task.getRow()));
			}
		}
		return null;
	}

	static void draw(Graphics2D graphics, Rectangle spot, Courier task, boolean pick)
	{
		String xp = Format.number(task.getXp()) + " xp";
		FontMetrics metrics = graphics.getFontMetrics();
		int width = metrics.stringWidth(xp) + 6;
		int x = spot.x + (spot.width - width) / 2;
		int y = spot.y + spot.height - metrics.getHeight() - 2;
		graphics.setColor(SHADE);
		graphics.fillRect(x, y, width, metrics.getHeight());
		graphics.setColor(pick ? Sign.GOLD : Color.WHITE);
		graphics.drawString(xp, x + 3, y + metrics.getAscent());
		if (pick)
		{
			graphics.setStroke(new BasicStroke(3));
			graphics.drawRect(spot.x, spot.y, spot.width - 1, spot.height - 1);
		}
	}
}
