package com.ucucraft.countries.rating;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.logging.Logger;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class RatingTest {

    private static final double EPS = 1e-9;

    private static RatingSettings bundled() {
        return RatingSettings.parse(YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml")),
                Logger.getLogger("test"));
    }

    @Test
    void passiveGainCountsWholeDaysOnly() {
        long day = RatingMath.DAY;
        RatingMath.Value v = RatingMath.passive(50, 0, day * 3 + day / 2, 1, 100);
        assertEquals(53, v.value(), EPS);
        assertEquals(day * 3, v.anchor(), "the half day carries over");
        assertEquals(50, RatingMath.passive(50, 0, day - 1, 1, 100).value(), EPS);
        assertEquals(100, RatingMath.passive(99.5, 0, day * 10, 1, 100).value(), EPS, "capped at max");
    }

    @Test
    void lossesScaleByPathAndTargetAndStopAtTheCap() {
        assertEquals(0.15, RatingMath.loss(0.1, 1.5, false, 2, 0, 5), EPS);
        assertEquals(0.3, RatingMath.loss(0.1, 1.5, true, 2, 0, 5), EPS);
        assertEquals(0.05, RatingMath.loss(0.1, 1.0, false, 2, 4.95, 5), EPS, "only what is left of the cap");
        assertEquals(0, RatingMath.loss(0.1, 1.0, false, 2, 5, 5), EPS);
        assertEquals(0.1, RatingMath.loss(0.1, 1.5, false, 2, 7.4, 5), 1e-6, "the cap scales with the path: 7.5");
        assertEquals(3, RatingMath.loss(3, 1, false, 2, 100, 0), EPS, "no cap");
    }

    @Test
    void smallTargetsAreUnderHalfTheAttackersSize() {
        assertTrue(RatingMath.smallTarget(2, 6, 0.5));
        assertFalse(RatingMath.smallTarget(3, 6, 0.5));
        assertFalse(RatingMath.smallTarget(1, 1, 0.5), "lone players never count as bullies");
    }

    @Test
    void bundledTiersCoverTheScale() {
        RatingSettings s = bundled();
        assertEquals("hostile", s.tier(0).id());
        assertEquals("hostile", s.tier(19.9).id());
        assertEquals("suspicious", s.tier(20).id());
        assertEquals("neutral", s.tier(s.start()).id(), "new players start neutral");
        assertEquals("honourable", s.tier(70).id());
        assertEquals("revered", s.tier(100).id());
        assertTrue(s.tierById("hostile").named(), "hostile intruders are named");
        assertFalse(s.tierById("neutral").named());
        assertTrue(s.tierById("hostile").multiplier() < 1 && s.tierById("revered").multiplier() > 1);
    }

    @Test
    void warLosesMore() {
        RatingSettings s = bundled();
        assertEquals(1.5, s.pathMultiplier("war"), EPS);
        assertEquals(1.0, s.pathMultiplier("trade"), EPS);
        assertEquals(1.0, s.pathMultiplier(null), EPS);
    }
}
