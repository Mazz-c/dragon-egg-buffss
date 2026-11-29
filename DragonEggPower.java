package dev.dragoneggpower;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class DragonEggPower extends JavaPlugin implements Listener {

    private static final String TEAM_NAME = "dragonegg_glow";
    // Short duration, refreshed constantly, so effects can never outlive the egg by more than a moment
    private static final int EFFECT_TICKS = 80;

    private final Set<UUID> buffed = new HashSet<>();
    private Team glowTeam;

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);

        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        glowTeam = board.getTeam(TEAM_NAME);
        if (glowTeam == null) glowTeam = board.registerNewTeam(TEAM_NAME);
        glowTeam.color(NamedTextColor.DARK_PURPLE); // purple glow outline

        // Tag any eggs that are already lying around
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) tagEgg(e);
        }

        // Every 10 ticks: give / refresh / remove effects
        Bukkit.getScheduler().runTaskTimer(this, this::tick, 10L, 10L);
    }

    @Override
    public void onDisable() {
        for (UUID id : new HashSet<>(buffed)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) removeEffects(p);
        }
        buffed.clear();
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) untagEgg(e);
        }
        if (glowTeam != null) {
            try { glowTeam.unregister(); } catch (IllegalStateException ignored) {}
        }
    }

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean has = p.getInventory().contains(Material.DRAGON_EGG)
                    || p.getItemOnCursor().getType() == Material.DRAGON_EGG;
            if (has && !p.isDead()) {
                // Amplifier is zero-based: 1 = Resistance II, 0 = Fire Resistance I
                p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, EFFECT_TICKS, 1, true, false, true));
                p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, EFFECT_TICKS, 0, true, false, true));
                buffed.add(p.getUniqueId());
            } else if (buffed.remove(p.getUniqueId())) {
                removeEffects(p);
            }
        }
    }

    private void removeEffects(Player p) {
        p.removePotionEffect(PotionEffectType.RESISTANCE);
        p.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        if (buffed.remove(e.getPlayer().getUniqueId())) removeEffects(e.getPlayer());
    }

    // ---- Ground egg: glowing + purple name tag ----

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent e) {
        tagEgg(e.getEntity());
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity ent : e.getEntities()) tagEgg(ent);
    }

    private boolean isEgg(Entity e) {
        if (e instanceof Item item) return item.getItemStack().getType() == Material.DRAGON_EGG;
        if (e instanceof FallingBlock fb) return fb.getBlockData().getMaterial() == Material.DRAGON_EGG;
        return false;
    }

    private void tagEgg(Entity e) {
        if (!isEgg(e)) return;
        e.setGlowing(true);
        e.customName(Component.text("Dragon Egg", NamedTextColor.DARK_PURPLE));
        e.setCustomNameVisible(true);
        glowTeam.addEntry(e.getUniqueId().toString());
    }

    private void untagEgg(Entity e) {
        if (!isEgg(e)) return;
        e.setGlowing(false);
        e.customName(null);
        e.setCustomNameVisible(false);
        glowTeam.removeEntry(e.getUniqueId().toString());
    }
}
