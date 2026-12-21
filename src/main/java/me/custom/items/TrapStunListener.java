package me.custom.items;

import io.papermc.paper.event.player.PlayerElytraBoostEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;

import java.util.*;

public class TrapStunListener implements Listener {

    private final CustomItems plugin;
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> stunned = new HashMap<>();
    private final Map<Block, BlockData> cage = new HashMap<>();

    public TrapStunListener(CustomItems plugin) {
        this.plugin = plugin;
    }

    // ---------- использование предметов ----------

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        Player p = e.getPlayer();

        // оглушённый не может юзать фейерверк (ни в руке, ни из арбалета)
        if (isStunned(p)) {
            if (isFirework(e.getItem())) e.setCancelled(true);
            if (e.getHand() != EquipmentSlot.HAND) return;
        }

        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        String type = Items.type(e.getItem());
        if (type == null) return;

        switch (type) {
            case "trap" -> {
                e.setCancelled(true);
                useTrap(p);
            }
            case "stun" -> {
                e.setCancelled(true);
                useStun(p);
            }
            default -> {}
        }
    }

    private boolean isFirework(ItemStack item) {
        if (item == null) return false;
        if (item.getType() == Material.FIREWORK_ROCKET) return true;
        if (item.getItemMeta() instanceof CrossbowMeta cm) {
            for (ItemStack ch : cm.getChargedProjectiles())
                if (ch.getType() == Material.FIREWORK_ROCKET) return true;
        }
        return false;
    }

    private long cooldownLeft(Player p, String type) {
        Long until = cooldowns.get(p.getUniqueId() + ":" + type);
        long left = until == null ? 0 : until - System.currentTimeMillis();
        return Math.max(0, left);
    }

    private void setCooldown(Player p, String type, int seconds) {
        cooldowns.put(p.getUniqueId() + ":" + type, System.currentTimeMillis() + seconds * 1000L);
    }

    private void consume(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        hand.setAmount(hand.getAmount() - 1);
    }

    private void msg(Player p, String text, NamedTextColor color) {
        p.sendActionBar(Component.text(text, color));
    }

    // ---------- трапка ----------

    private void useTrap(Player p) {
        long left = cooldownLeft(p, "trap");
        if (left > 0) {
            msg(p, "Трапка на перезарядке: " + (left / 1000 + 1) + " c", NamedTextColor.RED);
            return;
        }

        int r = plugin.getConfig().getInt("trap.radius", 2);
        int h = plugin.getConfig().getInt("trap.height", 3);
        int sec = plugin.getConfig().getInt("trap.duration-seconds", 15);
        Material mat = Material.matchMaterial(plugin.getConfig().getString("trap.material", "OBSIDIAN"));
        if (mat == null || !mat.isBlock()) mat = Material.OBSIDIAN;

        Location c = p.getLocation().getBlock().getLocation();
        Map<Block, BlockData> mine = new HashMap<>();

        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                for (int y = -1; y <= h; y++) {
                    boolean capOrFloor = (y == -1 || y == h);
                    boolean wall = Math.abs(x) == r || Math.abs(z) == r;
                    if (!capOrFloor && !wall) continue;
                    Block b = c.clone().add(x, y, z).getBlock();
                    if (!(b.getType().isAir() || b.isReplaceable())) continue;
                    BlockData old = b.getBlockData();
                    mine.put(b, old);
                    cage.put(b, old);
                    b.setType(mat, false);
                }
            }
        }

        consume(p);
        setCooldown(p, "trap", plugin.getConfig().getInt("trap.cooldown-seconds", 30));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_PLACE, 1f, 0.8f);
        msg(p, "Трапка установлена", NamedTextColor.LIGHT_PURPLE);

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> restore(mine), sec * 20L);
    }

    private void restore(Map<Block, BlockData> blocks) {
        for (Map.Entry<Block, BlockData> en : blocks.entrySet()) {
            if (cage.remove(en.getKey()) != null) en.getKey().setBlockData(en.getValue(), false);
        }
    }

    public void restoreAll() {
        for (Map.Entry<Block, BlockData> en : new HashMap<>(cage).entrySet())
            en.getKey().setBlockData(en.getValue(), false);
        cage.clear();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCageBreak(BlockBreakEvent e) {
        if (cage.containsKey(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(cage::containsKey);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(cage::containsKey);
    }

    // ---------- стан ----------

    private void useStun(Player p) {
        long left = cooldownLeft(p, "stun");
        if (left > 0) {
            msg(p, "Стан на перезарядке: " + (left / 1000 + 1) + " c", NamedTextColor.RED);
            return;
        }

        double radius = plugin.getConfig().getDouble("stun.radius", 6);
        int sec = plugin.getConfig().getInt("stun.duration-seconds", 3);

        List<Player> targets = new ArrayList<>();
        for (Player t : p.getWorld().getNearbyPlayers(p.getLocation(), radius)) {
            if (t.equals(p)) continue;
            if (t.getGameMode() == GameMode.CREATIVE || t.getGameMode() == GameMode.SPECTATOR) continue;
            targets.add(t);
        }
        if (targets.isEmpty()) {
            msg(p, "Рядом нет игроков", NamedTextColor.GRAY);
            return;
        }

        for (Player t : targets) stun(t, sec);

        consume(p);
        setCooldown(p, "stun", plugin.getConfig().getInt("stun.cooldown-seconds", 20));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 1.6f);
        p.getWorld().spawnParticle(Particle.CRIT, p.getLocation().add(0, 1, 0), 60, 1.5, 0.5, 1.5, 0.1);
        msg(p, "Стан наложен на игроков: " + targets.size(), NamedTextColor.GREEN);
    }

    private void stun(Player t, int sec) {
        stunned.put(t.getUniqueId(), System.currentTimeMillis() + sec * 1000L);
        t.setGliding(false);
        t.getWorld().spawnParticle(Particle.CRIT, t.getLocation().add(0, 1, 0), 30, 0.5, 0.8, 0.5, 0.1);
        t.playSound(t.getLocation(), Sound.BLOCK_ANVIL_LAND, 1f, 1.2f);
        msg(t, "Вы не можете летать и юзать фейерверк!", NamedTextColor.RED);
    }

    private boolean isStunned(Player p) {
        Long until = stunned.get(p.getUniqueId());
        if (until == null) return false;
        if (until < System.currentTimeMillis()) {
            stunned.remove(p.getUniqueId());
            return false;
        }
        return true;
    }

    // нельзя использовать фейерверк для буста на элитрах
    @EventHandler
    public void onElytraBoost(PlayerElytraBoostEvent e) {
        if (isStunned(e.getPlayer())) e.setCancelled(true);
    }

    // нельзя начать полёт на элитрах
    @EventHandler
    public void onGlide(EntityToggleGlideEvent e) {
        if (e.getEntity() instanceof Player p && e.isGliding() && isStunned(p)) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        stunned.remove(e.getPlayer().getUniqueId());
    }
}
