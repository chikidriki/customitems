package me.custom.items;

import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.util.RayTraceResult;

import java.util.*;

public class PickaxeListener implements Listener {

    private final CustomItems plugin;
    private final Map<Material, ItemStack> smelt = new HashMap<>();
    private boolean busy;

    public PickaxeListener(CustomItems plugin) {
        this.plugin = plugin;
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe r = it.next();
            if (r instanceof FurnaceRecipe f && f.getInputChoice() instanceof RecipeChoice.MaterialChoice mc) {
                for (Material m : mc.getChoices()) smelt.putIfAbsent(m, f.getResult());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (busy) return;
        Player p = e.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (!"pickaxe".equals(Items.type(tool))) return;
        if (p.getGameMode() == GameMode.CREATIVE) return;

        Block origin = e.getBlock();
        if (origin.getState() instanceof Container) return;

        FileConfiguration cfg = plugin.getConfig();
        boolean magnet = cfg.getBoolean("pickaxe.magnet", true);

        List<ItemStack> all = new ArrayList<>(origin.getDrops(tool, p));
        e.setDropItems(false);
        if (magnet) {
            p.giveExp(e.getExpToDrop());
            e.setExpToDrop(0);
        }

        if (cfg.getBoolean("pickaxe.drill", true) && !p.isSneaking()) {
            for (Block b : neighbours(p, origin)) {
                BlockBreakEvent ev = new BlockBreakEvent(b, p);
                boolean ok;
                busy = true;
                try {
                    ok = ev.callEvent();
                } finally {
                    busy = false;
                }
                if (!ok) continue;
                if (ev.isDropItems()) all.addAll(b.getDrops(tool, p));
                int exp = ev.getExpToDrop();
                if (exp > 0) {
                    if (magnet) p.giveExp(exp);
                    else b.getWorld().spawn(b.getLocation().add(0.5, 0.5, 0.5), ExperienceOrb.class, o -> o.setExperience(exp));
                }
                b.getWorld().playEffect(b.getLocation(), Effect.STEP_SOUND, b.getBlockData());
                b.setType(Material.AIR);
            }
        }

        give(p, tool, all, origin.getLocation().add(0.5, 0.5, 0.5));
    }

    private void give(Player p, ItemStack tool, List<ItemStack> drops, Location at) {
        FileConfiguration cfg = plugin.getConfig();
        boolean magnet = cfg.getBoolean("pickaxe.magnet", true);
        boolean smeltOn = cfg.getBoolean("pickaxe.autosmelt", true) && !tool.containsEnchantment(Enchantment.SILK_TOUCH);

        for (ItemStack d : drops) {
            ItemStack out = d;
            if (smeltOn) {
                ItemStack r = smelt.get(d.getType());
                if (r != null) {
                    out = r.clone();
                    out.setAmount(r.getAmount() * d.getAmount());
                }
            }
            if (magnet) {
                for (ItemStack left : p.getInventory().addItem(out).values())
                    p.getWorld().dropItemNaturally(p.getLocation(), left);
            } else {
                at.getWorld().dropItemNaturally(at, out);
            }
        }
    }

    private List<Block> neighbours(Player p, Block origin) {
        RayTraceResult r = p.rayTraceBlocks(6);
        BlockFace f = (r != null && r.getHitBlockFace() != null) ? r.getHitBlockFace() : BlockFace.UP;
        int rad = plugin.getConfig().getInt("pickaxe.radius", 1);
        List<Block> list = new ArrayList<>();
        for (int a = -rad; a <= rad; a++) {
            for (int b = -rad; b <= rad; b++) {
                if (a == 0 && b == 0) continue;
                int dx, dy, dz;
                switch (f) {
                    case UP, DOWN -> { dx = a; dy = 0; dz = b; }
                    case NORTH, SOUTH -> { dx = a; dy = b; dz = 0; }
                    default -> { dx = 0; dy = a; dz = b; }
                }
                Block t = origin.getRelative(dx, dy, dz);
                Material m = t.getType();
                if (m.isAir() || t.isLiquid() || m.getHardness() < 0) continue;
                if (!Tag.MINEABLE_PICKAXE.isTagged(m)) continue;
                if (t.getState() instanceof Container) continue;
                list.add(t);
            }
        }
        return list;
    }
}
