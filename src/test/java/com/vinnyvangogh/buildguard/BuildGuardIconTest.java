package com.vinnyvangogh.buildguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.awt.image.BufferedImage;
import net.runelite.client.util.ImageUtil;
import org.junit.Test;

public class BuildGuardIconTest
{
	@Test
	public void iconResourceLoads()
	{
		BufferedImage image = ImageUtil.loadImageResource(BuildGuardPlugin.class, "icon.png");
		assertNotNull(image);
		assertEquals(48, image.getWidth());
		assertEquals(48, image.getHeight());
	}

	@Test
	public void sidebarIconIsSixteenBySixteen()
	{
		BufferedImage image = BuildGuardPlugin.icon();
		assertNotNull(image);
		assertEquals(16, image.getWidth());
		assertEquals(16, image.getHeight());
	}
}
