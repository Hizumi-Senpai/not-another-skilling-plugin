package com.keida.naspsailing;

import com.keida.naspsailing.sailing.Port;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;

/** Says on each courier crate which port it goes to, in the inventory, in hand and in the cargo hold, and outlines the ones to take out here. The labels are from the Sailing plugin. */
class CrateLabels extends WidgetItemOverlay
{
	private final Client client;
	private final SailingGuide guide;
	private final SailingConfig config;
	private final ItemManager itemManager;
	private final TooltipManager tooltips;

	@Inject
	CrateLabels(Client client, SailingGuide guide, SailingConfig config, ItemManager itemManager, TooltipManager tooltips)
	{
		this.client = client;
		this.guide = guide;
		this.config = config;
		this.itemManager = itemManager;
		this.tooltips = tooltips;
		showOnInventory();
		showOnEquipment();
		showOnInterfaces(InterfaceID.SAILING_BOAT_CARGOHOLD, InterfaceID.SAILING_BOAT_CARGOHOLD_SIDE);
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem item)
	{
		Set<Port> ports = guide.getCargo().get(itemId);
		if (ports == null || !config.highlightItems())
		{
			return;
		}
		Rectangle spot = item.getCanvasBounds();
		if (item.getWidget().getId() == InterfaceID.SailingBoatCargohold.ITEMS && guide.getUnload().contains(itemId))
		{
			graphics.drawImage(itemManager.getItemOutline(itemId, item.getQuantity(), Ui.GREEN), spot.x, spot.y, null);
		}
		String text = label(ports);
		graphics.setFont(FontManager.getRunescapeSmallFont());
		graphics.setColor(Color.BLACK);
		graphics.drawString(text, spot.x + 1, spot.y + spot.height);
		graphics.setColor(Ui.GOLD);
		graphics.drawString(text, spot.x, spot.y + spot.height - 1);
		Point mouse = client.getMouseCanvasPosition();
		if (mouse != null && spot.contains(mouse.getX(), mouse.getY()))
		{
			tooltips.add(new Tooltip("Goes to " + ports.stream().map(Port::getLabel).collect(Collectors.joining(" and "))));
		}
	}

	/** Two tasks can have the same kind of crate. */
	static String label(Set<Port> ports)
	{
		return ports.size() == 1 ? ports.iterator().next().getShortName() : ports.size() + " ports";
	}
}
