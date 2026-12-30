package net.voxelyn.entitymodels.anim;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.ParrotRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.illager.SpellcasterIllager;
import org.jspecify.annotations.Nullable;

/**
 * One entity as it is drawn in one frame: where a formula's {@code limb_speed}, {@code is_sitting} and so on come
 * from. Which entity counts as aggressive or sitting follows Entity Model Features.
 */
public final class Live {
    /** Times are kept under this so that they stay exact; it divides evenly by most animation lengths. */
    private static final int WRAP = 27720;
    /** The least time a frame can take: packs divide by it. */
    private static final float NO_TIME = 1e-9f;

    private final @Nullable Entity entity;
    private final float partial;
    /** What each model worked out for this frame. A model is posed again as it is drawn and must come out the same. */
    final Map<Rig, float[]> done = new IdentityHashMap<>(4);
    Memory memory;
    /** How the model itself was posed, for its armour. */
    @Nullable Limbs limbs;
    /** Puts the entity's state back once everything it holds has been placed. */
    @Nullable Runnable after;
    Object state;
    private float frameTime = Float.NaN;
    private int rule;

    Live(@Nullable Entity entity, float partial) {
        this.entity = entity;
        this.partial = partial;
    }

    /** Before a model's formulas run. */
    void start(Rig rig, Object drawn) {
        state = drawn;
        memory = entity != null ? Memory.of(entity.getUUID()) : rig.shared;
        if (Float.isNaN(frameTime)) {
            double now = age();
            double passed = (now - memory.lastAge) / 20;
            frameTime = passed > 0 ? (float) Math.min(passed, 0.5) : NO_TIME;
            memory.lastAge = now;
        }
        if (rig.rules != null && entity != null) {
            if (memory.ruleTick != entity.tickCount) {
                memory.ruleTick = entity.tickCount;
                memory.rule = rig.rules.match(entity);
            }
        }
        rule = memory.rule;
    }

    private @Nullable LivingEntityRenderState livingState() {
        return state instanceof LivingEntityRenderState living ? living : null;
    }

    private @Nullable LivingEntity living() {
        return entity instanceof LivingEntity living ? living : null;
    }

    private double age() {
        return entity != null ? entity.tickCount + partial : state instanceof EntityRenderState s ? s.ageInTicks : 0;
    }

    private boolean aggressive() {
        return switch (entity) {
            case null -> false;
            case Enderman enderman -> enderman.isCreepy();
            case Blaze blaze -> blaze.isOnFire();
            case Guardian guardian -> guardian.hasActiveAttackTarget();
            case SpellcasterIllager caster -> caster.isCastingSpell() || caster.isAggressive();
            case Vex vex -> vex.isCharging();
            case Mob mob -> mob.isAggressive();
            default -> false;
        };
    }

    private boolean sitting() {
        return switch (entity) {
            case null -> false;
            case TamableAnimal pet -> pet.isInSittingPose();
            case Fox fox -> fox.isSitting();
            case Panda panda -> panda.isSitting();
            case Camel camel -> camel.isCamelSitting();
            default -> false;
        };
    }

    private interface Bool {
        boolean of(Live live);
    }

    private static Formula.Num when(Bool value) {
        return live -> value.of(live) ? 1 : 0;
    }

    private interface OfLiving {
        float of(LivingEntity entity, float partial);
    }

    private static Formula.Num living(OfLiving value) {
        return live -> {
            LivingEntity living = live.living();
            return living == null ? 0 : value.of(living, live.partial);
        };
    }

    private static Formula.Num entity(OfEntity value) {
        return live -> live.entity == null ? 0 : value.of(live.entity, live.partial);
    }

    private interface OfEntity {
        float of(Entity entity, float partial);
    }

