package com.vinnyvangogh.buildguard;

import net.runelite.client.ui.NavigationButton;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/** The sidebar button order is a setting; its default is where the button sat before. */
public class SidebarPositionTest
{
	@Test
	public void defaultPositionIsNine()
	{
		assertEquals(9, BuildGuardConfig.DEFAULT_SIDEBAR_POSITION);
	}

	@Test
	public void keyIsFrozen()
	{
		assertEquals("sidebarPosition", BuildGuardConfig.SIDEBAR_POSITION_KEY);
		assertEquals("build-guard", BuildGuardConfig.GROUP);
	}

	@Test
	public void rebuiltButtonCarriesNewPriority()
	{
		NavigationButton before = BuildGuardPlugin.buildNavButton(null, BuildGuardConfig.DEFAULT_SIDEBAR_POSITION);
		NavigationButton after = BuildGuardPlugin.buildNavButton(null, -5);
		assertEquals(9, before.getPriority());
		assertEquals(-5, after.getPriority());
	}
}
