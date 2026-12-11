package com.ucucraft.countries.title;

import com.ucucraft.countries.Services;
import com.ucucraft.titles.TitlesProvider;

public final class TitlesHook implements TitleIntegration {
    @Override
    public Runnable register(Services services) {
        var locations = TitlesProvider.locations();
        if (locations == null) return null;
        locations.register(services.plugin, new CountryAreaProvider(services));
        return () -> locations.unregister(services.plugin);
    }
}
