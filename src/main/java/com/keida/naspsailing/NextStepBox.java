package com.keida.naspsailing;

import com.keida.naspsailing.SailingView.Stop;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;

/** A small on-screen box with what to do next, while the player is being shown the way. */
class NextStepBox extends SignBox
{
	private final NaspSailingPlugin plugin;
	private final SailingConfig config;
	private final SailingGuide guide;
	private final Deck deck;
	private final RaceLine race;

	@Inject
	NextStepBox(NaspSailingPlugin plugin, SailingConfig config, SailingGuide guide, Deck deck, RaceLine race)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		this.guide = guide;
		this.deck = deck;
		this.race = race;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		SailingView view = guide.getView();
		if (!config.showBox() || !guide.isGuiding() || view == null || view.method == null)
		{
			return null;
		}
		Stop stop = view.racing ? null : view.stop;
		if (stop != null)
		{
			if (!view.arrived)
			{
				view.travel.forEach(this::line);
			}
			if (!plugin.hasShortestPath())
			{
				line("Get Shortest Path to see the way", Sign.GOLD);
			}
			if (deck.isTrimming())
			{
				line("Trim the sails!", Ui.GREEN);
			}
			if (deck.getTodo() != null)
			{
				line(deck.getTodo(), deck.isClose() ? Ui.GREEN : Sign.GOLD);
			}
			stop.shopping.forEach((name, n) -> line(name, Format.number(n)));
			stop.todo.forEach(this::line);
		}
		else if (!view.racing)
		{
			view.todo.forEach(this::line);
		}
		if (view.method.isTrial())
		{
			race.getTimes().forEach(this::line);
		}
		if (view.errand.isEmpty() && (view.actual > 0 || view.suggested > 0))
		{
			line("xp/h", (view.actual > 0 ? Format.xp(view.actual) : "?") + (view.suggested > 0 ? " of " + Format.xp(view.suggested) : ""));
		}
		return draw(graphics, stop != null ? stop.shopping.isEmpty() || !view.arrived ? stop.title : "Shopping list" : view.method.getLabel(), Sign.GOLD);
	}
}
