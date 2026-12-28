package com.hidegrounditems;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class HideGroundItemsModelOverlayTest
{
	@Test
	public void keepsFaceTransparencyWhenModelIsOpaque()
	{
		assertEquals(0, HideGroundItemsModelOverlay.faceTransparency((byte) 0, 0));
		assertEquals(128, HideGroundItemsModelOverlay.faceTransparency((byte) 0, 128));
		assertEquals(254, HideGroundItemsModelOverlay.faceTransparency((byte) 0, 254));
	}

	@Test
	public void combinesModelAndFaceTransparency()
	{
		assertEquals(255, HideGroundItemsModelOverlay.faceTransparency((byte) -1, 0));
		assertEquals(126, HideGroundItemsModelOverlay.faceTransparency((byte) 128, 0));
		assertEquals(254, HideGroundItemsModelOverlay.faceTransparency((byte) 128, 254));
	}

	@Test
	public void texturedFacesKeepTextureHueAndScaleItsLightness()
	{
		int texture = 10 << 10 | 5 << 7 | 100;
		assertEquals(texture, HideGroundItemsModelOverlay.applyTextureLight(texture, 127));
		assertEquals(10 << 10 | 5 << 7, HideGroundItemsModelOverlay.applyTextureLight(texture, 0));
	}

	@Test
	public void onlyOneWindingIsFrontFacing()
	{
		assertTrue(HideGroundItemsModelOverlay.isFrontFacing(0, 0, 0, 10, 10, 10)
			!= HideGroundItemsModelOverlay.isFrontFacing(10, 10, 0, 10, 0, 0));
		assertFalse(HideGroundItemsModelOverlay.isFrontFacing(0, 0, 5, 5, 10, 10));
	}
}
