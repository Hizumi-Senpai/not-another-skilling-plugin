package com.keida.naspsailing;

import com.keida.naspsailing.SailingView.Stop;
import com.keida.naspsailing.sailing.Refit;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.Text;

/** In the shipwright's window, which boat to pick. And on the schematics board at the Shipyard, which part. */
class YardOverlay extends Overlay
{
	private static final int SIGN_HEIGHT = 26;

	private final Client client;
	private final SailingGuide guide;
	private final SailingConfig config;

	@Inject
	YardOverlay(Client client, SailingGuide guide, SailingConfig config)
	{
		this.client = client;
		this.guide = guide;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		SailingView view = guide.getView();
		Stop stop = view == null || !guide.isGuiding() || !config.highlightPatch() ? null : view.stop;
		if (stop == null)
		{
			return null;
		}
		if (stop.boat != null && stop.action != null && isClear(InterfaceID.SailingBoatSelection.POPUPS))
		{
			String verb = stop.action.split("-")[0];
			String name = guide.getName(stop.boat).toLowerCase(Locale.ENGLISH);
			point(graphics, name.isEmpty() ? null : find(client.getWidget(InterfaceID.SailingBoatSelection.UNIVERSE), w -> offers(w, verb) && words(w).contains(name)), "Pick your " + stop.boat.getKind());
		}
		Refit refit = guide.getErrands().getBuilding();
		if (refit != null && refit.isOnBoard() && isClear(InterfaceID.SailingCustomisation.POPUPS))
		{
			pick(graphics, refit);
		}
		return null;
	}

	/** On the schematics board: the button that builds this, or the tab it's under. */
	private void pick(Graphics2D graphics, Refit refit)
	{
		Widget window = client.getWidget(InterfaceID.SailingCustomisation.UNIVERSE);
		String name = refit.getName().toLowerCase(Locale.ENGLISH);
		Widget button = find(window, w -> offers(w, "Build") && words(w).contains(name));
		if (button == null)
		{
			Widget tab = find(window, w -> w.getActions() != null && refit.getWords().stream().anyMatch(words(w)::contains));
			if (tab != null && find(window, w -> words(w).contains(name)) == null)
			{
				outline(graphics, tab.getBounds());
				Sign.drawBefore(graphics, "Look in here", tab.getBounds());
			}
			return;
		}
		Rectangle spot = button.getBounds();
		Rectangle list = button.getParent() == null ? spot : button.getParent().getBounds();
		Rectangle seen = list.isEmpty() ? spot : spot.intersection(list);
		if (seen.isEmpty() || seen.height < spot.height / 2)
		{
			Sign.drawAt(graphics, "Scroll " + (spot.y < list.y ? "up" : "down") + " to " + refit.getName(), (int) list.getCenterX(), spot.y < list.y ? list.y : list.y + list.height - SIGN_HEIGHT);
			return;
		}
		outline(graphics, seen);
		Sign.drawBefore(graphics, "Build this one", seen);
	}

	/** Whether nothing is open on top of a window. */
	private boolean isClear(int popups)
	{
		Widget top = client.getWidget(popups);
		return top == null || top.isHidden();
	}

	private static boolean offers(Widget widget, String verb)
	{
		return widget.getActions() != null && Arrays.stream(widget.getActions()).anyMatch(a -> a != null && Text.removeTags(a).startsWith(verb));
	}

	/** What's written on it and what the game calls it. */
	private static String words(Widget widget)
	{
		return Text.removeTags((widget.getName() == null ? "" : widget.getName()) + " " + (widget.getText() == null ? "" : widget.getText())).replace('\u00A0', ' ').replace("&", "and").toLowerCase(Locale.ENGLISH);
	}

	/** The first thing in a window that fits, or null. */
	static Widget find(Widget in, Predicate<Widget> fits)
	{
		if (in == null || in.isHidden())
		{
			return null;
		}
		return fits.test(in) ? in : Stream.of(in.getStaticChildren(), in.getDynamicChildren(), in.getNestedChildren()).filter(Objects::nonNull)
			.flatMap(Arrays::stream).filter(Objects::nonNull).map(w -> find(w, fits)).filter(Objects::nonNull).findFirst().orElse(null);
	}

	private static void outline(Graphics2D graphics, Rectangle spot)
	{
		graphics.setColor(Ui.GREEN);
		graphics.setStroke(new BasicStroke(2));
		graphics.drawRect(spot.x - 1, spot.y - 1, spot.width + 1, spot.height + 1);
	}

	private static void point(Graphics2D graphics, Widget widget, String text)
	{
		if (widget == null)
		{
			return;
		}
		Rectangle spot = widget.getBounds();
		outline(graphics, spot);
		Sign.drawAt(graphics, text, (int) spot.getCenterX(), spot.y - SIGN_HEIGHT);
	}
}
