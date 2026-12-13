package com.ucucraft.ui.session;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.ucucraft.ui.core.DrawOp;
import com.ucucraft.ui.core.Patch;

/** A host that keeps the client's drawables in a map, so tests can see exactly what a player would. */
public final class FakeHost implements Host {

    public boolean lockable = true;
    public boolean locked;
    public int locks;
    public int unlocks;
    public int remasks;
    public int patches;
    public int clears;
    public Interrupt closedWith;
    public int closedCalls;
    public final Map<String, DrawOp> client = new HashMap<>();
    public final List<String> sounds = new ArrayList<>();
    public Prompt prompt;
    public Consumer<String> submit;
    public Runnable cancel;

    @Override
    public boolean lock() {
        if (!lockable) {
            return false;
        }
        locks++;
        locked = true;
        return true;
    }

    @Override
    public void unlock() {
        unlocks++;
        locked = false;
        prompt = null;
    }

    @Override
    public void apply(Patch patch) {
        patches++;
        for (DrawOp op : patch.added()) {
            if (client.put(op.key(), op) != null) {
                throw new AssertionError("added twice: " + op.key());
            }
        }
        for (DrawOp op : patch.changed()) {
            if (client.put(op.key(), op) == null) {
                throw new AssertionError("changed but never added: " + op.key());
            }
        }
        for (String key : patch.removed()) {
            if (client.remove(key) == null) {
                throw new AssertionError("removed but never added: " + key);
            }
        }
    }

    @Override
    public void clear() {
        clears++;
        client.clear();
    }

    @Override
    public int live() {
        return client.size();
    }

    @Override
    public void remask() {
        remasks++;
    }

    @Override
    public void prompt(Prompt prompt, Consumer<String> submit, Runnable cancel) {
        this.prompt = prompt;
        this.submit = submit;
        this.cancel = cancel;
    }

    @Override
    public void sound(String name) {
        sounds.add(name);
    }

    @Override
    public void closed(Interrupt reason) {
        closedCalls++;
        closedWith = reason;
    }

    /** Answers the open prompt, as the player pressing confirm. */
    public void answer(String value) {
        Consumer<String> s = submit;
        submit = null;
        cancel = null;
        prompt = null;
        s.accept(value);
    }

    public void dismiss() {
        Runnable c = cancel;
        submit = null;
        cancel = null;
        prompt = null;
        c.run();
    }
}
