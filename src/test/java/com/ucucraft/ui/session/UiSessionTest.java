package com.ucucraft.ui.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.DrawOp;
import com.ucucraft.ui.core.FontMetrics;
import com.ucucraft.ui.core.Hit;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.core.Rect;
import com.ucucraft.ui.lint.VisualLint;

import net.kyori.adventure.text.Component;

/**
 * The session's state machine: what happens to the menu when the game gets in the way
 * (inventory, dialogs, damage, effects, teleports...) and that nothing is ever left behind.
 */
class UiSessionTest {

    /** A screen with a counter button, a button opening a child, a confirm and a prompt. */
    static final class TestScreen extends Screen {
        final String name;
        int clicks;
        int scrolled;
        int moved;
        String typed;

        TestScreen(String name) {
            this.name = name;
        }

        @Override
        public Component title() {
            return Component.text(name);
        }

        @Override
        public Node<?> render(UiSession ui, float width, float height) {
            Kit kit = ui.kit();
            return Box.column(
                    kit.text("Clicked " + clicks).id("count"),
                    kit.button("inc", Component.text("Count"), () -> clicks++),
                    kit.button("child", Component.text("Child"), () -> ui.push(new TestScreen(name + "+"))),
                    kit.danger("risky", Component.text("Risky"), null,
                            () -> ui.confirm(Component.text("Sure?"), Component.text("Really"), Component.text("Yes"), true,
                                    () -> clicks += 100)),
                    kit.button("ask", Component.text("Ask"), () -> ui.prompt(Component.text("Name"), Component.text("Name"), "",
                            16, value -> typed = value)),
                    kit.button("off", Component.text("Disabled"), null, null)).gap(4).id("test");
        }

        @Override
        public void onScroll(UiSession ui, int delta) {
            scrolled += delta;
        }

        @Override
        public void onMove(UiSession ui, int dx, int dy) {
            moved++;
        }
    }

    private final FakeHost host = new FakeHost();
    private final UiConfig config = UiConfig.defaults();
    private final UiSession session = new UiSession(config, host, UiSession.Texts.english());
    private final TestScreen root = new TestScreen("Root");

    private void openAnchored() {
        assertTrue(session.open(root));
        session.anchored();
    }

    /** Points at the node with this id and clicks it, waiting out the click cooldown first. */
    private void clickId(String id) {
        for (int i = 0; i < config.clickCooldown(); i++) {
            session.tick();
        }
        Hit hit = session.frame().hitById(id);
        assertNotNull(hit, "no target " + id);
        session.pointer(hit.bounds().cx(), hit.bounds().cy());
        session.click(Node.Click.PRIMARY);
    }

    private void assertClean() {
        assertEquals(UiSession.State.CLOSED, session.state());
        assertEquals(0, host.live(), "drawables left on the client");
        assertFalse(host.locked, "viewer still locked");
        assertEquals(host.locks, host.unlocks, "every lock needs exactly one unlock");
        assertEquals(1, host.closedCalls, "closed() must run exactly once");
    }

    private void assertClientMatchesFrame() {
        assertEquals(session.frame().ops().size(), host.client.size());
        for (DrawOp op : session.frame().ops()) {
            assertEquals(op, host.client.get(op.key()), "client out of date for " + op.key());
        }
    }

    @Test
    void drawsOnlyOnceAnchored() {
        assertTrue(session.open(root));
        assertTrue(host.locked);
        assertEquals(UiSession.State.OPENING, session.state());
        session.tick();
        assertEquals(0, host.live(), "nothing may appear before the panel has a place");
        session.anchored();
        assertEquals(UiSession.State.OPEN, session.state());
        assertTrue(host.live() > 0);
        assertClientMatchesFrame();
    }

    @Test
    void failedLockLeavesNothing() {
        host.lockable = false;
        assertFalse(session.open(root));
        assertEquals(UiSession.State.CLOSED, session.state());
        assertEquals(0, host.live());
        assertEquals(0, host.locks);
    }

    @Test
    void clickRunsActionAndOnlyChangedEntitiesAreSent() {
        openAnchored();
        int before = host.patches;
        clickId("inc");
        session.tick();
        assertEquals(1, root.clicks);
        assertEquals(before + 1, host.patches);
        assertClientMatchesFrame();
        Hit count = session.frame().hitById("inc");
        assertNotNull(count);
    }

    @Test
    void clickCooldownStopsDoubleClicks() {
        openAnchored();
        clickId("inc");
        session.click(Node.Click.PRIMARY);
        session.click(Node.Click.PRIMARY);
        assertEquals(1, root.clicks);
    }

    @Test
    void disabledButtonPlaysErrorAndDoesNothing() {
        openAnchored();
        clickId("off");
        assertTrue(host.sounds.contains("error"));
        assertEquals(0, root.clicks);
    }

    @Test
    void navigationBackAndClose() {
        openAnchored();
        clickId("child");
        session.tick();
        assertEquals(2, session.depth());
        assertNotNull(session.frame().hitById("nav-back"), "child screens show a back button");
        clickId("nav-back");
        session.tick();
        assertEquals(1, session.depth());
        assertNull(session.frame().hitById("nav-back"), "the first screen has nothing to go back to");
        session.back();
        assertClean();
        assertEquals(Interrupt.USER, host.closedWith);
    }

