package com.ucucraft.countries.gui;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.sub.AcceptSub;
import com.ucucraft.countries.command.sub.AllianceSub;
import com.ucucraft.countries.command.sub.ClaimSub;
import com.ucucraft.countries.command.sub.CreateSub;
import com.ucucraft.countries.command.sub.DisbandSub;
import com.ucucraft.countries.command.sub.EraSub;
import com.ucucraft.countries.command.sub.LeaveSub;
import com.ucucraft.countries.command.sub.PathSub;
import com.ucucraft.countries.command.sub.PeaceSub;
import com.ucucraft.countries.command.sub.RenameSub;
import com.ucucraft.countries.command.sub.UnclaimSub;
import com.ucucraft.countries.command.sub.VaultSub;
import com.ucucraft.countries.command.sub.WarSub;
import com.ucucraft.countries.command.sub.InviteSub;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.vault.VaultListener;

/**
 * Every button routes through the matching subcommand, so the GUI cannot drift from the
 * command rules, permissions or messages.
 */
public final class Actions {

    private static final String[] NONE = new String[0];

    private final VaultListener vaultGui;
    private final CreateSub create;
    private final RenameSub rename;
    private final LeaveSub leave;
    private final DisbandSub disband;
    private final InviteSub invite;
    private final AcceptSub accept;
    private final EraSub era;
    private final PathSub path;
    private final ClaimSub claim;
    private final UnclaimSub unclaim;
    private final VaultSub vault;
    private final AllianceSub ally;
    private final WarSub war;
    private final PeaceSub peace;

    public Actions(Services services, VaultListener vaultGui) {
        this.vaultGui = vaultGui;
        this.create = new CreateSub(services);
        this.rename = new RenameSub(services);
        this.leave = new LeaveSub(services);
        this.disband = new DisbandSub(services);
        this.invite = new InviteSub(services);
        this.accept = new AcceptSub(services);
        this.era = new EraSub(services);
        this.path = new PathSub(services);
        this.claim = new ClaimSub(services);
        this.unclaim = new UnclaimSub(services);
        this.vault = new VaultSub(services, vaultGui);
        this.ally = new AllianceSub(services);
        this.war = new WarSub(services);
        this.peace = new PeaceSub(services);
    }

    public void create(Player player, String name) {
        create.execute(player, words(name));
    }

    public void rename(Player player, String name) {
        rename.execute(player, words(name));
    }

    public void leave(Player player) {
        leave.execute(player, NONE);
    }

    public void disband(Player player) {
        disband.execute(player, NONE);
    }

    public void invite(Player player, String target) {
        invite.execute(player, new String[]{target});
    }

    public void acceptInvite(Player player, String inviter) {
        accept.execute(player, new String[]{inviter});
    }

    public void advanceEra(Player player) {
        era.execute(player, new String[]{"advance"});
    }

    public void choosePath(Player player, String pathId) {
        path.execute(player, new String[]{"choose", pathId});
    }

    public void useAbility(Player player, String abilityId) {
        path.execute(player, new String[]{"use", abilityId});
    }

    public void claim(Player player) {
        claim.execute(player, NONE);
    }

    public void unclaim(Player player) {
        unclaim.execute(player, NONE);
    }

    public void trust(Player player, String member, boolean trusted) {
        vault.execute(player, new String[]{trusted ? "trust" : "untrust", member});
    }

    public void allyInvite(Player player, String country) {
        ally.execute(player, prefixed("invite", country));
    }

    public void allyAccept(Player player, String country) {
        ally.execute(player, prefixed("accept", country));
    }

    public void allyBreak(Player player, String country) {
        ally.execute(player, prefixed("disband", country));
    }

    public void declareWar(Player player, String country) {
        war.execute(player, words(country));
    }

    public void peace(Player player, String country) {
        peace.execute(player, words(country));
    }

    public void openVault(Player player, Country country) {
        vaultGui.open(player, country, 0);
    }

    private static String[] words(String text) {
        return text.trim().split("\\s+");
    }

    private static String[] prefixed(String action, String text) {
        String[] words = words(text);
        String[] args = new String[words.length + 1];
        args[0] = action;
        System.arraycopy(words, 0, args, 1, words.length);
        return args;
    }
}
