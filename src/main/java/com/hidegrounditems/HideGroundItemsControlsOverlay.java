package com.hidegrounditems;

import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws the boundary editor and reveal controls separately from the replacement item
 * models, because the models must render below other scene overlays and these must not.
 */
final class HideGroundItemsControlsOverlay extends Overlay
{
	private final HideGroundItemsModelOverlay modelOverlay;

	@Inject
	HideGroundItemsControlsOverlay(HideGroundItemsModelOverlay modelOverlay)
	{
		this.modelOverlay = modelOverlay;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		modelOverlay.renderControls(graphics);
		return null;
	}
}