    @Test
    void confirmBlocksTheScreenBehind() {
        openAnchored();
        clickId("risky");
        session.tick();
        assertTrue(session.hasModal());
        // Clicking where the count button sits hits the overlay instead.
        Hit under = session.frame().hitById("inc");
        session.pointer(under.bounds().cx(), under.bounds().cy());
        for (int i = 0; i < 5; i++) {
            session.tick();
        }
        session.click(Node.Click.PRIMARY);
        assertEquals(0, root.clicks);
        session.scroll(1);
        session.move(1, 0);
        assertEquals(0, root.scrolled);
        assertEquals(0, root.moved);
        clickId("modal-yes");
        assertEquals(100, root.clicks);
        assertFalse(session.hasModal());
    }

    @Test
    void sneakClosesConfirmBeforeAnythingElse() {
        openAnchored();
        clickId("child");
        clickId("risky");
        session.back();
        assertFalse(session.hasModal());
        assertEquals(2, session.depth());
    }

    @Test
    void inventorySuspendsAndResumes() {
        openAnchored();
        session.interrupt(Interrupt.INVENTORY_OPEN);
        session.tick();
        assertEquals(UiSession.State.SUSPENDED, session.state());
        assertTrue(host.live() > 0, "the panel stays visible behind the inventory");
        assertEquals("Paused", FontMetrics.plain(statusText()));
        clickId("inc");
        session.scroll(3);
        session.move(1, 0);
        session.back();
        assertEquals(0, root.clicks, "input is ignored while suspended");
        assertEquals(0, root.scrolled);
        assertEquals(UiSession.State.SUSPENDED, session.state(), "sneaking in an inventory must not close the menu");
        session.interrupt(Interrupt.INVENTORY_CLOSE);
        assertEquals(UiSession.State.OPEN, session.state());
        clickId("inc");
        assertEquals(1, root.clicks);
    }

    @Test
    void inventoryCloseWithoutOpenIsHarmless() {
        openAnchored();
        session.interrupt(Interrupt.INVENTORY_CLOSE);
        assertEquals(UiSession.State.OPEN, session.state());
    }

    @Test
    void promptSuspendsUntilAnswered() {
        openAnchored();
        clickId("ask");
        assertNotNull(host.prompt);
        assertEquals(UiSession.State.SUSPENDED, session.state());
        // An inventory opening and closing while the dialog is up keeps the menu waiting for it.
        session.interrupt(Interrupt.INVENTORY_OPEN);
        session.interrupt(Interrupt.INVENTORY_CLOSE);
        assertEquals(UiSession.State.SUSPENDED, session.state());
        host.answer("Avalon");
        assertEquals("Avalon", root.typed);
        assertEquals(UiSession.State.OPEN, session.state());
    }

    @Test
    void promptCancelResumes() {
        openAnchored();
        clickId("ask");
        host.dismiss();
        assertNull(root.typed);
        assertEquals(UiSession.State.OPEN, session.state());
    }

    @Test
    void promptAnsweredAfterCloseIsIgnored() {
        openAnchored();
        clickId("ask");
        var submit = host.submit;
        session.close(Interrupt.DAMAGE);
        submit.accept("late");
        assertNull(root.typed);
        assertClean();
    }

    @Test
    void effectsAreRemaskedWithoutClosing() {
        openAnchored();
        session.interrupt(Interrupt.EFFECT_CHANGE);
        assertEquals(1, host.remasks);
        assertEquals(UiSession.State.OPEN, session.state());
    }

    @Test
    void damageTeleportDeathCloseCleanly() {
        for (Interrupt cause : List.of(Interrupt.DAMAGE, Interrupt.TELEPORT, Interrupt.WORLD_CHANGE, Interrupt.DEATH,
                Interrupt.QUIT, Interrupt.GAMEMODE, Interrupt.SEAT_LOST, Interrupt.PLUGIN_DISABLE, Interrupt.REPLACED)) {
            FakeHost h = new FakeHost();
            UiSession s = new UiSession(config, h, UiSession.Texts.english());
            s.open(new TestScreen("x"));
            s.anchored();
            s.interrupt(Interrupt.INVENTORY_OPEN);
            s.interrupt(cause);
            assertEquals(UiSession.State.CLOSED, s.state(), cause.name());
            assertEquals(0, h.live(), cause.name());
            assertFalse(h.locked, cause.name());
            assertEquals(cause, h.closedWith);
            s.interrupt(Interrupt.INVENTORY_CLOSE);
            s.tick();
            s.render();
            assertEquals(0, h.live(), "nothing may come back after " + cause);
        }
    }

    @Test
    void closeBeforeAnchorLeavesNothing() {
        assertTrue(session.open(root));
        session.close(Interrupt.TELEPORT);
        session.anchored();
        assertClean();
    }

