package com.ucucraft.countries.menu.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.ui.core.Frame;
import com.ucucraft.ui.core.Hit;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.lint.HudModel;
import com.ucucraft.ui.lint.VisualLint;
import com.ucucraft.ui.preview.Rasterizer;
import com.ucucraft.ui.session.FakeHost;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiConfig;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

/**
 * Every country screen, for every kind of viewer, drawn from fixture data with the real language
 * file and checked for visual bugs: overflowing or overlapping text, unreadable contrast, things
 * outside the panel, tiny or ambiguous click targets, too many entities. Each screen is also
 * checked with every button hovered and after every button is clicked.
 *
 * <p>Previews for people go to build/ui-previews. Golden snapshots in src/test/resources/ui-golden
 * catch unintended changes; rerun with -Pui.updateGolden after an intended one.
 */
class ScreensTest {

    static final UiConfig CONFIG = UiConfig.defaults();
    static final YamlConfiguration LANG = loadLang();
    static final Set<String> MISSING = new TreeSet<>();
    static final Set<String> TAGGED_RAW = new TreeSet<>();
    static final File PREVIEWS = new File(System.getProperty("ui.previewDir", "build/ui-previews"));
    static final File GOLDEN = new File(System.getProperty("ui.goldenDir", "src/test/resources/ui-golden"));
    static final boolean UPDATE = Boolean.getBoolean("ui.updateGolden");

    record Named(String name, Function<MenuContext, Screen> make) {
        @Override
        public String toString() {
            return name;
        }
    }

    static List<Named> screens() {
        UUID own = Fixture.uuid(100);
        UUID foreign = Fixture.uuid(102);
        return List.of(
                new Named("hall", HallScreen::new),
                new Named("countries", CountriesScreen::new),
                new Named("country-own", c -> new CountryScreen(c, own)),
                new Named("country-foreign", c -> new CountryScreen(c, foreign)),
                new Named("country-ally", c -> new CountryScreen(c, Fixture.uuid(101))),
                new Named("country-gone", c -> new CountryScreen(c, Fixture.uuid(999))),
                new Named("member", c -> new MemberScreen(c, own, Fixture.uuid(1002))),
                new Named("member-self", c -> new MemberScreen(c, own, Fixture.VIEWER)),
                new Named("invite", InviteScreen::new),
                new Named("invitations", InvitationsScreen::new),
                new Named("diplomacy", DiplomacyScreen::new),
                new Named("land", LandScreen::new),
                new Named("progress", ProgressScreen::new),
                new Named("paths", PathsScreen::new),
                new Named("path", c -> new PathScreen(c, "warlord")));
    }

    static Stream<Arguments> cases() {
        List<Arguments> out = new ArrayList<>();
        for (Fixture.Kind kind : Fixture.Kind.values()) {
            for (Named screen : screens()) {
                out.add(Arguments.of(kind, screen));
            }
        }
        return out.stream();
    }

    // ---- plumbing ----

