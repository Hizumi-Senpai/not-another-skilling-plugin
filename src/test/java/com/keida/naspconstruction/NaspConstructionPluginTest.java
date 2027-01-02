package com.keida.naspconstruction;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/** Starts RuneLite with the plugin loaded. Not a unit test. */
public class NaspConstructionPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(NaspConstructionPlugin.class);
		RuneLite.main(args);
	}
}
