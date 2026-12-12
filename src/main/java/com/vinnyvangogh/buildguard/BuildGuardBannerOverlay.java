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
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Top-center warning banner shown when the selected attack style approaches or
 * reaches a build cap safe limit, or risks a quest lockout.
 *
 * <p>Dumb renderer: reads one immutable {@link WarningSnapshot} published by
 * {@link BuildGuardPlugin} and computes nothing per frame.
 */
class BuildGuardBannerOverlay extends Overlay
{
	private static final int PAD_X = 12;
	private static final int PAD_Y = 8;
	private static final int LINE_GAP = 4;

	private static final Color NEAR_BG = new Color(56, 38, 10, 215);
	private static final Color NEAR_BORDER = new Color(240, 175, 45);
	private static final Color NEAR_HEADLINE = new Color(255, 210, 90);

	private static final Color LIMIT_BG = new Color(95, 16, 16, 235);
	private static final Color LIMIT_BORDER = new Color(255, 70, 70);
	private static final Color LIMIT_HEADLINE = new Color(255, 120, 120);

	private static final Color DETAIL_TEXT = new Color(225, 220, 205);
	private static final Color LOCKOUT_TEXT = new Color(255, 225, 130);

	private final Supplier<WarningSnapshot> snapshotSupplier;
	private final BuildGuardConfig config;
	private final Supplier<Font> headFontSupplier;
	private final Supplier<Font> bodyFontSupplier;

	@Inject
	BuildGuardBannerOverlay(BuildGuardPlugin plugin, BuildGuardConfig config)
	{
		this(plugin::warningSnapshot, config, FontManager::getRunescapeBoldFont, FontManager::getRunescapeFont);
	}

	BuildGuardBannerOverlay(
		Supplier<WarningSnapshot> snapshotSupplier,
		BuildGuardConfig config,
		Supplier<Font> headFontSupplier,
		Supplier<Font> bodyFontSupplier)
	{
		this.snapshotSupplier = snapshotSupplier;
		this.config = config;
		this.headFontSupplier = headFontSupplier;
		this.bodyFontSupplier = bodyFontSupplier;
		setPosition(OverlayPosition.TOP_CENTER);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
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
		Font headFont = headFontSupplier.get();
		Font bodyFont = bodyFontSupplier.get();

		FontMetrics headFm = graphics.getFontMetrics(headFont);
		FontMetrics bodyFm = graphics.getFontMetrics(bodyFont);

		String headline = snap.bannerHeadline();
		String detail = snap.bannerDetail();
		String lockout = snap.lockoutLine();

		int maxW = headFm.stringWidth(headline);
		if (!detail.isEmpty())
		{
			maxW = Math.max(maxW, bodyFm.stringWidth(detail));
		}
		if (!lockout.isEmpty())
		{
			maxW = Math.max(maxW, bodyFm.stringWidth(lockout));
		}

		int width = maxW + PAD_X * 2;
		int height = PAD_Y * 2 + headFm.getHeight();
		if (!detail.isEmpty())
		{
			height += LINE_GAP + bodyFm.getHeight();
		}
		if (!lockout.isEmpty())
		{
			height += LINE_GAP + bodyFm.getHeight();
		}

		graphics.setColor(atLimit ? LIMIT_BG : NEAR_BG);
		graphics.fillRect(0, 0, width, height);

		Stroke oldStroke = graphics.getStroke();
		graphics.setColor(atLimit ? LIMIT_BORDER : NEAR_BORDER);
		graphics.setStroke(new BasicStroke(atLimit ? 2.0f : 1.0f));
		graphics.drawRect(0, 0, width - 1, height - 1);
		graphics.setStroke(oldStroke);

		int y = PAD_Y + headFm.getAscent();
		graphics.setFont(headFont);
		drawCentered(graphics, headline, width, y, atLimit ? LIMIT_HEADLINE : NEAR_HEADLINE);

		graphics.setFont(bodyFont);
		if (!detail.isEmpty())
		{
			y += headFm.getDescent() + LINE_GAP + bodyFm.getAscent();
			drawCentered(graphics, detail, width, y, DETAIL_TEXT);
		}
		if (!lockout.isEmpty())
		{
			y += bodyFm.getDescent() + LINE_GAP + bodyFm.getAscent();
			drawCentered(graphics, lockout, width, y, LOCKOUT_TEXT);
		}

		return new Dimension(width, height);
	}

	private static void drawCentered(Graphics2D g, String text, int boxWidth, int baselineY, Color color)
	{
		FontMetrics fm = g.getFontMetrics();
		int x = (boxWidth - fm.stringWidth(text)) / 2;
		g.setColor(Color.BLACK);
		g.drawString(text, x + 1, baselineY + 1);
		g.setColor(color);
		g.drawString(text, x, baselineY);
	}
}
