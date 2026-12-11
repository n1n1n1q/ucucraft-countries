package com.ucucraft.countries.era.requirement;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.ucucraft.countries.config.Messages;
import com.ucucraft.countries.model.Country;

public interface Requirement {

    String type();

    boolean isMet(Country country);

    /** Human readable progress, e.g. "128/256". */
    String progress(Country country);

    /** Lang key used to describe this requirement. */
    String descriptionKey();

    /** Placeholders for {@link #descriptionKey()}, as key/value pairs. */
    String[] placeholders(Country country);

    /** Share of the requirement already done, from 0 to 1, read from {@link #progress}. */
    default double fraction(Country country) {
        if (isMet(country)) {
            return 1;
        }
        Matcher matcher = Pattern.compile("(\\d+)/(\\d+)").matcher(progress(country));
        if (!matcher.find()) {
            return 0;
        }
        double total = Double.parseDouble(matcher.group(2));
        return total <= 0 ? 1 : Math.min(1, Double.parseDouble(matcher.group(1)) / total);
    }

    default String describe(Messages lang, Country country) {
        return lang.text(descriptionKey(), placeholders(country));
    }

    /** Called on ascension; only resource requirements actually take anything. */
    default void consume(Country country) {
    }
}
