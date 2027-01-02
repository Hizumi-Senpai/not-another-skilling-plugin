package com.keida.naspsailing;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/** Starts RuneLite with the plugin loaded. Not a unit test. */
public class NaspSailingPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(NaspSailingPlugin.class);
		RuneLite.main(args);
	}
}
