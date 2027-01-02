package com.keida.naspconstruction;

import java.util.Map;
import java.util.function.Consumer;
import net.runelite.client.events.PluginMessage;

/** Takes turns with the NASP plugins for other skills, so only one leads the way at a time. Each says when it starts and when it's done. */
final class Turns
{
	private static final String NASP = "nasp";
	private static final String START = "start";
	private static final String DONE = "done";
	private static final String SKILL = "skill";

	private final String skill;
	private final Consumer<Object> post;
	private boolean leading;
	/** The other skill that's leading the way now, or null. */
	private String other;

	/** @param post tells the other plugins */
	Turns(String skill, Consumer<Object> post)
	{
		this.skill = skill;
		this.post = post;
	}

	/** Call before this skill starts leading the way, so the others have made way by then, and once it's done. */
	void lead(boolean now)
	{
		if (now == leading)
		{
			return;
		}
		leading = now;
		other = now ? null : other;
		post.accept(new PluginMessage(NASP, now ? START : DONE, Map.of(SKILL, skill)));
	}

	String getOther()
	{
		return other;
	}

	/** @return whether another skill starts, so it's time to make way */
	boolean isTakenOver(PluginMessage message)
	{
		boolean taken = isFromOther(message) && message.getName().equals(START);
		other = taken ? message.getData().get(SKILL).toString() : other;
		return taken;
	}

	/** @return whether the other skill that was leading the way is done */
	boolean isFreed(PluginMessage message)
	{
		boolean freed = isFromOther(message) && message.getName().equals(DONE) && message.getData().get(SKILL).equals(other);
		other = freed ? null : other;
		return freed;
	}

	private boolean isFromOther(PluginMessage message)
	{
		return message.getNamespace().equals(NASP) && message.getData() != null && message.getData().get(SKILL) != null && !skill.equals(message.getData().get(SKILL));
	}
}
