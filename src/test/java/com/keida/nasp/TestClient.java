package com.keida.nasp;

import java.util.ArrayList;
import java.util.List;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

/** Starts one RuneLite with several plugin projects loaded. Not a unit test. See scripts/test-client.sh. */
public class TestClient
{
	@SuppressWarnings("unchecked")
	public static void main(String[] args) throws Exception
	{
		List<Class<? extends Plugin>> plugins = new ArrayList<>();
		for (String name : System.getProperty("testClient.plugins").split(","))
		{
			Class<? extends Plugin> plugin = Class.forName(name).asSubclass(Plugin.class);
			System.out.println("Loading " + plugin.getAnnotation(PluginDescriptor.class).name());
			plugins.add(plugin);
		}
		ExternalPluginManager.loadBuiltin(plugins.toArray(new Class[0]));
		if (!Boolean.getBoolean("testClient.checkOnly"))
		{
			RuneLite.main(args);
		}
	}
}
