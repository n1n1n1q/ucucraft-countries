package com.ucucraft.countries.era.requirement;

import com.ucucraft.countries.model.Country;

public record ActiveMinutesRequirement(int minutes) implements Requirement {
    public String type() { return "active_minutes"; }
    public String descriptionKey() { return "era-req-active"; }
    public boolean isMet(Country country) { return country.getActiveEraMinutes() >= minutes; }
    public String progress(Country country) {
        return Math.min(minutes, country.getActiveEraMinutes()) + "/" + minutes;
    }
    public String[] placeholders(Country country) { return new String[]{"progress", progress(country)}; }
}
