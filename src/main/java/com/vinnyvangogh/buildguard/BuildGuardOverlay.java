package com.vinnyvangogh.buildguard;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.function.Supplier;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;

/**
 * Compact overlay line showing the active attack-style cap warning (and quest
 * lockout summary when present).
 *
 * <p>Dumb renderer: reads the immutable {@link WarningSnapshot} published by
 * {@link BuildGuardPlugin}.
 */
class BuildGuardOverlay extends OverlayPanel
{
	private static final Color NEAR_BG = new Color(56, 38, 10, 190);
	private static final Color NEAR_COLOR = new Color(255, 200, 75);

	private static final Color LIMIT_BG = new Color(95, 16, 16, 215);
	private static final Color LIMIT_COLOR = new Color(255, 95, 95);

	private static final Color LOCKOUT_COLOR = new Color(255, 225, 130);

	private final Supplier<WarningSnapshot> snapshotSupplier;
	private final BuildGuardConfig config;

	@Inject
	BuildGuardOverlay(BuildGuardPlugin plugin, BuildGuardConfig config)
	{
		this(plugin::warningSnapshot, config);
	}

	BuildGuardOverlay(Supplier<WarningSnapshot> snapshotSupplier, BuildGuardConfig config)
	{
		this.snapshotSupplier = snapshotSupplier;
		this.config = config;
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
		panelComponent.getChildren().clear();
		panelComponent.setBackgroundColor(atLimit ? LIMIT_BG : NEAR_BG);
		panelComponent.getChildren().add(LineComponent.builder()
			.left(snap.overlayLeft())
			.leftColor(Color.WHITE)
			.right(snap.overlayRight())
			.rightColor(atLimit ? LIMIT_COLOR : NEAR_COLOR)
			.build());

		if (snap.hasLockout())
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left(snap.lockoutLine())
				.leftColor(LOCKOUT_COLOR)
				.build());
		}

		return super.render(graphics);
	}
}
