package com.vinnyvangogh.buildguard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Board rule: overlays use Build Guard's own Graphics2D style, never stock RuneLite components. */
public class NoStockOverlayTest
{
	private static final Pattern STOCK = Pattern.compile(
		"\\b(PanelComponent|TitleComponent|LineComponent|OverlayPanel)\\b|OverlayUtil\\s*\\.\\s*renderTextLocation");

	private static final Pattern OVERLAY_CLASS = Pattern.compile("\\bextends\\s+(Overlay|OverlayPanel)\\b");

	private static final Pattern WHITE =Pattern.compile(
		"\\bColor\\s*\\.\\s*(WHITE|white)\\b|new\\s+Color\\s*\\(\\s*255\\s*,\\s*255\\s*,\\s*255\\s*(,\\s*\\d+\\s*)?\\)"
			+ "|new\\s+Color\\s*\\(\\s*0x[fF]{6}\\s*\\)");

	private static List<Path> mainSources() throws IOException
	{
		Path root = Paths.get("src", "main", "java");
		assertTrue("run from project root", Files.isDirectory(root));
		List<Path> files;
		try (Stream<Path> s = Files.walk(root))
		{
			files = s.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
		}
		assertFalse(files.isEmpty());
		return files;
	}

	@Test
	public void mainSourcesUseNoStockOverlayComponents() throws IOException
	{
		for (Path p : mainSources())
		{
			String src = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
			assertFalse(p + " uses a stock overlay component", STOCK.matcher(src).find());
		}
	}

	@Test
	public void overlayClassesUseNoPlainWhite() throws IOException
	{
		int overlays = 0;
		for (Path p : mainSources())
		{
			String src = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
			if (!OVERLAY_CLASS.matcher(src).find())
			{
				continue;
			}
			overlays++;
			assertFalse(p + " uses plain white (Color.WHITE / new Color(255,255,255)); use a palette colour",
				WHITE.matcher(src).find());
		}
		assertTrue("expected overlay classes under src/main", overlays >= 2);
	}

	@Test
	public void whitePatternCatchesTheUsualSpellings()
	{
		assertTrue(WHITE.matcher("Color c = Color.WHITE;").find());
		assertTrue(WHITE.matcher("Color c = Color.white;").find());
		assertTrue(WHITE.matcher("new Color(255, 255, 255)").find());
		assertTrue(WHITE.matcher("new Color(255,255,255,200)").find());
		assertTrue(WHITE.matcher("new Color(0xFFFFFF)").find());
		assertFalse(WHITE.matcher("new Color(225, 220, 205)").find());
	}
}
