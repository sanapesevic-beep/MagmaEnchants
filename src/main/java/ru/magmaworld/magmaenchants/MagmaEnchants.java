package ru.magmaworld.magmaenchants;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class MagmaEnchants extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    public enum CustomEnchant {
        TRENCH("trench", "Траншея", 2, "pickaxe,shovel", "Копает область вокруг блока"),
        MAGNET("magnet", "Магнит", 1, "pickaxe,shovel,axe,hoe", "Тянет дроп в инвентарь"),
        MOB_MAGNET("mob_magnet", "Магнитчик", 1, "sword", "Тянет дроп с мобов в инвентарь"),
        LAVA_WALKER("lava_walker", "Лаваход", 1, "boots", "Превращает лаву под ногами в обсидиан"),
        FILTER("filter", "Фильтр", 1, "sword,pickaxe,axe,shovel,hoe", "Убирает дроп из /setfilter"),
        DROP_MULT("drop_mult", "Умножитель дропа", 3, "hoe", "Шанс удвоить урожай"),
        SMELTER("smelter", "Плавитель", 1, "pickaxe,shovel,axe", "Автопереплавка добытого"),
        WARNER("warner", "Предупреждатель", 1, "pickaxe,shovel,axe,hoe", "Блокирует удар при <=3 прочности"),
        UNBREAKABLE("unbreakable", "Нерушимый", 1, "helmet,chestplate,leggings,boots", "25% шанс не потратить прочность"),
        LAVA_LOVER("lava_lover", "Любитель лавы", 1, "helmet,chestplate,leggings,boots", "Огнестойкость при ношении"),
        NIGHT_VISION("night_vision", "Ночное зрение", 1, "helmet", "Постоянное ночное зрение"),
        HASTE("haste", "Спешка", 2, "pickaxe,shovel,axe", "Ускоряет копание в руке"),
        SPEED("speed", "Скоростной", 3, "boots", "Ускоряет передвижение"),
        AUTO_PLANTER("auto_planter", "Авто-посадчик", 1, "hoe", "Пересаживает созревшие культуры"),
        EXPERIENCED("experienced", "Опытный", 3, "pickaxe", "Увеличивает опыт с блоков"),
        MOB_EXP("mob_exp", "Опытный мобства", 1, "sword", "Удваивает опыт с мобов"),
        PATRON("patron", "Покровитель", 1, "sword", "Шанс наложить отравление"),
        WITHER("wither", "Иссушитель", 1, "sword", "Шанс наложить иссушение"),
        STEEL_FRAME("steel_frame", "Стальной каркас", 3, "leggings", "Снижает урон от снарядов"),
        SLIPPERY_STEP("slippery_step", "Скользкий шаг", 2, "leggings", "Шанс снять негативные эффекты"),
        SAND_WALKER("sand_walker", "Песочный ход", 1, "boots", "Сбрасывает обморожение в снегу"),
        ANTI_FREEZE("anti_freeze", "Анти-заморозка", 1, "boots", "Убирает эффект заморозки"),
        SHOCK_ABSORBER("shock_absorber", "Амортизатор", 3, "chestplate", "Снижает урон от взрывов"),
        THERMOREGULATOR("thermoregulator", "Терморегулятор", 1, "chestplate", "Гасит огонь и режет урон от лавы"),
        DOUBLE_SHEAR("double_shear", "Двойной стригун", 2, "shears", "Шанс x2 дропа, на шифте без траты"),
        LUMBERJACK("lumberjack", "Дровосек", 3, "axe", "Рубит ствол без листвы");

        public final String id;
        public final String displayName;
        public final int maxLevel;
        public final String allowedTypes;
        public final String description;

        CustomEnchant(String id, String displayName, int maxLevel, String allowedTypes, String description) {
            this.id = id;
            this.displayName = displayName;
            this.maxLevel = maxLevel;
            this.allowedTypes = allowedTypes;
            this.description = description;
        }

        public static CustomEnchant byId(String id) {
            for (CustomEnchant ce : values()) {
                if (ce.id.equalsIgnoreCase(id)) return ce;
            }
            return null;
        }

        public boolean canApply(Material mat) {
            if (mat == Material.SHEARS && allowedTypes.contains("shears")) return true;
            String name = mat.name().toLowerCase();
            for (String type : allowedTypes.split(",")) {
                if (name.endsWith("_" + type)) return true;
            }
            return false;
        }

        public String getTargetsLabel() {
            List<String> labels = new ArrayList<>();
            for (String type : allowedTypes.split(",")) {
                String label = switch (type) {
                    case "pickaxe" -> "Кирка";
                    case "shovel" -> "Лопата";
                    case "axe" -> "Топор";
                    case "hoe" -> "Мотыга";
                    case "sword" -> "Меч";
                    case "shears" -> "Ножницы";
                    case "helmet" -> "Шлем";
                    case "chestplate" -> "Нагрудник";
                    case "leggings" -> "Штаны";
                    case "boots" -> "Ботинки";
                    default -> type;
                };
                if (!labels.contains(label)) labels.add(label);
            }
            return String.join(", ", labels);
        }
    }

    private final Map<UUID, Set<Material>> playerFilters = new HashMap<>();
    private final Map<Material, Material> smeltCache = new HashMap<>();
    private final Set<Location> breakingBlocks = new HashSet<>();
    private final Random random = new Random();

    @Override
    public void onEnable() {
        loadSmeltRecipes();
        Bukkit.getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("magmaenchant")).setExecutor(this);
        Objects.requireNonNull(getCommand("magmaenchant")).setTabCompleter(this);
        Objects.requireNonNull(getCommand("setfilter")).setExecutor(this);
        Objects.requireNonNull(getCommand("setfilter")).setTabCompleter(this);

        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    applyPassiveEffects(p);
                }
            }
        }.runTaskTimer(this, 20L, 40L);
    }

    private void loadSmeltRecipes() {
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe recipe = it.next();
            if (recipe instanceof FurnaceRecipe fr) {
                Material input = fr.getInputChoice().getItemStack().getType();
                Material result = fr.getResult().getType();
                if (input != Material.AIR && result != Material.AIR) {
                    smeltCache.put(input, result);
                }
            }
        }
        smeltCache.put(Material.RAW_IRON, Material.IRON_INGOT);
        smeltCache.put(Material.RAW_GOLD, Material.GOLD_INGOT);
        smeltCache.put(Material.RAW_COPPER, Material.COPPER_INGOT);
        smeltCache.put(Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP);
        smeltCache.put(Material.COBBLESTONE, Material.STONE);
        smeltCache.put(Material.SAND, Material.GLASS);
        smeltCache.put(Material.RED_SAND, Material.GLASS);
    }

    private void applyPassiveEffects(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        int hasteLvl = getEnchantLevel(hand, CustomEnchant.HASTE);
        if (hasteLvl > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 80, hasteLvl - 1, true, false));
        }

        boolean hasLavaLover = false;
        for (ItemStack armor : p.getInventory().getArmorContents()) {
            if (getEnchantLevel(armor, CustomEnchant.LAVA_LOVER) > 0) {
                hasLavaLover = true;
            }
        }
        if (hasLavaLover) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 80, 0, true, false));
        }

        ItemStack helmet = p.getInventory().getHelmet();
        if (getEnchantLevel(helmet, CustomEnchant.NIGHT_VISION) > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false));
        }

        ItemStack boots = p.getInventory().getBoots();
        int speedLvl = getEnchantLevel(boots, CustomEnchant.SPEED);
        if (speedLvl > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, speedLvl - 1, true, false));
        }

        if (getEnchantLevel(boots, CustomEnchant.ANTI_FREEZE) > 0 && p.getFreezeTicks() > 0) {
            p.setFreezeTicks(0);
        }

        ItemStack chest = p.getInventory().getChestplate();
        if (getEnchantLevel(chest, CustomEnchant.THERMOREGULATOR) > 0 && p.getFireTicks() > 0) {
            p.setFireTicks(0);
        }
    }
        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Player p = event.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (tool.getType() == Material.AIR) return;

        if (getEnchantLevel(tool, CustomEnchant.WARNER) > 0 && isAlmostBroken(tool)) {
            event.setCancelled(true);
            p.sendMessage(Component.text("Мало прочности!"));
            return;
        }

        if (getEnchantLevel(tool, CustomEnchant.AUTO_PLANTER) > 0 && block.getBlockData() instanceof Ageable ageable) {
            if (ageable.getAge() < ageable.getMaximumAge()) {
                event.setCancelled(true);
                return;
            }
            Material cropType = block.getType();
            Bukkit.getScheduler().runTaskLater(this, () -> {
                if (block.getType() == Material.AIR) {
                    block.setType(cropType);
                }
            }, 2L);
        }

        int lumberLvl = getEnchantLevel(tool, CustomEnchant.LUMBERJACK);
        if (lumberLvl > 0 && Tag.LOGS.isTagged(block.getType()) && !breakingBlocks.contains(block.getLocation())) {
            List<Block> logs = collectTreeLogs(block);
            double ratio = lumberLvl == 1 ? 0.30 : (lumberLvl == 2 ? 0.70 : 1.0);
            int count = Math.max(1, (int) Math.ceil(logs.size() * ratio));
            for (int i = 0; i < count && i < logs.size(); i++) {
                Block log = logs.get(i);
                if (log.equals(block)) continue;
                breakingBlocks.add(log.getLocation());
                p.breakBlock(log);
                breakingBlocks.remove(log.getLocation());
            }
        }

        int trenchLvl = getEnchantLevel(tool, CustomEnchant.TRENCH);
        if (trenchLvl > 0 && !breakingBlocks.contains(block.getLocation())) {
            List<Block> blocksToBreak = getTrenchBlocks(block, p, trenchLvl);
            for (Block b : blocksToBreak) {
                if (b.equals(block)) continue;
                if (b.getType() == Material.BEDROCK || b.getType().isAir() || b.isLiquid()) continue;
                breakingBlocks.add(b.getLocation());
                p.breakBlock(b);
                breakingBlocks.remove(b.getLocation());
            }
        }

        int expLvl = getEnchantLevel(tool, CustomEnchant.EXPERIENCED);
        if (expLvl > 0 && event.getExpToDrop() > 0) {
            double mult = 1.0 + (0.1 + expLvl * 0.1);
            event.setExpToDrop((int) Math.ceil(event.getExpToDrop() * mult));
        }

        boolean hasMagnet = getEnchantLevel(tool, CustomEnchant.MAGNET) > 0 && block.isPreferredTool(tool);
        boolean hasSmelter = getEnchantLevel(tool, CustomEnchant.SMELTER) > 0;
        boolean hasFilter = getEnchantLevel(tool, CustomEnchant.FILTER) > 0;
        int dropMultLvl = getEnchantLevel(tool, CustomEnchant.DROP_MULT);
        int shearLvl = getEnchantLevel(tool, CustomEnchant.DOUBLE_SHEAR);

        if (hasMagnet || hasSmelter || hasFilter || dropMultLvl > 0 || shearLvl > 0) {
            Collection<ItemStack> drops = block.getDrops(tool, p);
            event.setDropItems(false);

            Set<Material> filtered = playerFilters.getOrDefault(p.getUniqueId(), Collections.emptySet());
            int multChance = dropMultLvl == 1 ? 20 : (dropMultLvl == 2 ? 50 : (dropMultLvl == 3 ? 75 : 0));
            int shearChance = shearLvl == 1 ? 35 : (shearLvl == 2 ? 70 : 0);

            for (ItemStack drop : drops) {
                ItemStack processed = drop.clone();

                if (hasSmelter && smeltCache.containsKey(processed.getType())) {
                    processed.setType(smeltCache.get(processed.getType()));
                }

                if (multChance > 0 && block.getBlockData() instanceof Ageable && random.nextInt(100) < multChance) {
                    processed.setAmount(processed.getAmount() * 2);
                }

                if (shearChance > 0 && tool.getType() == Material.SHEARS
                        && (Tag.LEAVES.isTagged(block.getType()) || block.getType() == Material.COBWEB)
                        && random.nextInt(100) < shearChance) {
                    processed.setAmount(processed.getAmount() * 2);
                }

                if (hasFilter && filtered.contains(processed.getType())) {
                    continue;
                }

                if (hasMagnet) {
                    HashMap<Integer, ItemStack> left = p.getInventory().addItem(processed);
                    for (ItemStack item : left.values()) {
                        block.getWorld().dropItemNaturally(block.getLocation(), item);
                    }
                } else {
                    block.getWorld().dropItemNaturally(block.getLocation(), processed);
                }
            }
        }
    }

    private List<Block> collectTreeLogs(Block start) {
        List<Block> result = new ArrayList<>();
        Set<Location> visited = new HashSet<>();
        Queue<Block> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start.getLocation());

        while (!queue.isEmpty() && result.size() < 256) {
            Block current = queue.poll();
            result.add(current);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Block next = current.getRelative(dx, dy, dz);
                        if (!visited.contains(next.getLocation()) && Tag.LOGS.isTagged(next.getType())) {
                            visited.add(next.getLocation());
                            queue.add(next);
                        }
                    }
                }
            }
        }
        result.sort(Comparator.comparingInt(Block::getY));
        return result;
    }

    private List<Block> getTrenchBlocks(Block center, Player p, int level) {
        List<Block> list = new ArrayList<>();
        BlockFace facing = p.getFacing();
        float pitch = p.getLocation().getPitch();

        int depth = (level >= 2) ? 2 : 1;
        for (int d = 0; d < depth; d++) {
            Block stepCenter = center;
            if (pitch > 45) stepCenter = center.getRelative(0, -d, 0);
            else if (pitch < -45) stepCenter = center.getRelative(0, d, 0);
            else stepCenter = center.getRelative(facing, d);

            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (Math.abs(pitch) > 45) {
                        list.add(stepCenter.getRelative(a, 0, b));
                    } else if (facing == BlockFace.NORTH || facing == BlockFace.SOUTH) {
                        list.add(stepCenter.getRelative(a, b, 0));
                    } else {
                        list.add(stepCenter.getRelative(0, b, a));
                    }
                }
            }
        }
        return list;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockX() == event.getTo().getBlockX() &&
            event.getFrom().getBlockY() == event.getTo().getBlockY() &&
            event.getFrom().getBlockZ() == event.getTo().getBlockZ()) return;

        Player p = event.getPlayer();
        ItemStack boots = p.getInventory().getBoots();

        if (getEnchantLevel(boots, CustomEnchant.SAND_WALKER) > 0) {
            Block standing = p.getLocation().getBlock();
            if (standing.getType() == Material.POWDER_SNOW) {
                p.setFreezeTicks(0);
            }
        }

        if (getEnchantLevel(boots, CustomEnchant.LAVA_WALKER) <= 0) return;

        Block center = p.getLocation().getBlock().getRelative(BlockFace.DOWN);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                Block b = center.getRelative(x, 0, z);
                if (b.getType() == Material.LAVA && b.getBlockData().getAsString().contains("level=0")) {
                    b.setType(Material.OBSIDIAN);
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim) {
            ItemStack leggings = victim.getInventory().getLeggings();
            int steelLvl = getEnchantLevel(leggings, CustomEnchant.STEEL_FRAME);
            if (steelLvl > 0 && (event.getCause() == EntityDamageEvent.DamageCause.PROJECTILE)) {
                event.setDamage(event.getDamage() * (1.0 - 0.10 * steelLvl));
            }

            int slipLvl = getEnchantLevel(leggings, CustomEnchant.SLIPPERY_STEP);
            if (slipLvl > 0 && random.nextInt(100) < (slipLvl * 15)) {
                victim.removePotionEffect(PotionEffectType.POISON);
                victim.removePotionEffect(PotionEffectType.WITHER);
                victim.removePotionEffect(PotionEffectType.SLOWNESS);
            }
        }

        if (!(event.getDamager() instanceof Player p)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;

        ItemStack sword = p.getInventory().getItemInMainHand();
        if (getEnchantLevel(sword, CustomEnchant.PATRON) > 0 && random.nextInt(100) < 2) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 40, 0));
        }
        if (getEnchantLevel(sword, CustomEnchant.WITHER) > 0 && random.nextInt(100) < 2) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 40, 0));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGeneralDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        EntityDamageEvent.DamageCause cause = event.getCause();

        if (cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) {
            int shockLvl = getEnchantLevel(p.getInventory().getChestplate(), CustomEnchant.SHOCK_ABSORBER);
            if (shockLvl > 0) {
                event.setDamage(event.getDamage() * (1.0 - 0.12 * shockLvl));
            }
        }

        if (cause == EntityDamageEvent.DamageCause.LAVA || cause == EntityDamageEvent.DamageCause.FIRE) {
            if (getEnchantLevel(p.getInventory().getChestplate(), CustomEnchant.THERMOREGULATOR) > 0) {
                event.setDamage(event.getDamage() * 0.5);
            }
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;

        ItemStack sword = killer.getInventory().getItemInMainHand();
        if (getEnchantLevel(sword, CustomEnchant.MOB_EXP) > 0) {
            event.setDroppedExp(event.getDroppedExp() * 2);
        }

        boolean hasMobMagnet = getEnchantLevel(sword, CustomEnchant.MOB_MAGNET) > 0;
        boolean hasFilter = getEnchantLevel(sword, CustomEnchant.FILTER) > 0;

        if (hasMobMagnet || hasFilter) {
            Set<Material> filtered = playerFilters.getOrDefault(killer.getUniqueId(), Collections.emptySet());
            Iterator<ItemStack> it = event.getDrops().iterator();
            while (it.hasNext()) {
                ItemStack drop = it.next();
                if (hasFilter && filtered.contains(drop.getType())) {
                    it.remove();
                    continue;
                }
                if (hasMobMagnet) {
                    HashMap<Integer, ItemStack> left = killer.getInventory().addItem(drop);
                    if (left.isEmpty()) {
                        it.remove();
                    } else {
                        drop.setAmount(left.values().iterator().next().getAmount());
                    }
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        ItemStack item = event.getItem();
        Player p = event.getPlayer();

        if (item.getType() == Material.SHEARS && getEnchantLevel(item, CustomEnchant.DOUBLE_SHEAR) > 0 && p.isSneaking()) {
            event.setCancelled(true);
            return;
        }

        if (getEnchantLevel(item, CustomEnchant.UNBREAKABLE) > 0 && random.nextInt(100) < 25) {
            event.setCancelled(true);
            return;
        }

        if (getEnchantLevel(item, CustomEnchant.WARNER) > 0 && item.getItemMeta() instanceof Damageable dmg) {
            int max = item.getType().getMaxDurability();
            int remaining = max - (dmg.getDamage() + event.getDamage());
            if (remaining <= 3) {
                p.sendMessage(Component.text("Мало прочности!"));
            }
        }
    }

    private boolean isAlmostBroken(ItemStack item) {
        if (item.getItemMeta() instanceof Damageable dmg) {
            return (item.getType().getMaxDurability() - dmg.getDamage()) <= 3;
        }
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEnchantItem(EnchantItemEvent event) {
        if (event.getExpLevelCost() < 20 || random.nextInt(100) >= 15) return;

        ItemStack item = event.getItem();
        List<CustomEnchant> pool = new ArrayList<>();
        for (CustomEnchant ce : CustomEnchant.values()) {
            if (item.getType() == Material.BOOK || ce.canApply(item.getType())) {
                pool.add(ce);
            }
        }
        if (pool.isEmpty()) return;

        CustomEnchant chosen = pool.get(random.nextInt(pool.size()));
        int lvl = (chosen.maxLevel > 1 && event.getExpLevelCost() >= 30 && random.nextBoolean()) ? 2 : 1;

        if (item.getType() == Material.BOOK) {
            ItemStack customBook = createEnchantedBook(chosen, lvl);
            event.getEnchanter().getInventory().addItem(customBook);
            event.getEnchanter().sendMessage(Component.text("Вы получили книгу: " + chosen.displayName));
        } else {
            addCustomEnchant(item, chosen, lvl);
        }
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        ItemStack first = event.getInventory().getItem(0);
        ItemStack second = event.getInventory().getItem(1);
        if (first == null || second == null) return;

        Map<CustomEnchant, Integer> secondEnchants = getAllEnchants(second);
        if (secondEnchants.isEmpty()) return;

        ItemStack result = event.getResult() != null ? event.getResult().clone() : first.clone();
        boolean changed = false;

        for (Map.Entry<CustomEnchant, Integer> entry : secondEnchants.entrySet()) {
            CustomEnchant ce = entry.getKey();
            int lvl2 = entry.getValue();

            if (result.getType() == Material.ENCHANTED_BOOK || ce.canApply(result.getType())) {
                int lvl1 = getEnchantLevel(result, ce);
                int newLvl = (lvl1 == lvl2 && lvl1 < ce.maxLevel) ? lvl1 + 1 : Math.max(lvl1, lvl2);
                if (newLvl > lvl1) {
                    addCustomEnchant(result, ce, newLvl);
                    changed = true;
                }
            }
        }

        if (changed) {
            ItemMeta meta = result.getItemMeta();
            if (meta != null) {
                updateLore(meta, result.getType());
                result.setItemMeta(meta);
            }
            event.setResult(result);
            event.getInventory().setRepairCost(5);
        }
    }
        public NamespacedKey getKey(CustomEnchant ce) {
        return new NamespacedKey(this, ce.id);
    }

    public int getEnchantLevel(ItemStack item, CustomEnchant ce) {
        if (item == null || !item.hasItemMeta()) return 0;
        return item.getItemMeta().getPersistentDataContainer().getOrDefault(getKey(ce), PersistentDataType.INTEGER, 0);
    }

    public boolean hasAnyCustomEnchant(ItemStack item) {
        return !getAllEnchants(item).isEmpty();
    }

    public Map<CustomEnchant, Integer> getAllEnchants(ItemStack item) {
        Map<CustomEnchant, Integer> map = new LinkedHashMap<>();
        if (item == null || !item.hasItemMeta()) return map;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        for (CustomEnchant ce : CustomEnchant.values()) {
            int lvl = pdc.getOrDefault(getKey(ce), PersistentDataType.INTEGER, 0);
            if (lvl > 0) map.put(ce, lvl);
        }
        return map;
    }

    public void addCustomEnchant(ItemStack item, CustomEnchant ce, int level) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        meta.getPersistentDataContainer().set(getKey(ce), PersistentDataType.INTEGER, level);
        updateLore(meta, item.getType());
        item.setItemMeta(meta);
    }

    public void removeCustomEnchant(ItemStack item, CustomEnchant ce) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().remove(getKey(ce));
        updateLore(meta, item.getType());
        item.setItemMeta(meta);
    }

    public ItemStack clearCustomEnchants(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return item;
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        for (CustomEnchant ce : CustomEnchant.values()) {
            pdc.remove(getKey(ce));
        }
        meta.lore(null);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createEnchantedBook(CustomEnchant ce, int level) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = book.getItemMeta();
        String roman = ce.maxLevel == 1 ? "" : " " + toRoman(level);
        meta.displayName(Component.text("Книга зачарования: " + ce.displayName + roman, NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(getKey(ce), PersistentDataType.INTEGER, level);
        updateLore(meta, Material.ENCHANTED_BOOK);
        book.setItemMeta(meta);
        return book;
    }

    private void updateLore(ItemMeta meta, Material type) {
        boolean isBook = (type == Material.ENCHANTED_BOOK);
        List<Component> lore = new ArrayList<>();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        for (CustomEnchant ce : CustomEnchant.values()) {
            Integer lvl = pdc.get(getKey(ce), PersistentDataType.INTEGER);
            if (lvl != null && lvl > 0) {
                int clamped = Math.min(lvl, ce.maxLevel);
                String roman = ce.maxLevel == 1 ? "" : " " + toRoman(clamped);
                lore.add(Component.text(ce.displayName + roman, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));

                if (isBook) {
                    lore.add(Component.text("  " + getHintForLevel(ce, clamped), NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false));
                    lore.add(Component.text("  Предметы: " + ce.getTargetsLabel(), NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
        }

        meta.lore(lore.isEmpty() ? null : lore);
    }

    private String getHintForLevel(CustomEnchant ce, int lvl) {
        if (ce == CustomEnchant.LUMBERJACK) {
            int pct = lvl == 1 ? 30 : (lvl == 2 ? 70 : 100);
            return "Ломает " + pct + "% ствола, листву не трогает";
        }
        if (ce == CustomEnchant.TRENCH) {
            return lvl == 1 ? "Область 3x3x1" : "Область 3x3x2";
        }
        if (ce == CustomEnchant.STEEL_FRAME) {
            return "-" + (lvl * 10) + "% урона от снарядов";
        }
        if (ce == CustomEnchant.SHOCK_ABSORBER) {
            return "-" + (lvl * 12) + "% урона от взрывов";
        }
        if (ce == CustomEnchant.SLIPPERY_STEP) {
            return lvl * 15 + "% шанс снять эффекты";
        }
        if (ce == CustomEnchant.DROP_MULT) {
            int pct = lvl == 1 ? 20 : (lvl == 2 ? 50 : 75);
            return pct + "% шанс x2 урожая";
        }
        if (ce == CustomEnchant.DOUBLE_SHEAR) {
            int pct = lvl == 1 ? 35 : 70;
            return pct + "% шанс x2, на шифте без износа";
        }
        return ce.description;
    }

    private String toRoman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> String.valueOf(level);
        };
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("setfilter")) {
            if (!(sender instanceof Player p)) return true;
            if (args.length == 0) {
                p.sendMessage(Component.text("Использование: /setfilter <предмет | clear | list>"));
                return true;
            }
            Set<Material> set = playerFilters.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
            if (args[0].equalsIgnoreCase("clear")) {
                set.clear();
                p.sendMessage(Component.text("Фильтр ресурсов очищен."));
                return true;
            }
            if (args[0].equalsIgnoreCase("list")) {
                p.sendMessage(Component.text("В фильтре: " + set));
                return true;
            }
            Material mat = Material.matchMaterial(args[0].toUpperCase());
            if (mat == null) {
                p.sendMessage(Component.text("Неизвестный предмет!"));
                return true;
            }
            if (set.contains(mat)) {
                set.remove(mat);
                p.sendMessage(Component.text("Предмет " + mat.name() + " убран из фильтра."));
            } else {
                set.add(mat);
                p.sendMessage(Component.text("Предмет " + mat.name() + " добавлен в фильтр."));
            }
            return true;
        }

        if (command.getName().equalsIgnoreCase("magmaenchant")) {
            if (args.length < 3 || !args[0].equalsIgnoreCase("give")) {
                sender.sendMessage(Component.text("Использование: /magmaenchant give <игрок> <чар> [уровень]"));
                return true;
            }
            Player target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage(Component.text("Игрок не в сети."));
                return true;
            }
            CustomEnchant ce = CustomEnchant.byId(args[2]);
            if (ce == null) {
                sender.sendMessage(Component.text("Неверное название зачарования."));
                return true;
            }
            int lvl = 1;
            if (args.length >= 4) {
                try {
                    lvl = Math.min(ce.maxLevel, Math.max(1, Integer.parseInt(args[3])));
                } catch (NumberFormatException ignored) {}
            }
            target.getInventory().addItem(createEnchantedBook(ce, lvl));
            sender.sendMessage(Component.text("Книга " + ce.displayName + " выдана игроку " + target.getName()));
            return true;
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("magmaenchant")) {
            if (args.length == 1) return List.of("give");
            if (args.length == 2) return null;
            if (args.length == 3) {
                List<String> ids = new ArrayList<>();
                for (CustomEnchant ce : CustomEnchant.values()) ids.add(ce.id);
                return ids;
            }
            if (args.length == 4) return List.of("1", "2", "3");
        }
        if (command.getName().equalsIgnoreCase("setfilter") && args.length == 1) {
            List<String> suggestions = new ArrayList<>(List.of("clear", "list"));
            String prefix = args[0].toUpperCase();
            for (Material m : Material.values()) {
                if (m.isItem() && m.name().startsWith(prefix)) {
                    suggestions.add(m.name().toLowerCase());
                }
            }
            return suggestions;
        }
        return Collections.emptyList();
    }
}
