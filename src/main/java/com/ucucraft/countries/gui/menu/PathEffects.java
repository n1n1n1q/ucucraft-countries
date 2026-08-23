package com.ucucraft.countries.gui.menu;

import java.util.ArrayList;
import java.util.List;

import com.ucucraft.countries.config.Messages;
import com.ucucraft.countries.gui.Lore;
import com.ucucraft.countries.path.buff.AbilityBuff;
import com.ucucraft.countries.path.buff.AttributeBuff;
import com.ucucraft.countries.path.buff.BuffScope;
import com.ucucraft.countries.path.buff.ClaimBuff;
import com.ucucraft.countries.path.buff.DamageBuff;
import com.ucucraft.countries.path.buff.DropBuff;
import com.ucucraft.countries.path.buff.EraCostBuff;
import com.ucucraft.countries.path.buff.PathBuff;
import com.ucucraft.countries.path.buff.PotionBuff;

/** Renders a path effect as one lore line, whatever its type. */
public final class PathEffects {

    private PathEffects() {
    }

    public static void describe(Lore lore, PathBuff buff, Messages lang) {
        String scope = scope(buff.scope(), lang);
        if (buff instanceof AttributeBuff attribute) {
            lore.add("path-effect-attribute",
                    "attribute", Texts.pretty(attribute.attribute().getKey().getKey()),
                    "amount", number(attribute.amount()),
                    "operation", Texts.pretty(attribute.operation().name()),
                    "scope", scope);
        } else if (buff instanceof PotionBuff potion) {
            lore.add("path-effect-potion",
                    "potion", Texts.pretty(potion.type().getKey().getKey()),
                    "level", String.valueOf(potion.amplifier() + 1),
                    "scope", scope);
        } else if (buff instanceof DamageBuff damage) {
            lore.add("path-effect-damage",
                    "kind", Texts.pretty(damage.direction().name()),
                    "multiplier", number(damage.multiplier()),
                    "scope", scope);
        } else if (buff instanceof DropBuff drop) {
            lore.add("path-effect-drops",
                    "multiplier", number(drop.multiplier()),
                    "materials", drop.materials().isEmpty()
                            ? lang.text("path-effect-any") : String.valueOf(drop.materials().size()),
                    "scope", scope);
        } else if (buff instanceof ClaimBuff claim) {
            lore.add("path-effect-claim-limit",
                    "flat", String.valueOf(claim.flat()),
                    "per", String.valueOf(claim.perMember()));
        } else if (buff instanceof EraCostBuff cost) {
            lore.add("path-effect-era-cost", "multiplier", number(cost.multiplier()));
        } else if (buff instanceof AbilityBuff ability) {
            lore.add("path-effect-ability",
                    "ability", ability.display(),
                    "cooldown", Texts.time(ability.cooldownSeconds()),
                    "scope", scope);
        }
    }

    public static String scope(BuffScope scope, Messages lang) {
        List<String> parts = new ArrayList<>();
        for (BuffScope.Condition condition : scope.conditions()) {
            parts.add(Texts.pretty(condition.name()));
        }
        return parts.isEmpty() ? lang.text("scope-always") : String.join(", ", parts);
    }

    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
