package com.vinnyvangogh.buildguard;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.util.function.Supplier;
import javax.inject.Inject;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Compact corner box showing the active attack-style cap warning (and quest
 * lockout summary when present), drawn in Build Guard's own style: dark panel,
 * gold title, green/amber/red status text.
 *
 * <p>Dumb renderer: reads the immutable {@link WarningSnapshot} published by
 * {@link BuildGuardPlugin}. No stock RuneLite panel components are used.
 */
class BuildGuardOverlay extends Overlay
{
	private static final String TITLE = "Build Guard";
	private static final int PAD_X = 8;
	private static final int PAD_Y = 6;
	private static final int LINE_GAP = 3;
	private static final int COL_GAP = 14;

	private static final Color PANEL_BG = new Color(24, 22, 18, 215);
	private static final Color PANEL_BORDER = new Color(92, 78, 40);
	private static final Color TITLE_COLOR = new Color(255, 200, 40);
	private static final Color LEFT_COLOR = new Color(225, 220, 205);

	private static final Color NEAR_COLOR = new Color(255, 200, 75);
	private static final Color LIMIT_COLOR = new Color(255, 95, 95);
	private static final Color LIMIT_BORDER = new Color(200, 50, 50);
	private static final Color LOCKOUT_COLOR = new Color(255, 225, 130);

	private final Supplier<WarningSnapshot> snapshotSupplier;
	private final BuildGuardConfig config;
	private final Supplier<Font> titleFontSupplier;
	private final Supplier<Font> bodyFontSupplier;

	@Inject
	BuildGuardOverlay(BuildGuardPlugin plugin, BuildGuardConfig config)
	{
		this(plugin::warningSnapshot, config);
	}

	BuildGuardOverlay(Supplier<WarningSnapshot> snapshotSupplier, BuildGuardConfig config)
	{
		this(snapshotSupplier, config, FontManager::getRunescapeBoldFont, FontManager::getRunescapeFont);
	}

	BuildGuardOverlay(
		Supplier<WarningSnapshot> snapshotSupplier,
		BuildGuardConfig config,
		Supplier<Font> titleFontSupplier,
		Supplier<Font> bodyFontSupplier)
	{
		this.snapshotSupplier = snapshotSupplier;
		this.config = config;
		this.titleFontSupplier = titleFontSupplier;
		this.bodyFontSupplier = bodyFontSupplier;
		setPosition(OverlayPosition.TOP_LEFT);
		setPriority(Overlay.PRIORITY_HIGH);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.enabled() || !config.warnAttackStyle())
		{
			return null;
		}
		WarningSnapshot snap = snapshotSupplier.get();
		if (snap == null || !snap.active())
		{
			return null;
		}

		boolean atLimit = snap.severity() == StyleGuard.Severity.AT_LIMIT;
		Font titleFont = titleFontSupplier.get();
		Font bodyFont = bodyFontSupplier.get();
		FontMetrics titleFm = graphics.getFontMetrics(titleFont);
		FontMetrics bodyFm = graphics.getFontMetrics(bodyFont);

		String left = snap.overlayLeft();
		String right = snap.overlayRight();
		String lockout = snap.hasLockout() ? snap.lockoutLine() : "";

		int rowW = bodyFm.stringWidth(left) + (right.isEmpty() ? 0 : COL_GAP + bodyFm.stringWidth(right));
		int maxW = Math.max(titleFm.stringWidth(TITLE), rowW);
		if (!lockout.isEmpty())
		{
			maxW = Math.max(maxW, bodyFm.stringWidth(lockout));
		}

		int width = maxW + PAD_X * 2;
		int height = PAD_Y * 2 + titleFm.getHeight() + LINE_GAP + bodyFm.getHeight();
		if (!lockout.isEmpty())
		{
			height += LINE_GAP + bodyFm.getHeight();
		}

		graphics.setColor(PANEL_BG);
		graphics.fillRect(0, 0, width, height);
		Stroke oldStroke = graphics.getStroke();
		graphics.setColor(atLimit ? LIMIT_BORDER : PANEL_BORDER);
		graphics.setStroke(new BasicStroke(1.0f));
		graphics.drawRect(0, 0, width - 1, height - 1);
		graphics.setStroke(oldStroke);

		int y = PAD_Y + titleFm.getAscent();
		graphics.setFont(titleFont);
		drawShadowed(graphics, TITLE, PAD_X, y, TITLE_COLOR);

		graphics.setFont(bodyFont);
		y += titleFm.getDescent() + LINE_GAP + bodyFm.getAscent();
		drawShadowed(graphics, left, PAD_X, y, LEFT_COLOR);
		if (!right.isEmpty())
		{
			drawShadowed(graphics, right, width - PAD_X - bodyFm.stringWidth(right), y,
				atLimit ? LIMIT_COLOR : NEAR_COLOR);
		}

		if (!lockout.isEmpty())
		{
			y += bodyFm.getDescent() + LINE_GAP + bodyFm.getAscent();
			drawShadowed(graphics, lockout, PAD_X, y, LOCKOUT_COLOR);
		}

		return new Dimension(width, height);
	}

	private static void drawShadowed(Graphics2D g, String text, int x, int baselineY, Color color)
	{
		g.setColor(Color.BLACK);
		g.drawString(text, x + 1, baselineY + 1);
		g.setColor(color);
		g.drawString(text, x, baselineY);
	}
}