    private static YamlConfiguration loadLang() {
        try (var in = ScreensTest.class.getClassLoader().getResourceAsStream("lang/en.yml")) {
            assertNotNull(in, "lang/en.yml not on the test class path");
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String text(String key, String... placeholders) {
        String value = LANG.getString(key);
        if (value == null) {
            MISSING.add(key);
            value = key;
        }
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            value = value.replace("{" + placeholders[i] + "}", placeholders[i + 1]);
        }
        return value;
    }

    static final MenuContext.Lang LANG_ADAPTER = new MenuContext.Lang() {
        @Override
        public Component t(String key, String... placeholders) {
            return MiniMessage.miniMessage().deserialize(text(key, placeholders));
        }

        @Override
        public String raw(String key, String... placeholders) {
            String value = text(key, placeholders);
            if (value.contains("<") && value.contains(">")) {
                TAGGED_RAW.add(key);
            }
            return value;
        }
    };

    static final class Actions implements MenuContext.Actions {
        final List<String> ran = new ArrayList<>();
        int treasuries;

        @Override
        public List<Component> run(UUID viewer, String... args) {
            ran.add(String.join(" ", args));
            return List.of(Component.text("Done: " + String.join(" ", args)));
        }

        @Override
        public void openTreasury(UUID viewer) {
            treasuries++;
        }
    }

    /** A session showing the hall with the screen under test on top, as a player would reach it. */
    static final class Run {
        final FakeHost host = new FakeHost();
        final Actions actions = new Actions();
        final Fixture data;
        final MenuContext context;
        final UiSession session;

        Run(Fixture.Kind kind, Named screen) {
            data = new Fixture(kind);
            context = new MenuContext(Fixture.VIEWER, data, actions, LANG_ADAPTER, new Kit(CONFIG.theme()), HallScreen::new);
            session = new UiSession(CONFIG, host, UiSession.Texts.english());
            assertTrue(session.open(new HallScreen(context)));
            session.anchored();
            if (!screen.name().equals("hall")) {
                session.push(screen.make().apply(context));
            }
            session.render();
        }

        Frame frame() {
            return session.frame();
        }

        void settle() {
            for (int i = 0; i < CONFIG.clickCooldown() + 1; i++) {
                session.tick();
            }
            session.render();
        }
    }

    static void assertClean(Frame frame, String where) {
        var errors = VisualLint.errors(VisualLint.check(frame, VisualLint.Rules.defaults(CONFIG.entityBudget())));
        if (!errors.isEmpty()) {
            StringBuilder message = new StringBuilder(where).append(": ").append(errors.size()).append(" visual errors");
            errors.stream().limit(25).forEach(e -> message.append("\n  ").append(e));
            fail(message.toString());
        }
    }

    static List<Hit> sample(List<Hit> hits, int max) {
        if (hits.size() <= max) {
            return hits;
        }
        List<Hit> out = new ArrayList<>();
        for (int i = 0; i < max; i++) {
            out.add(hits.get(i * hits.size() / max));
        }
        return out;
    }

    // ---- tests ----

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("cases")
    void drawsWithoutVisualErrors(Fixture.Kind kind, Named screen) throws IOException {
        Run run = new Run(kind, screen);
        String name = kind.name().toLowerCase() + "-" + screen.name();
        assertClean(run.frame(), name);
        assertEquals(run.frame().ops().size(), run.host.live());
        writePreview(name, run.frame());
        compareGolden(name, run.frame());
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("cases")
    void everyHoverStateIsClean(Fixture.Kind kind, Named screen) {
        Run run = new Run(kind, screen);
        List<Hit> hits = sample(run.frame().hits(), 30);
        for (Hit hit : hits) {
            run.session.pointer(hit.bounds().cx(), hit.bounds().cy());
            run.session.render();
            assertClean(run.frame(), kind + " " + screen + " hovering " + hit.key());
        }
    }

    /** Clicks every button once in a fresh session and checks whatever comes up next. */
    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("cases")
    void everyClickLeadsSomewhereClean(Fixture.Kind kind, Named screen) {
        List<String> keys = sample(new Run(kind, screen).frame().hits().stream().filter(Hit::clickable).toList(), 40)
                .stream().map(Hit::key).toList();
        for (String key : keys) {
            Run run = new Run(kind, screen);
            run.settle();
            Hit hit = run.frame().hit(key);
            assertNotNull(hit, key);
            run.session.pointer(hit.bounds().cx(), hit.bounds().cy());
            run.session.click(Node.Click.PRIMARY);
            if (run.host.submit != null) {
                run.host.answer("Testland");
            }
            run.settle();
            if (run.session.state() == UiSession.State.CLOSED) {
                assertEquals(0, run.host.live(), "closing via " + key + " left entities");
                continue;
            }
            assertClean(run.frame(), kind + " " + screen + " after clicking " + key);
            if (run.session.hasModal()) {
                Hit yes = run.frame().hitById("modal-yes");
                assertNotNull(yes, "confirmation without a yes button after " + key);
                run.session.pointer(yes.bounds().cx(), yes.bounds().cy());
                run.session.click(Node.Click.PRIMARY);
                run.settle();
                assertTrue(!run.actions.ran.isEmpty() || run.session.depth() >= 1,
                        "confirming " + key + " did nothing");
                assertClean(run.frame(), kind + " " + screen + " after confirming " + key);
            }
        }
    }

    @Test
    void landMapScrollsOnlyAShortWay() {
        Run run = new Run(Fixture.Kind.LEADER, new Named("land", LandScreen::new));
        LandScreen land = (LandScreen) run.session.top();
        for (int i = 0; i < 50; i++) {
            run.session.move(1, 0);
            run.session.move(0, -1);
        }
        assertEquals(run.data.panRange, land.offsetX());
        assertEquals(-run.data.panRange, land.offsetZ());
        run.session.render();
        assertClean(run.frame(), "land scrolled to the corner");
        for (int i = 0; i < 100; i++) {
            run.session.move(-1, 1);
        }
        assertEquals(-run.data.panRange, land.offsetX());
        assertEquals(run.data.panRange, land.offsetZ());
    }

    @Test
    void landScrollingOnlyRecoloursCells() {
        Run run = new Run(Fixture.Kind.LEADER, new Named("land", LandScreen::new));
        int before = run.host.live();
        run.session.move(1, 0);
        run.session.render();
        assertEquals(before, run.host.live(), "scrolling must reuse the same entities");
    }

    @Test
    void landClicksClaimAndRelease() {
        Run run = new Run(Fixture.Kind.LEADER, new Named("land", LandScreen::new));
        run.settle();
        // Column 8, row 5 is the player's chunk (own land): releasing asks first.
        clickCell(run, 8, 5);
        assertTrue(run.session.hasModal(), "releasing own land must ask first");
        Hit yes = run.frame().hitById("modal-yes");
        run.session.pointer(yes.bounds().cx(), yes.bounds().cy());
        run.session.click(Node.Click.PRIMARY);
        assertEquals(List.of("unclaim 3 -2"), run.actions.ran);
        run.settle();
        // Three chunks east of the player is claimable in the fixture.
        clickCell(run, 11, 5);
        assertEquals("claim 6 -2", run.actions.ran.getLast());
    }

    private static void clickCell(Run run, int col, int row) {
        Hit cell = run.frame().hitById("c" + col + "_" + row);
        assertNotNull(cell);
        run.session.pointer(cell.bounds().cx(), cell.bounds().cy());
        run.session.render();
        run.session.click(Node.Click.PRIMARY);
        run.settle();
    }

    @Test
    void wandererCannotChangeLand() {
        Run run = new Run(Fixture.Kind.WANDERER, new Named("land", LandScreen::new));
        run.settle();
        clickCell(run, 8, 5);
        clickCell(run, 11, 5);
        assertTrue(run.actions.ran.isEmpty(), run.actions.ran.toString());
    }

    @Test
    void entityCountStaysLow() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Named screen : screens()) {
            Run run = new Run(Fixture.Kind.STRESS, screen);
            counts.put(screen.name(), run.frame().ops().size());
        }
        int max = counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        assertTrue(max <= CONFIG.entityBudget(), counts.toString());
        System.out.println("[ui] entities per screen (stress): " + counts);
    }

