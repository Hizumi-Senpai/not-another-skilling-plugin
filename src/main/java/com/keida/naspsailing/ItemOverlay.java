package com.keida.naspsailing;

import com.keida.naspsailing.core.Supply;
import com.keida.naspsailing.sailing.RepairKit;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;

/** Outlines what to take out of the bank, and what to use from the inventory: a teleport, a charting tool or a repair kit. */
class ItemOverlay extends WidgetItemOverlay
{
	/** How far into the bank Bank Tags' own buttons go. */
	private static final int TAG_BUTTONS = 41;

	private final ItemManager itemManager;
	private final NaspSailingPlugin plugin;
	private final SailingConfig config;
	private final Client client;
	private final TooltipManager tooltips;
	/** What to click in the inventory and the word to put on it. Nothing stands for what the item does by itself, and null for no word. */
	private Map<Integer, String> items = Map.of();
	/** The packing list by item, while the bank is open and there's something on it. */
	private Map<Integer, Packing.Line> lines = Map.of();
	/** The first item in our bank tab, or null. */
	private Packing.Line first;
	private int left;
	/** The jump to make next when what it takes isn't one of the teleports we know, or null. */
	private Hop other;

	@Inject
	ItemOverlay(ItemManager itemManager, NaspSailingPlugin plugin, SailingConfig config, Client client, TooltipManager tooltips)
	{
		this.itemManager = itemManager;
		this.plugin = plugin;
		this.config = config;
		this.client = client;
		this.tooltips = tooltips;
		showOnBank();
		showOnInventory();
		showOnEquipment();
	}

	void refresh()
	{
		Packing packing = plugin.getPackingList();
		lines = packing == null ? Map.of() : packing.getLines().stream().collect(Collectors.toMap(l -> l.need.getItemId(), l -> l));
		first = packing == null ? null : packing.inOrder(plugin::isWrongWay).stream().findFirst().orElse(null);
		left = packing == null ? 0 : packing.getToTake().size();
		Hop next = plugin.isBankOpen() ? null : plugin.getNextHop();
		Set<Integer> teleports = next == null ? new HashSet<>() : Teleport.itemsFor(next.getWays());
		other = next != null && next.id <= 0 && teleports.isEmpty() ? next : null;
		Supply tool = plugin.getChartingTool();
		RepairKit kit = plugin.getRepairKit();
		items = packing != null ? Map.of() : say(tool != null ? Set.of(tool.getItemId()) : kit != null ? Set.of(kit.getItemId()) : teleports, "");
	}

	/** The same word for all of them, or null. */
	private static Map<Integer, String> say(Collection<Integer> items, String word)
	{
		Map<Integer, String> words = new HashMap<>();
		items.forEach(i -> words.put(i, word));
		return words;
	}

	private boolean isOther(int item)
	{
		return other != null && Teleport.isFor(itemManager.getItemComposition(item).getName(), other.getWays());
	}

	/** @param word what to do with it, nothing for what the item does by itself, or null for only an outline */
	private void mark(Graphics2D graphics, int itemId, WidgetItem item, String word)
	{
		Rectangle spot = item.getCanvasBounds();
		if (word == null || config.itemStyle() != ItemStyle.WORD)
		{
			BufferedImage outline = itemManager.getItemOutline(itemId, item.getQuantity(), Ui.GREEN);
			graphics.drawImage(outline, spot.x, spot.y, null);
		}
		if (word != null && config.itemStyle() != ItemStyle.OUTLINE)
		{
			BankLabels.word(graphics, spot, word.isEmpty() ? BankLabels.action(itemManager.getItemComposition(itemId).getInventoryActions()) : word);
		}
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem item)
	{
		if (items.isEmpty() && lines.isEmpty() && other == null)
		{
			return;
		}
		int id = itemManager.canonicalize(itemId);
		Rectangle spot = item.getCanvasBounds();
		Packing.Line line = lines.get(id);
		boolean inBank = item.getWidget().getId() == InterfaceID.Bankmain.ITEMS;
		// Clicking what's in the inventory would put it back in the bank.
		boolean take = line != null && line.getTakeNow() > 0 && inBank;
		if (config.highlightItems() && (take || itemId == id && (items.containsKey(id) || isOther(id))))
		{
			mark(graphics, itemId, item, WidgetUtil.componentToInterface(item.getWidget().getId()) == InterfaceID.INVENTORY ? items.getOrDefault(id, isOther(id) ? "" : null) : null);
		}
		if (line == null || !inBank)
		{
			return;
		}
		if (!plugin.isBankTabShowing())
		{
			if (config.highlightItems())
			{
				BankLabels.badge(graphics, spot, line);
			}
			return;
		}
		boolean wrong = plugin.isWrongWay(line);
		String heading = line == first ? BankLabels.heading(line, wrong, left) : null;
		if (heading != null)
		{
			BankLabels.heading(graphics, spot, heading, line.getTakeNow() > 0 && !wrong);
		}
		BankLabels.under(graphics, spot, item.getWidget().getParent().getBounds().x + TAG_BUTTONS, line, wrong);
		Point mouse = client.getMouseCanvasPosition();
		String hover = mouse != null && spot.contains(mouse.getX(), mouse.getY()) ? BankLabels.hover(line, wrong) : null;
		if (hover != null)
		{
			tooltips.add(new Tooltip(hover));
		}
	}
}
