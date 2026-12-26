package com.keida.nasp;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/** Starts RuneLite with the plugin loaded. Not a unit test. */
public class NaspPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(NaspPlugin.class);
		RuneLite.main(args);
	}
}
