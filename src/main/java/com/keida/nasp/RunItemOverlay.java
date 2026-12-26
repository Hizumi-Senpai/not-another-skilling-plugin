package com.keida.nasp;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.OverlayUtil;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/** Outlines what the next run needs in the bank and inventory. */
class RunItemOverlay extends WidgetItemOverlay
{
	private static final Color OUTLINE = new Color(120, 220, 90);
	private static final Color TEXT = new Color(240, 200, 90);

	private final ItemManager itemManager;
	private final NaspPlugin plugin;
	private final NaspConfig config;
	private Set<Integer> items = Set.of();
	/** What to write on an item in the bank, while there's packing to do. */
	private Map<Integer, String> amounts = Map.of();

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
		Packing packing = plugin.getPackingList();
		if (packing != null)
		{
			amounts = packing.getToTake().stream().collect(Collectors.toMap(l -> l.need.getItemId(),
				l -> l.noted ? Format.number(l.getTakeNow()) + " noted" : "take " + Format.number(l.getTakeNow())));
			items = amounts.keySet();
			return;
		}
		amounts = Map.of();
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

		String text = amounts.get(itemManager.canonicalize(itemId));
		if (text != null && item.getWidget().getId() == InterfaceID.Bankmain.ITEMS)
		{
			graphics.setFont(FontManager.getRunescapeSmallFont());
			int x = spot.x + spot.width - graphics.getFontMetrics().stringWidth(text);
			OverlayUtil.renderTextLocation(graphics, new Point(x, spot.y + spot.height), text, TEXT);
		}
	}
}
