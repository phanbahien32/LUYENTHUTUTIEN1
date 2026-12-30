package vn.luyenthu;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

public final class PetLogic {
    /** Bật tạm khi chính mod giao mục tiêu cho linh thú. */
    public static boolean allowTarget = false;

    private static final String[] REALMS = {"Luyện Khí", "Trúc Cơ", "Kim Đan", "Nguyên Anh", "Hóa Thần"};
    private static final Formatting[] COLORS = {Formatting.WHITE, Formatting.GREEN, Formatting.GOLD,
            Formatting.LIGHT_PURPLE, Formatting.RED};
    private static final String[] MODES = {"Theo chủ", "Tọa thiền", "Tự do"};

    public static boolean isPet(Entity e) { return e.hasAttached(LuyenThu.PET); }

    public static ActionResult use(PlayerEntity player, World world, Hand hand, Entity entity, EntityHitResult hit) {
        if (player.isSpectator()) return ActionResult.PASS;
        if (entity instanceof EnderDragonPart part) entity = part.owner;
        if (!(entity instanceof MobEntity mob)) return ActionResult.PASS;

        ItemStack stack = player.getStackInHand(hand);
        Item item = stack.getItem();
        double power = item == LuyenThu.PHU_HA ? 1.0 : item == LuyenThu.PHU_TRUNG ? 1.8
                : item == LuyenThu.PHU_THUONG ? 3.0 : 0;
        boolean ours = power > 0 || item == LuyenThu.LINH_DAN || item == LuyenThu.DOT_PHA_DAN
                || item == LuyenThu.LENH_BAI;
        if (!ours) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;

        ServerWorld sw = (ServerWorld) world;
        PetData data = mob.getAttached(LuyenThu.PET);

        if (power > 0) {
            if (data != null) return say(player, "Linh thú này đã có chủ.");
            float ratio = mob.getHealth() / mob.getMaxHealth();
            double chance = power * (1.0 - 0.8 * ratio) * 40.0 / (40.0 + mob.getMaxHealth());
            chance = Math.max(0.02, Math.min(0.95, chance));
            stack.decrementUnlessCreative(1, player);
            if (world.random.nextDouble() < chance) {
                tame(sw, mob, player);
            } else {
                particles(sw, mob, ParticleTypes.SMOKE, 20);
                say(player, "Thu phục thất bại (tỉ lệ " + Math.round(chance * 100) + "%). Đánh cho yếu hơn!");
            }
            return ActionResult.SUCCESS;
        }

        if (data == null || !data.owner().equals(player.getUuid())) return say(player, "Đây không phải linh thú của bạn.");

        if (item == LuyenThu.LENH_BAI) {
            if (player.isSneaking()) {
                return say(player, REALMS[data.realm()] + " tầng " + data.layer() + " | Tu vi "
                        + data.exp() + "/" + data.expNeeded() + " | HP " + (int) mob.getHealth()
                        + "/" + (int) mob.getMaxHealth());
            }
            int mode = (data.mode() + 1) % 3;
            mob.setAttached(LuyenThu.PET, data.withMode(mode));
            mob.setTarget(null);
            mob.getNavigation().stop();
            return say(player, "Chế độ: " + MODES[mode]);
        }
        if (item == LuyenThu.LINH_DAN) {
            stack.decrementUnlessCreative(1, player);
            mob.heal(mob.getMaxHealth() * 0.5f);
            addExp(sw, mob, 25);
            particles(sw, mob, ParticleTypes.HAPPY_VILLAGER, 15);
            return ActionResult.SUCCESS;
        }
        // Đột Phá Đan
        if (data.realm() >= REALMS.length - 1) return say(player, "Đã đạt cảnh giới cao nhất.");
        if (!data.atPeak()) return say(player, "Cần tầng 9 viên mãn mới đột phá được.");
        stack.decrementUnlessCreative(1, player);
        breakthrough(sw, mob, player, data);
        return ActionResult.SUCCESS;
    }

