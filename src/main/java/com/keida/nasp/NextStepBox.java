package com.keida.nasp;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.List;
import javax.inject.Inject;

/** A small on-screen box that only appears when there are patches to visit. */
class NextStepBox extends SignBox
{
	private final NaspPlugin plugin;
	private final NaspConfig config;

	@Inject
	NextStepBox(NaspPlugin plugin, NaspConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		String heading = config.showBox() ? fill() : null;
		return heading == null ? null : draw(graphics, heading, Sign.GOLD);
	}

	/** Adds the lines. @return what goes above them, or null if there's nothing to show */
	private String fill()
	{
		RunView run = plugin.getRun();
		if (run != null)
		{
			return run(run);
		}
		View view = plugin.getView();
		if (view == null || view.due == 0 || plugin.isQuiet())
		{
			return null;
		}
		line("Patches to visit", Integer.toString(view.due));
		if (view.now.getMissingItems() > 0)
		{
			line("Items short", Integer.toString(view.now.getMissingItems()));
		}
		return view.headline;
	}

	private String run(RunView run)
	{
		if (run.packing != null)
		{
			line(run.stop.getPlace(), Ui.GREEN);
		}
		if (plugin.getPoolGuide().isGoingHome())
		{
			line("Low on energy: go home and drink from your pool first", Sign.GOLD);
		}
		else if (plugin.getPoolGuide().getPool() != null)
		{
			line("Drink from your pool first", Sign.GOLD);
		}
		// With the bank open there's something to do right here first.
		if (!run.arrived && !(run.packing != null && plugin.isBankOpen()))
		{
			run.travel.forEach(this::line);
			findPath();
		}
		List<Visit.Step> steps = plugin.getVisit();
		for (int i = 0; i < steps.size(); i++)
		{
			line((Visit.number(plugin.getVisitNumber() + i) + " " + steps.get(i).text).trim(), i == plugin.getVisitStep() ? Sign.GOLD : Color.WHITE);
		}
		if (run.slotsToClear > 0 && run.packing.isTakingOut())
		{
			line("First put " + Format.count(run.slotsToClear, "thing") + " in the bank", Sign.GOLD);
		}
		if (steps.isEmpty())
		{
			line(run.todo);
		}
		if (plugin.shouldDrink())
		{
			line("Low on energy: drink stamina", Sign.GOLD);
		}
		if (plugin.isRocky())
		{
			line("Trolls throw rocks on this path", Sign.GOLD);
		}
		if (plugin.getLitter() != null)
		{
			line("On the way: drop your " + plugin.getLitter(), Sign.GOLD);
		}
		if (run.packing == null)
		{
			return run.number + "/" + run.total + "  " + run.stop.getPlace();
		}
		boolean taking = run.packing.getStep() == Packing.Step.TAKE;
		run.packing.getTodo().forEach(l -> line(l.need.getName() + (!taking ? "" : l.isSwap() ? ", swap the note" : l.noted ? ", noted" : ""), Format.number(run.packing.amount(l))));
		return "Farming run";
	}

	private void findPath()
	{
		if (!plugin.hasShortestPath())
		{
			line("Get Shortest Path to see the way", Sign.GOLD);
		}
	}
}
