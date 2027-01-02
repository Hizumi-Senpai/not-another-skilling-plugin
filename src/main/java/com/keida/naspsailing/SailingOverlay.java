package com.keida.naspsailing;

import com.keida.naspsailing.SailingView.Stop;
import com.keida.naspsailing.sailing.Refit;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Points at the notice board, ledger table or charting spot to go to for Sailing. */
class SailingOverlay extends Overlay
{
	private static final int SIGN_HEIGHT = 34;
	private static final int BANK_TILES = 10;

	private final Client client;
	private final SailingGuide guide;
	private final Deck deck;
	private final SailingConfig config;
	private final Fittings fittings;
	private final Cargo cargo;
	private TileObject object;
	/** Who to click at the stop, or null. */
	private NPC person;
	/** Caves, stairs and people on the way. */
	private final NextClick between;
	private WorldPoint arrow;

	@Inject
	SailingOverlay(Client client, SailingGuide guide, Deck deck, SailingConfig config, Fittings fittings, Cargo cargo)
	{
		this.cargo = cargo;
		this.client = client;
		this.guide = guide;
		this.deck = deck;
		this.config = config;
		this.fittings = fittings;
		between = new NextClick(client);
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Finds the object again and moves the arrow. Call on the client thread. */
	void refresh()
	{
		SailingView view = guide.getView();
		Stop stop = view == null || !guide.isGuiding() || !config.highlightPatch() ? null : view.stop;
		WorldPoint target = null;
		object = null;
		person = null;
		// Once at the spot, whatever comes after it can wait.
		between.refresh(stop == null || deck.getStep() != null ? List.of() : guide.getClicks());
		if (between.getPlace() != null)
		{
			target = between.getPlace();
		}
		else if (stop != null)
		{
			WorldPoint place = new WorldPoint(stop.x, stop.y, 0);
			person = stop.person != null ? Scenery.findNpc(client, n -> stop.person.equalsIgnoreCase(n.getName()), null) : stop.exchange ? Scenery.findTeller(client, place, BANK_TILES, "Exchange") : stop.shipwright ? Scenery.findShipwright(client, place) : stop.bank ? Scenery.findTeller(client, place, BANK_TILES, "Bank") : deck.getPerson();
			object = !stop.bank ? deck.getTarget() : person == null ? Scenery.findBank(client, place, BANK_TILES) : null;
			// On the way to something on land, the dock is what to look out for.
			target = person != null ? person.getWorldLocation() : object != null ? object.getWorldLocation() : guide.isAboard() && stop.dock != null
				? new WorldPoint(stop.dock.getX(), stop.dock.getY(), 0) : new WorldPoint(stop.spotX, stop.spotY, 0);
		}
		if (target == null ? arrow == null : target.equals(arrow))
		{
			return;
		}
		if (arrow != null && client.hasHintArrow() && arrow.equals(client.getHintArrowPoint()))
		{
			client.clearHintArrow();
		}
		arrow = target;
		if (target != null)
		{
			client.setHintArrow(target);
		}
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		SailingView view = guide.getView();
		if (config.sailFinds())
		{
			point(graphics, fittings.getMote(), "Harvest the mote", Ui.GREEN);
		}
		if (config.sailCargo() && guide.isAboard() && cargo.getRoom() > 0 && cargo.getCount() > 0 && (view == null || !view.racing))
		{
			count(graphics, fittings.getHold());
		}
		if (guide.isGuiding() && config.highlightPatch())
		{
			boat(graphics);
			if (between.getPlace() != null)
			{
				between.draw(graphics);
				return null;
			}
		}
		if (view == null || view.stop == null || arrow == null || !guide.isGuiding())
		{
			return null;
		}
		NPC someone = person;
		if (someone != null)
		{
			Shape hull = someone.getConvexHull();
			if (hull != null)
			{
				OverlayUtil.renderPolygon(graphics, hull, deck.isClose() ? Ui.GREEN : Sign.GOLD);
				Rectangle bounds = hull.getBounds();
				Sign.drawAt(graphics, view.stop.action != null && view.stop.shipwright ? "Pick " + view.stop.action : view.stop.shipwright || view.stop.person != null ? "Talk to " + someone.getName() : describe(view.stop), (int) bounds.getCenterX(), bounds.y - SIGN_HEIGHT);
			}
			return null;
		}
		LocalPoint middle = object == null ? LocalPoint.fromWorld(client, arrow) : object.getLocalLocation();
		if (middle == null)
		{
			return null;
		}
		Shape shape = object == null ? Perspective.getCanvasTileAreaPoly(client, middle, 1) : object.getClickbox();
		if (shape != null)
		{
			OverlayUtil.renderPolygon(graphics, shape, deck.isClose() ? Ui.GREEN : Sign.GOLD);
		}
		Point spot = Perspective.localToCanvas(client, middle, 0);
		if (spot != null)
		{
			Sign.draw(graphics, null, null, describe(view.stop), spot.getX(), spot.getY());
		}
		return null;
	}

	private String describe(Stop stop)
	{
		return deck.isClose() ? deck.getClose() : stop.exchange && person != null ? "Open the Exchange" : stop.bank && (person != null || object != null) ? "Open your bank" : stop.title;
	}

	private void count(Graphics2D graphics, GameObject hold)
	{
		String text = cargo.getCount() + " / " + cargo.getRoom();
		Point spot = hold == null ? null : hold.getCanvasTextLocation(graphics, text, 0);
		if (spot != null)
		{
			OverlayUtil.renderTextLocation(graphics, spot, text, cargo.isFull() ? Sign.GOLD : Color.WHITE);
		}
	}

	/** The area to get the boat into, and the part of the boat to click. */
	private void boat(Graphics2D graphics)
	{
		if (guide.getAt() != null)
		{
			point(graphics, guide.getAt() == Refit.Part.STATION ? fittings.getStation() : fittings.getHold(), guide.getAt() == Refit.Part.STATION ? "Sort your salvage" : "Put your salvage in here", Sign.GOLD);
		}
		Zone zone = deck.getZone();
		if (zone != null)
		{
			zone.draw(client, graphics, deck.isClose() ? Ui.GREEN : Sign.GOLD);
		}
		if (deck.isTrimming())
		{
			point(graphics, deck.getSails(), "Trim the sails!", Ui.GREEN);
		}
		else if (deck.getStep() == Deck.Step.SAILS)
		{
			point(graphics, deck.getSails(), "Set the sails", Sign.GOLD);
		}
		if (deck.getStep() == Deck.Step.HOLD)
		{
			point(graphics, deck.getHold(), deck.getTodo(), Sign.GOLD);
		}
		if (deck.getStep() == Deck.Step.HELM)
		{
			point(graphics, deck.getHelm(), "Take the helm", Sign.GOLD);
		}
	}

	private static void point(Graphics2D graphics, GameObject part, String text, Color color)
	{
		Shape shape = part == null ? null : part.getClickbox();
		if (shape == null)
		{
			return;
		}
		OverlayUtil.renderPolygon(graphics, shape, color);
		Rectangle bounds = shape.getBounds();
		Sign.drawAt(graphics, text, (int) bounds.getCenterX(), bounds.y - SIGN_HEIGHT);
	}
}
