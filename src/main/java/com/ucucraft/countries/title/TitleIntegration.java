package com.ucucraft.countries.title;

import com.ucucraft.countries.Services;

/** Optional build-time adapter for the sibling Titles plugin. */
public interface TitleIntegration {
    Runnable register(Services services);
}