    private static ActionResult say(PlayerEntity player, String msg) {
        player.sendMessage(Text.literal(msg), true);
        return ActionResult.SUCCESS;
    }

    private static void tame(ServerWorld world, MobEntity mob, PlayerEntity player) {
        PetData data = new PetData(player.getUuid(), 0, 0, 1, 0);
        mob.setTarget(null);
        mob.setAttached(LuyenThu.PET, data);
        mob.setPersistent();
        applyStats(mob, data);
        mob.setHealth(mob.getMaxHealth());
        particles(world, mob, ParticleTypes.END_ROD, 60);
        sound(world, mob);
        say(player, "Thu phục thành công!");
    }

    private static void breakthrough(ServerWorld world, MobEntity mob, PlayerEntity player, PetData data) {
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world);
        if (bolt != null) {
            bolt.setCosmetic(true);
            bolt.refreshPositionAfterTeleport(mob.getPos());
            world.spawnEntity(bolt);
        }
        // Độ kiếp: càng khỏe càng dễ qua
        float chance = 0.4f + 0.6f * (mob.getHealth() / mob.getMaxHealth());
        if (world.random.nextFloat() > chance) {
            mob.setHealth(Math.max(1f, mob.getHealth() * 0.3f));
            say(player, "Độ kiếp thất bại! Hãy hồi máu rồi thử lại.");
            return;
        }
        PetData next = new PetData(data.owner(), data.mode(), data.realm() + 1, 1, 0);
        mob.setAttached(LuyenThu.PET, next);
        applyStats(mob, next);
        mob.setHealth(mob.getMaxHealth());
        particles(world, mob, ParticleTypes.ELECTRIC_SPARK, 80);
        sound(world, mob);
        say(player, "Đột phá thành công: " + REALMS[next.realm()] + "!");
    }

    private static void addExp(ServerWorld world, MobEntity mob, int amount) {
        PetData d = mob.getAttached(LuyenThu.PET);
        if (d == null) return;
        int layer = d.layer();
        int exp = d.exp() + amount;
        PetData cur = d;
        while (layer < 9 && exp >= cur.expNeeded()) {
            exp -= cur.expNeeded();
            layer++;
            cur = new PetData(d.owner(), d.mode(), d.realm(), layer, 0);
        }
        PetData next = new PetData(d.owner(), d.mode(), d.realm(), layer, exp);
        if (layer == 9) next = new PetData(d.owner(), d.mode(), d.realm(), 9, Math.min(exp, next.expNeeded()));
        mob.setAttached(LuyenThu.PET, next);
        if (layer != d.layer()) {
            applyStats(mob, next);
            particles(world, mob, ParticleTypes.ENCHANT, 40);
            sound(world, mob);
        }
    }

    private static void applyStats(MobEntity mob, PetData d) {
        int level = d.realm() * 9 + d.layer() - 1;
        modifier(mob, EntityAttributes.GENERIC_MAX_HEALTH, level * 2.0);
        modifier(mob, EntityAttributes.GENERIC_ARMOR, level * 0.4);
        modifier(mob, EntityAttributes.GENERIC_SCALE, d.realm() * 0.08);
        mob.setCustomName(Text.literal("[" + REALMS[d.realm()] + " " + d.layer() + "] ")
                .append(mob.getType().getName()).formatted(COLORS[d.realm()]));
        mob.setCustomNameVisible(true);
    }

    private static void modifier(MobEntity mob, RegistryEntry<EntityAttribute> attribute, double value) {
        EntityAttributeInstance inst = mob.getAttributeInstance(attribute);
        if (inst == null) return;
        inst.removeModifier(LuyenThu.id("tu_vi"));
        inst.addPersistentModifier(new EntityAttributeModifier(LuyenThu.id("tu_vi"), value,
                EntityAttributeModifier.Operation.ADD_VALUE));
    }

    public static void tick(ServerWorld world) {
        if (world.getTime() % 10 != 0) return;
        List<MobEntity> pets = new ArrayList<>();
        for (Entity e : world.iterateEntities()) {
            if (e instanceof MobEntity m && m.isAlive() && isPet(m)) pets.add(m);
        }
        for (MobEntity pet : pets) tickPet(world, pet);
    }

    private static void tickPet(ServerWorld world, MobEntity pet) {
        PetData d = pet.getAttached(LuyenThu.PET);
        if (d.realm() > 0) {
            ParticleEffect aura = d.realm() == 1 ? ParticleTypes.HAPPY_VILLAGER
                    : d.realm() == 2 ? ParticleTypes.WAX_ON
                    : d.realm() == 3 ? ParticleTypes.WITCH : ParticleTypes.SOUL_FIRE_FLAME;
            particles(world, pet, aura, d.realm());
        }
        if (d.mode() == 1) {
            pet.setTarget(null);
            pet.getNavigation().stop();
            if (world.getTime() % 100 == 0) {
                addExp(world, pet, 2);
                pet.heal(1f);
            }
            return;
        }
        if (d.mode() == 2) return;

        PlayerEntity owner = world.getPlayerByUuid(d.owner());
        if (owner == null || owner.isSpectator()) return;

        LivingEntity target = owner.getAttacking();
        if (!canFight(pet, owner, target)) target = owner.getAttacker();
        if (!canFight(pet, owner, target)) target = pet.getAttacker();

        if (canFight(pet, owner, target)) {
            allowTarget = true;
            pet.setTarget(target);
            allowTarget = false;
            pet.getNavigation().startMovingTo(target, 1.3);
            double reach = pet.getWidth() + target.getWidth() + 1.5;
            if (world.getTime() % 20 == 0 && pet.squaredDistanceTo(target) <= reach * reach) {
                float damage = 3f + d.realm() * 5f + d.layer() * 0.5f;
                pet.swingHand(Hand.MAIN_HAND);
                target.damage(world.getDamageSources().mobAttack(pet), damage);
            }
            return;
        }

        pet.setTarget(null);
        double distance = pet.squaredDistanceTo(owner);
        if (distance > 24 * 24 && owner.isOnGround()) {
            pet.requestTeleport(owner.getX(), owner.getY(), owner.getZ());
        } else if (distance > 5 * 5) {
            pet.getNavigation().startMovingTo(owner, 1.2);
        }
    }

    private static boolean canFight(MobEntity pet, PlayerEntity owner, LivingEntity target) {
        if (target == null || !target.isAlive() || target == pet || target == owner) return false;
        PetData other = target.getAttached(LuyenThu.PET);
        if (other != null && other.owner().equals(owner.getUuid())) return false;
        return pet.squaredDistanceTo(target) < 32 * 32;
    }

    /** Chủ và linh thú cùng chủ không làm đau nhau. */
    public static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
        Entity attacker = source.getAttacker();
        if (attacker == null || attacker == victim) return true;
        PetData a = attacker.getAttached(LuyenThu.PET);
        PetData v = victim.getAttached(LuyenThu.PET);
        if (a != null && victim.getUuid().equals(a.owner())) return false;
        if (v != null && attacker.getUuid().equals(v.owner())) return false;
        return a == null || v == null || !a.owner().equals(v.owner());
    }

    public static void afterDeath(LivingEntity victim, DamageSource source) {
        if (source.getAttacker() instanceof MobEntity pet && isPet(pet)
                && pet.getWorld() instanceof ServerWorld world) {
            addExp(world, pet, 5 + (int) (victim.getMaxHealth() / 4));
        }
    }

    private static void particles(ServerWorld world, Entity e, ParticleEffect effect, int count) {
        world.spawnParticles(effect, e.getX(), e.getY() + e.getHeight() / 2, e.getZ(), count,
                e.getWidth() / 2, e.getHeight() / 3, e.getWidth() / 2, 0.02);
    }

    private static void sound(ServerWorld world, Entity e) {
        world.playSound(null, e.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.NEUTRAL, 1f, 1.2f);
    }
}
