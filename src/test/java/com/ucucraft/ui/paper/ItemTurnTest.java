package com.ucucraft.ui.paper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.ucucraft.ui.session.UiConfig;

/**
 * The client turns every item display's item half a turn about y before drawing it, so an icon
 * in its inventory pose would face away from the panel's viewer. The panel undoes that turn
 * unless the item-flip calibration asks to keep it.
 */
class ItemTurnTest {

    @Test
    void itemsAreTurnedToFaceTheViewerByDefault() {
        UiConfig.Calibration defaults = UiConfig.defaults().calibration();
        assertFalse(defaults.itemFlip());
        assertTrue(EntitySurface.turnsItems(defaults));
    }

    @Test
    void itemFlipKeepsTheClientsTurn() {
        UiConfig.Calibration d = UiConfig.defaults().calibration();
        UiConfig.Calibration flipped = new UiConfig.Calibration(d.textPixel(), d.spaceAdvance(), d.itemUnit(), true,
                d.layerDepth(), d.textShift(), d.itemDepth());
        assertFalse(EntitySurface.turnsItems(flipped));
    }
}
