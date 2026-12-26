package com.keida.nasp;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Points out where to fly on the quetzal map during a guided run. */
class QuetzalOverlay extends Overlay
{
	/** The bird's map and the whistle's map: the icons, then the window they're in. */
	private static final int[][] MAPS = {
		{InterfaceID.QuetzalMenu.ICONS, InterfaceID.QuetzalMenu.CONTENTS},
		{InterfaceID.QuetzalwhistleMenu.ICONS, InterfaceID.QuetzalwhistleMenu.CONTENTS}
	};
	private static final int MARGIN = 4;

	private final Client client;
	private final NaspPlugin plugin;

	@Inject
	QuetzalOverlay(Client client, NaspPlugin plugin)
	{
		this.client = client;
		this.plugin = plugin;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		RunView run = plugin.getRun();
		String stop = run == null || run.next == null ? null : run.next.getQuetzalStop();
		if (stop == null)
		{
			return null;
		}
		for (int[] map : MAPS)
		{
			Widget icons = client.getWidget(map[0]);
			Widget window = client.getWidget(map[1]);
			if (icons != null && window != null && !icons.isHidden())
			{
				draw(graphics, icons, window.getBounds(), stop);
			}
		}
		return null;
	}

	private static void draw(Graphics2D graphics, Widget parent, Rectangle window, String stop)
	{
		List<Rectangle> spots = new ArrayList<>();
		List<QuetzalMap.Icon> icons = new ArrayList<>();
		for (Widget[] children : new Widget[][]{parent.getStaticChildren(), parent.getDynamicChildren(), parent.getNestedChildren()})
		{
			for (Widget child : children == null ? new Widget[0] : children)
			{
				if (child == null || child.isHidden())
				{
					continue;
				}
				Rectangle spot = child.getBounds();
				spots.add(spot);
				icons.add(new QuetzalMap.Icon(child.getModelId(), child.getName(), (int) spot.getCenterX(), (int) spot.getCenterY()));
			}
		}

		int found = QuetzalMap.find(icons, stop);
		if (found >= 0 && window.contains(icons.get(found).x, icons.get(found).y))
		{
			Rectangle spot = spots.get(found);
			graphics.setColor(Sign.GOLD);
			graphics.setStroke(new BasicStroke(3));
			graphics.drawOval(spot.x - MARGIN, spot.y - MARGIN, spot.width + 2 * MARGIN, spot.height + 2 * MARGIN);
		}
		// The name is always there, even when the icon can't be told for sure or is scrolled out of sight.
		Sign.drawAt(graphics, "Fly to " + stop, (int) window.getCenterX(), window.y);
	}
}