    private static Formula.Num player(OfEntity value) {
        return live -> {
            Entity player = Minecraft.getInstance().player;
            return player == null ? 0 : value.of(player, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
        };
    }

    private interface OfState {
        float of(LivingEntityRenderState state);
    }

    private static Formula.Num state(OfState value) {
        return live -> {
            LivingEntityRenderState state = live.livingState();
            return state == null ? 0 : value.of(state);
        };
    }

    private static Formula.Num is(OfEntityBool value) {
        return live -> live.entity != null && value.of(live.entity) ? 1 : 0;
    }

    private interface OfEntityBool {
        boolean of(Entity entity);
    }

    /** What a name stands for, or null for one there is no value for. */
    static Formula.@Nullable Num value(String name) {
        return switch (name) {
            case "limb_swing" -> state(s -> s.walkAnimationPos);
            case "limb_speed" -> state(s -> Math.min(1, s.walkAnimationSpeed));
            case "head_yaw" -> state(s -> s.yRot);
            case "head_pitch" -> state(s -> s.xRot);
            case "rot_x" -> entity((e, p) -> Mth.lerp(p, e.xRotO, e.getXRot()) * Mth.DEG_TO_RAD);
            case "rot_y" -> live -> {
                LivingEntityRenderState s = live.livingState();
                return s != null ? s.bodyRot * Mth.DEG_TO_RAD
                        : live.entity != null ? live.entity.getYRot(live.partial) * Mth.DEG_TO_RAD : 0;
            };
            case "age" -> live -> live.entity != null ? live.entity.tickCount % WRAP + live.partial : (float) (live.age() % WRAP);
            case "time" -> live -> live.entity != null ? live.entity.level().getGameTime() % WRAP + live.partial : (float) (live.age() % WRAP);
            case "day_time" -> live -> live.entity != null ? live.entity.level().getOverworldClockTime() % 24000 + live.partial : 0;
            case "day_count" -> live -> live.entity != null ? live.entity.level().getOverworldClockTime() / 24000 : 0;
            case "frame_time" -> live -> live.frameTime;
            case "frame_counter" -> live -> Animator.frame % WRAP;
            case "pos_x" -> entity((e, p) -> (float) Mth.lerp(p, e.xo, e.getX()));
            case "pos_y" -> entity((e, p) -> (float) Mth.lerp(p, e.yo, e.getY()));
            case "pos_z" -> entity((e, p) -> (float) Mth.lerp(p, e.zo, e.getZ()));
            case "player_pos_x" -> player((e, p) -> (float) Mth.lerp(p, e.xo, e.getX()));
            case "player_pos_y" -> player((e, p) -> (float) Mth.lerp(p, e.yo, e.getY()));
            case "player_pos_z" -> player((e, p) -> (float) Mth.lerp(p, e.zo, e.getZ()));
            case "player_rot_x" -> player((e, p) -> e.getViewXRot(p) * Mth.DEG_TO_RAD);
            case "player_rot_y" -> player((e, p) -> e.getViewYRot(p) * Mth.DEG_TO_RAD);
            case "distance" -> live -> live.entity == null || Minecraft.getInstance().player == null ? 0
                    : live.entity.distanceTo(Minecraft.getInstance().player);
            case "swing_progress" -> living(LivingEntity::getSwingAnimation);
            case "hurt_time" -> living((e, p) -> e.hurtTime > 0 ? e.hurtTime - p : 0);
            case "death_time" -> living((e, p) -> e.deathTime > 0 ? e.deathTime + p : 0);
            case "health" -> living((e, p) -> e.getHealth());
            case "max_health" -> living((e, p) -> e.getMaxHealth());
            case "id" -> entity((e, p) -> (int) (e.getUUID().getLeastSignificantBits() & 0x7FFFFFFF) % WRAP);
            case "rule_index" -> live -> live.rule;
            case "dimension" -> entity((e, p) -> switch (e.level().dimension().identifier().getPath()) {
                case "the_nether" -> -1;
                case "the_end" -> 1;
                default -> 0;
            });
            case "is_child" -> state(s -> s.isBaby ? 1 : 0);
            case "is_riding" -> is(Entity::isPassenger);
            case "is_ridden" -> is(Entity::isVehicle);
            case "is_in_water" -> is(Entity::isInWater);
            case "is_in_lava" -> is(Entity::isInLava);
            case "is_wet" -> is(Entity::isInWaterOrRain);
            case "is_on_ground" -> is(Entity::onGround);
            case "is_burning" -> is(Entity::isOnFire);
            case "is_alive" -> is(Entity::isAlive);
            case "is_glowing" -> is(Entity::isCurrentlyGlowing);
            case "is_invisible" -> is(Entity::isInvisible);
            case "is_sneaking" -> is(Entity::isCrouching);
            case "is_sprinting" -> is(Entity::isSprinting);
            case "is_swimming" -> is(Entity::isSwimming);
            case "is_hurt" -> living((e, p) -> e.hurtTime > 0 ? 1 : 0);
            case "is_climbing" -> living((e, p) -> e.onClimbable() ? 1 : 0);
            case "is_blocking" -> living((e, p) -> e.isBlocking() ? 1 : 0);
            case "is_gliding" -> living((e, p) -> e.isFallFlying() ? 1 : 0);
            case "is_using_item" -> living((e, p) -> e.isUsingItem() ? 1 : 0);
            case "is_tamed" -> is(e -> e instanceof TamableAnimal pet && pet.isTame());
            case "is_aggressive" -> when(Live::aggressive);
            case "is_sitting" -> when(Live::sitting);
            // The game draws the parrot on a player's shoulder with no parrot behind it.
            case "is_on_shoulder" -> live -> live.entity == null && live.state instanceof ParrotRenderState ? 1 : 0;
            case "is_paused" -> live -> Minecraft.getInstance().isPaused() ? 1 : 0;
            default -> null;
        };
    }
}
