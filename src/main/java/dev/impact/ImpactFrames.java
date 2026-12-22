package dev.impact;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class ImpactFrames extends JavaPlugin implements Listener {
    private final Map<UUID, Long> last = new HashMap<>();
    private final Set<Mob> frozen = new HashSet<>();
    private CommandSender silent;

    @Override public void onEnable() {
        saveDefaultConfig();
        silent = Bukkit.createCommandSender(msg -> {});
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override public void onDisable() {
        frozen.forEach(m -> m.setAI(true));
        Bukkit.getOnlinePlayers().forEach(this::clear);
    }

    @Override public boolean onCommand(CommandSender s, Command c, String l, String[] args) {
        if (s instanceof Player p) impact(p);
        return true;
    }

    // Only fires uncancelled when the entity actually has a totem to pop.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTotemPop(EntityResurrectEvent e) {
        LivingEntity victim = e.getEntity();
        EntityDamageEvent cause = victim.getLastDamageCause();
        if (cause == null) return;
        Entity attacker = cause.getDamageSource().getCausingEntity();
        if (attacker == null || attacker.equals(victim)) return; // falls, lava, own explosions

        if (attacker instanceof Player p) impact(p);
        if (victim instanceof Player v) impact(v);
        else if (victim instanceof Mob m) freeze(m);
    }

    private boolean impact(Player p) {
        long now = System.currentTimeMillis();
        if (now - last.getOrDefault(p.getUniqueId(), 0L) < getConfig().getLong("cooldown-ms")) return false;
        last.put(p.getUniqueId(), now);

        long t = Math.max(1, getConfig().getLong("frame-ticks"));
        clear(p);
        effect("add", p, "light");
        p.playSound(p, Sound.BLOCK_ANVIL_LAND, 0.6f, 1.8f);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            effect("remove", p, "light");
            effect("add", p, "dark");
        }, t);
        Bukkit.getScheduler().runTaskLater(this, () -> clear(p), t * 2);
        return true;
    }

    private void freeze(Mob m) {
        long ticks = getConfig().getLong("mob-freeze-ticks");
        if (ticks <= 0 || !m.hasAI() || !frozen.add(m)) return;
        m.setAI(false);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            m.setAI(true);
            frozen.remove(m);
        }, ticks);
    }

    private void clear(Player p) {
        effect("remove", p, "light");
        effect("remove", p, "dark");
    }

    private void effect(String action, Player p, String name) {
        if (p.isOnline())
            Bukkit.dispatchCommand(silent, "minecraft:posteffect " + action + " " + p.getName() + " impact:" + name);
    }
}
