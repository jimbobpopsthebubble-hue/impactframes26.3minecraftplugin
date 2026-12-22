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

    @Override public void onEnable() {
        saveDefaultConfig();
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

        long t = Math.max(4, getConfig().getLong("frame-ticks"));
        clear(p);
        effect("add", p);
        p.playSound(p, Sound.BLOCK_ANVIL_LAND, 0.6f, 1.8f);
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
        effect("remove", p);
    }

    // minecraft:invert ships with the game, so no resource pack is needed.
    private void effect(String action, Player p) {
        if (p.isOnline())
            {
            String cmd = "minecraft:posteffect " + action + " " + p.getName() + " minecraft:invert";
            boolean ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            getLogger().info("Ran '" + cmd + "' -> " + ok);
        }
    }
}
