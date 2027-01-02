package com.keida.naspconstruction;

import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import org.junit.Test;

public class ConfigTest
{
	/** RuneLite reads the settings from outside this package. With a type it can't get to, the whole game stops when one is read. */
	@Test
	public void everySettingCanBeRead()
	{
		assertTrue(Modifier.isPublic(ConstructionConfig.class.getModifiers()));
		for (Method setting : ConstructionConfig.class.getDeclaredMethods())
		{
			Class<?> type = setting.getReturnType();
			assertTrue(setting.getName() + " needs a public type", type.isPrimitive() || Modifier.isPublic(type.getModifiers()));
		}
	}
}