    @Test
    void policiesAreConfigurable() {
        UiConfig lenient = config.withPolicy(Interrupt.DAMAGE, Reaction.IGNORE);
        UiSession s = new UiSession(lenient, host, UiSession.Texts.english());
        s.open(root);
        s.anchored();
        s.interrupt(Interrupt.DAMAGE);
        assertEquals(UiSession.State.OPEN, s.state());
    }

    @Test
    void toastsExpire() {
        openAnchored();
        session.toast(List.of(Component.text("one"), Component.text("two")));
        session.tick();
        assertEquals(2, session.toastCount());
        for (int i = 0; i <= config.toastTicks(); i++) {
            session.tick();
        }
        assertEquals(0, session.toastCount());
        assertClientMatchesFrame();
    }

    @Test
    void hoverUpdatesFooterWithTooltip() {
        openAnchored();
        Hit close = session.frame().hitById("nav-close");
        session.pointer(close.bounds().cx(), close.bounds().cy());
        session.tick();
        assertNotNull(session.hovered());
        session.pointerLost();
        session.tick();
        assertNull(session.hovered());
    }

    @Test
    void chromeHasNoVisualErrors() {
        openAnchored();
        session.toast(Component.text("A rather long result line that should still fit"));
        clickId("risky");
        session.tick();
        var errors = VisualLint.errors(VisualLint.check(session.frame(), VisualLint.Rules.defaults(config.entityBudget())));
        assertTrue(errors.isEmpty(), errors.toString());
    }

    /**
     * Random sequences of everything a player and the game can do. Whatever happens, the client
     * matches the frame while open, input never acts while suspended, and closing leaves nothing.
     */
    @Test
    void fuzz() {
        Random random = new Random(1234);
        Interrupt[] interrupts = Interrupt.values();
        for (int run = 0; run < 300; run++) {
            FakeHost h = new FakeHost();
            UiSession s = new UiSession(config, h, UiSession.Texts.english());
            TestScreen screen = new TestScreen("Fuzz");
            if (!s.open(screen)) {
                continue;
            }
            List<String> log = new ArrayList<>();
            boolean anchored = false;
            for (int step = 0; step < 120 && s.state() != UiSession.State.CLOSED; step++) {
                int roll = random.nextInt(14);
                log.add(String.valueOf(roll));
                boolean suspendedBefore = s.state() == UiSession.State.SUSPENDED;
                int clicksBefore = screen.clicks;
                switch (roll) {
                    case 0 -> {
                        if (!anchored) {
                            s.anchored();
                            anchored = true;
                        }
                    }
                    case 1, 2 -> s.tick();
                    case 3 -> s.pointer(random.nextFloat() * config.panelWidth(), random.nextFloat() * config.panelHeight());
                    case 4 -> {
                        for (int i = 0; i < 4; i++) {
                            s.tick();
                        }
                        s.click(random.nextBoolean() ? Node.Click.PRIMARY : Node.Click.SECONDARY);
                    }
                    case 5 -> s.scroll(random.nextInt(5) - 2);
                    case 6 -> s.move(random.nextInt(3) - 1, random.nextInt(3) - 1);
                    case 7 -> {
                        if (random.nextInt(4) == 0) {
                            s.back();
                        }
                    }
                    case 8 -> s.interrupt(random.nextBoolean() ? Interrupt.INVENTORY_OPEN : Interrupt.INVENTORY_CLOSE);
                    case 9 -> s.interrupt(Interrupt.EFFECT_CHANGE);
                    case 10 -> {
                        if (h.submit != null) {
                            if (random.nextBoolean()) {
                                h.answer("x");
                            } else {
                                h.dismiss();
                            }
                        }
                    }
                    case 11 -> s.toast(Component.text("t" + step));
                    case 12 -> s.pointerLost();
                    default -> {
                        if (random.nextInt(10) == 0) {
                            s.interrupt(interrupts[random.nextInt(interrupts.length)]);
                        }
                    }
                }
                if (suspendedBefore && roll == 4) {
                    assertEquals(clicksBefore, screen.clicks, "clicked while suspended: " + log);
                }
                if (s.state() != UiSession.State.CLOSED && anchored) {
                    s.render();
                    assertEquals(s.frame().ops().size(), h.live(), "client out of sync: " + log);
                    Rect panel = new Rect(0, 0, config.panelWidth(), config.panelHeight());
                    for (DrawOp op : s.frame().ops()) {
                        assertTrue(VisualLint.extent(op).within(panel, 0.51f), op.key() + " outside: " + log);
                    }
                }
                if (s.state() != UiSession.State.CLOSED && !anchored) {
                    assertEquals(0, h.live(), "drawn before anchored: " + log);
                }
            }
            s.close(Interrupt.QUIT);
            assertEquals(0, h.live(), "leak after " + log);
            assertFalse(h.locked, "still locked after " + log);
            assertEquals(1, h.closedCalls);
            assertEquals(h.locks, h.unlocks, "lock/unlock mismatch after " + log);
        }
    }

    private Component statusText() {
        for (DrawOp op : session.frame().ops()) {
            if (op instanceof DrawOp.TextOp text && op.key().endsWith("/status#t")) {
                return text.text();
            }
        }
        throw new AssertionError("no status line");
    }
}
