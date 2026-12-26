package com.keida.nasp;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/** Outlines what the next run needs in the bank and inventory. */
class RunItemOverlay extends WidgetItemOverlay
{
	private static final Color OUTLINE = new Color(120, 220, 90);

	private final ItemManager itemManager;
	private final NaspPlugin plugin;
	private final NaspConfig config;
	private Set<Integer> items = Set.of();

	@Inject
	RunItemOverlay(ItemManager itemManager, NaspPlugin plugin, NaspConfig config)
	{
		this.itemManager = itemManager;
		this.plugin = plugin;
		this.config = config;
		showOnBank();
		showOnInventory();
	}

	void refresh()
	{
		View view = plugin.getView();
		items = view == null || view.due == 0 ? Set.of() : view.runItems;
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem item)
	{
		if (items.isEmpty() || plugin.getView() == null || !config.highlightItems() || !items.contains(itemManager.canonicalize(itemId)))
		{
			return;
		}
		Rectangle spot = item.getCanvasBounds();
		BufferedImage outline = itemManager.getItemOutline(itemId, item.getQuantity(), OUTLINE);
		graphics.drawImage(outline, spot.x, spot.y, null);
	}
}
