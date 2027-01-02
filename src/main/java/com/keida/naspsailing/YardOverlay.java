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
		Refit refit = view.refit;
		if (refit != null && refit.isOnBoard() && refit.getName().equals(view.errand) && isClear(InterfaceID.SailingCustomisation.POPUPS))
		{
			Widget window = client.getWidget(InterfaceID.SailingCustomisation.UNIVERSE);
			Widget part = find(window, w -> words(w).contains(refit.getName().toLowerCase(Locale.ENGLISH)));
			point(graphics, part, "Pick this one");
			if (part == null)
			{
				point(graphics, find(window, w -> w.getActions() != null && refit.getWords().stream().anyMatch(words(w)::contains)), "Look in here");
			}
		}
		return null;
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

	private static void point(Graphics2D graphics, Widget widget, String text)
	{
		if (widget == null)
		{
			return;
		}
		Rectangle spot = widget.getBounds();
		graphics.setColor(Ui.GREEN);
		graphics.setStroke(new BasicStroke(2));
		graphics.drawRect(spot.x - 1, spot.y - 1, spot.width + 1, spot.height + 1);
		Sign.drawAt(graphics, text, (int) spot.getCenterX(), spot.y - SIGN_HEIGHT);
	}
}
