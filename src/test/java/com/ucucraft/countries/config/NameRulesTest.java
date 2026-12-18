package com.ucucraft.countries.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.ucucraft.countries.model.Country;

class NameRulesTest {

    private static final Pattern PATTERN = Pattern.compile(PluginConfig.DEFAULT_NAME_PATTERN);

    @Test
    void bundledConfigMatchesCodeDefaults() throws Exception {
        try (InputStream in = NameRulesTest.class.getResourceAsStream("/config.yml")) {
            assertNotNull(in);
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            assertEquals(PluginConfig.DEFAULT_NAME_PATTERN, yaml.getString("country.name-pattern"));
            assertEquals(PluginConfig.DEFAULT_NAME_MAX_LENGTH, yaml.getInt("country.name-max-length"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Avalon", "Kestrel Isles", "Січ", "Велике Князівство", "Ґалиція", "Їжакове Єство",
            "Київ 2", "ДНІПРО_ЗАХІД", "Mixed Мова", "Подвір'я", "Подвір’я", "Подвірʼя", "Від'їзд Сім'ї",
            "O'Brien Isles"})
    void acceptsLatinAndUkrainian(String name) {
        assertTrue(PATTERN.matcher(name).matches(), name);
    }

    @Test
    void apostrophesFoldIntoOneKey() {
        assertEquals(Country.keyOf("Подвір'я"), Country.keyOf("ПОДВІР’Я"));
        assertEquals(Country.keyOf("Подвір'я"), Country.keyOf("подвірʼя"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ыы", "Эра", "Ёлка", "Объезд", "<red>Evil", "Tab\tName", "Zürich", "Ελλάδα",
            "'Січ", "Січ'", "Сі''ч", "Сі' ч", "Сі 'ч", "Київ'2", "'''", "Ab\"c", "Ab`c"})
    void rejectsOtherCharacters(String name) {
        assertFalse(PATTERN.matcher(name).matches(), name);
    }
}
