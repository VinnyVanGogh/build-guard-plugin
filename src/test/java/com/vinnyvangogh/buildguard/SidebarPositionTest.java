package com.vinnyvangogh.buildguard;

import net.runelite.client.ui.NavigationButton;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/** The sidebar order setting is gone; RuneLite's drag order replaces it. */
public class SidebarPositionTest
{
	@Test
	public void buttonUsesFixedDefaultPriority()
	{
		NavigationButton button = BuildGuardPlugin.buildNavButton(null);
		assertEquals(BuildGuardPlugin.NAV_PRIORITY, button.getPriority());
	}
}