    @Test
    void wholeScreenPreview() throws IOException {
        Run run = new Run(Fixture.Kind.LEADER, new Named("hall", HallScreen::new));
        for (HudModel.Screen screen : List.of(new HudModel.Screen(1920, 1080, 4, 1, 2, 8, true, 10),
                new HudModel.Screen(1280, 720, 3, 2, 2, 8, false, 10))) {
            PREVIEWS.mkdirs();
            ImageIO.write(Rasterizer.onScreen(run.frame(), CONFIG, screen, 70), "png",
                    new File(PREVIEWS, "screen-" + screen.width() + "x" + screen.height() + ".png"));
        }
    }

    @AfterAll
    static void languageFileIsComplete() {
        assertTrue(MISSING.isEmpty(), "keys missing from lang/en.yml: " + MISSING);
        assertTrue(TAGGED_RAW.isEmpty(), "keys shown as plain text must not use MiniMessage tags: " + TAGGED_RAW);
    }

    // ---- images ----

    private static void writePreview(String name, Frame frame) throws IOException {
        PREVIEWS.mkdirs();
        ImageIO.write(Rasterizer.panel(frame, 3, Rasterizer.Mode.TEXT, false), "png", new File(PREVIEWS, name + ".png"));
        ImageIO.write(Rasterizer.panel(frame, 2, Rasterizer.Mode.TEXT, true), "png", new File(PREVIEWS, name + "-targets.png"));
    }

    private static void compareGolden(String name, Frame frame) throws IOException {
        var image = Rasterizer.panel(frame, 1, Rasterizer.Mode.INK, false);
        File file = new File(GOLDEN, name + ".png");
        if (UPDATE || !file.exists()) {
            GOLDEN.mkdirs();
            ImageIO.write(image, "png", file);
            return;
        }
        double diff = Rasterizer.difference(ImageIO.read(file), image, 2);
        if (diff > 0) {
            File actual = new File(PREVIEWS, name + "-actual-ink.png");
            PREVIEWS.mkdirs();
            ImageIO.write(image, "png", actual);
            fail(String.format("%s changed from its golden snapshot (%.2f%% of pixels); see %s. "
                    + "If intended, run: sh gradlew test -Pui.updateGolden", name, diff * 100, actual));
        }
    }
}
