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

	@Test
	public void mainSourcesUseNoStockOverlayComponents() throws IOException
	{
		Path root = Paths.get("src", "main", "java");
		assertTrue("run from project root", Files.isDirectory(root));
		List<Path> files;
		try (Stream<Path> s = Files.walk(root))
		{
			files = s.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
		}
		assertFalse(files.isEmpty());
		for (Path p : files)
		{
			String src = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
			assertFalse(p + " uses a stock overlay component", STOCK.matcher(src).find());
		}
	}
}
