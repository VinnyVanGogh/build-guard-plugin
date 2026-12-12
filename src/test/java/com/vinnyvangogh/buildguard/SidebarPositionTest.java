package com.vinnyvangogh.buildguard;

import net.runelite.client.ui.NavigationButton;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/** The sidebar order setting is gone; RuneLite's drag order replaces it. */
public class SidebarPositionTest
{
	@Test
	public void configDeclaresNoSidebarPositionKey()
	{
		for (java.lang.reflect.Method m : BuildGuardConfig.class.getDeclaredMethods())
		{
			net.runelite.client.config.ConfigItem item = m.getAnnotation(net.runelite.client.config.ConfigItem.class);
			if (item != null)
			{
				org.junit.Assert.assertNotEquals("sidebarPosition", item.keyName());
			}
		}
	}

	@Test
	public void buttonUsesFixedDefaultPriority()
	{
		NavigationButton button = BuildGuardPlugin.buildNavButton(null);
		assertEquals(BuildGuardPlugin.NAV_PRIORITY, button.getPriority());
	}
}
