package aethereal.module;

import aethereal.annotation.Aliases;
import aethereal.type.AuraRotationMode;
import aethereal.type.AuraTargetType;
import aethereal.model.EntityFilter;
import aethereal.type.EntityCategory;
import aethereal.Lang;
import aethereal.type.Mc;
import aethereal.ui.ModuleTab;
import aethereal.ui.setting.BooleanSetting;
import aethereal.ui.setting.ModeSetting;
import aethereal.ui.setting.MultiSelectSetting;
import aethereal.ui.setting.NumberSetting;
import aethereal.type.SettingUnit;
import aethereal.type.TargetSortMode;
import aethereal.util.TargetSorters;

import aethereal.event.RotationUpdateEvent;
import aethereal.math.Rotation;
import aethereal.math.RotationMath;
import aethereal.math.RotationVector;
import aethereal.config.RotationConfig;
import aethereal.util.RotationManager;
import aethereal.util.HitPointResolver;
import aethereal.util.MathUtil;

import aethereal.type.FuntimeRotationMode;
import aethereal.type.SmoothRotationMode;
import aethereal.type.GrimRotationMode;
import aethereal.type.SlothAcRotationMode;
import aethereal.type.HolyWorldRotationMode;
import aethereal.type.BezierRotationMode;
import aethereal.type.RotationMode;
import aethereal.type.AuraRotationMode;
import aethereal.internal.EventPhaseSwitchMap;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

@Aliases(aliases = {"Aim Assist", "Auto Aim", "Smooth Aim"})
public class AimAssistModule extends Module {
    private final Mc mc;
    private final HitPointResolver hitPointResolver;

    public final ModeSetting<AuraRotationMode> rotationMode;
    public final MultiSelectSetting<AuraTargetType> targetTypes;
    public final MultiSelectSetting<TargetSortMode> sortModes;
    public final NumberSetting maxDistance;
    public final NumberSetting fov;
    public final NumberSetting aimHeight;
    public final NumberSetting jitterStrength;
    public final NumberSetting yawSpeed;
    public final NumberSetting pitchSpeed;
    public final BooleanSetting ignoreWalls;
    public final BooleanSetting ignoreNaked;
    public final BooleanSetting smartMode;

    private LivingEntity target;
    private long lastTickTime;
    private float prevJitterYaw;
    private float prevJitterPitch;

    public AimAssistModule() {
        super(ModuleTab.COMBAT, "Aim Assist");
        this.mc = Mc.INSTANCE;
        this.hitPointResolver = new HitPointResolver();

        this.rotationMode = new ModeSetting(Lang.ATTACKAURA_ROTATION_MODE).values(AuraRotationMode.class);
        this.targetTypes = new MultiSelectSetting(Lang.SELECTTARGETS).values(AuraTargetType.class).select(AuraTargetType.PLAYERS);
        this.sortModes = new MultiSelectSetting(Lang.ATTACKAURA_SORT_TYPE).values(TargetSortMode.class).select(TargetSortMode.BY_FOV);
        this.maxDistance = new NumberSetting(Lang.ATTACKAURA_MAX_DISTANCE).currentValue(4.0f).range(1.0f, 6.0f).step(0.05f).unit(SettingUnit.BLOCKS);
        this.fov = new NumberSetting(Lang.ATTACKAURA_FOV).currentValue(360.0f).range(20.0f, 360.0f).step(1.0f).unit(SettingUnit.DEGREES);
        this.aimHeight = new NumberSetting(Lang.COMBAT_AIMASSIST_AIM_HEIGHT).currentValue(0.6f).range(0.1f, 1.0f).step(0.01f);
        this.jitterStrength = new NumberSetting(Lang.COMBAT_AIMASSIST_JITTER).currentValue(3.0f).range(0.0f, 10.0f).step(0.1f);
        this.yawSpeed = new NumberSetting(Lang.COMBAT_AIMASSIST_YAW_SPEED).currentValue(60.0f).range(0.0f, 250.0f).step(1.0f);
        this.pitchSpeed = new NumberSetting(Lang.COMBAT_AIMASSIST_PITCH_SPEED).currentValue(30.0f).range(0.0f, 250.0f).step(1.0f);
        this.ignoreWalls = new BooleanSetting(Lang.ATTACKAURA_IGNORE_WALLS, Lang.ATTACKAURA_IGNORE_WALLS_DESC);
        this.ignoreNaked = new BooleanSetting(Lang.ATTACKAURA_IGNORE_NAKED);
        this.smartMode = new BooleanSetting(Lang.COMBAT_AIMASSIST_SMART);

        addSettings(rotationMode, targetTypes, sortModes, maxDistance, fov, aimHeight, jitterStrength, yawSpeed, pitchSpeed, ignoreWalls, ignoreNaked, smartMode);

        register(RotationUpdateEvent.class, event -> {
            if (!isState() || !mc.isWorldLoaded()) return;
            if (!event.isPre()) return;
            updateRotation();
        });
    }

    private void updateRotation() {
        ClientPlayerEntity player = mc.getPlayer();
        if (player == null || !player.isAlive()) return;

        target = findTarget(player);
        if (target == null) return;

        float dist = maxDistance.currentValue();
        if (player.isCreative()) {
            dist = (float) Math.max(dist, player.getEntityInteractionRange());
        }

        Vec3d jitterOffset = computeJitter();
        Vec3d targetVec = computeAimPoint(target);
        if (targetVec == null) return;

        Vec3d eyePos = player.getEyePos();
        Vec3d dir = targetVec.subtract(eyePos);
        Rotation targetRotation = RotationMath.INSTANCE.fromVec3d(dir);

        float currentYaw = player.getYaw();
        float currentPitch = player.getPitch();

        float deltaYaw = MathHelper.wrapDegrees(targetRotation.getYaw() - currentYaw);
        float deltaPitch = targetRotation.getPitch() - currentPitch;

        float yawSmooth = Math.max(1.0f, yawSpeed.currentValue()) * 2.8f;
        float pitchSmooth = Math.max(1.0f, pitchSpeed.currentValue()) * 2.2f;

        float dt = getDeltaTime();

        float yawFactor = 1.0f - (float) Math.exp(-dt * (2.8f + MathHelper.clamp(yawSpeed.currentValue() / 60.0f, 0.0f, 4.2f) * 4.4f));
        float pitchFactor = 1.0f - (float) Math.exp(-dt * (2.4f + MathHelper.clamp(pitchSpeed.currentValue() / 30.0f, 0.0f, 4.4f) * 3.8f));

        float clampedYaw = MathHelper.clamp(deltaYaw * yawFactor, -yawSmooth * dt, yawSmooth * dt);
        float clampedPitch = MathHelper.clamp(deltaPitch * pitchFactor, -pitchSmooth * dt, pitchSmooth * dt);

        float newYaw = currentYaw + clampedYaw;
        float newPitch = currentPitch + clampedPitch;
        newPitch = MathHelper.clamp(newPitch, -90.0f, 90.0f);

        if (smartMode.isValue()) {
            float angleDiff = (float) Math.abs(deltaYaw) + Math.abs(deltaPitch) * 0.7f;
            float threshold = Math.max(0.5f, 8.0f);
            float factor = MathHelper.clamp(angleDiff / threshold, 0.0f, 1.0f);
            float strength = MathHelper.lerp(factor, Math.max(1.0f, yawSpeed.currentValue()), Math.max(1.0f, pitchSpeed.currentValue()));
            float smartYaw = strength * 2.8f;
            float smartPitch = strength * 2.2f;
            float syf = 1.0f - (float) Math.exp(-dt * (2.8f + MathHelper.clamp(strength / 60.0f, 0.0f, 4.2f) * 4.4f));
            float spf = 1.0f - (float) Math.exp(-dt * (2.4f + MathHelper.clamp(strength / 30.0f, 0.0f, 4.4f) * 3.8f));
            clampedYaw = MathHelper.clamp(deltaYaw * syf, -smartYaw * dt, smartYaw * dt);
            clampedPitch = MathHelper.clamp(deltaPitch * spf, -smartPitch * dt, smartPitch * dt);
            newYaw = currentYaw + clampedYaw;
            newPitch = MathHelper.clamp(currentPitch + clampedPitch, -90.0f, 90.0f);
        }

        newPitch = MathHelper.clamp(newPitch, -90.0f, 90.0f);

        RotationConfig config = getRotationConfig();
        Rotation finalRotation = new Rotation(newYaw, newPitch);
        RotationManager.INSTANCE.scheduleRotation(finalRotation, config, 1, this, 5);
    }

    private Vec3d computeJitter() {
        float strength = jitterStrength.currentValue();
        if (strength <= 0.001f) return Vec3d.ZERO;

        double time = System.nanoTime() * 1.0E-9;
        float seed = (target != null ? target.getId() & 0x3FF : 0) * 0.173f;
        float scale = strength * 0.013f;

        float jx = (float) (Math.sin(time * 1.47 + seed) + Math.sin(time * 2.13 + seed * 0.41) * 0.32) * scale;
        float jz = (float) (Math.cos(time * 1.31 + seed * 0.7) + Math.sin(time * 1.91 + seed + 1.4) * 0.28) * scale;

        jx = MathHelper.clamp(jx, -scale, scale);
        jz = MathHelper.clamp(jz, -scale, scale);

        return new Vec3d(jx, 0, jz);
    }

    private Vec3d computeAimPoint(LivingEntity entity) {
        if (entity == null) return null;
        Box box = entity.getBoundingBox();
        Vec3d center = box.getCenter();
        float height = MathHelper.clamp(aimHeight.currentValue(), 0.18f, 0.92f);
        double y = box.minY + entity.getHeight() * height;
        y = MathHelper.clamp(y, box.minY + 0.18, box.maxY - 0.08);
        return new Vec3d(center.x, y, center.z);
    }

    private RotationConfig getRotationConfig() {
        switch (rotationMode.currentValue()) {
            case FUNTIME: return new RotationConfig(new aethereal.type.FuntimeRotationMode(), false, false, false);
            case SMOOTH: return new RotationConfig(new aethereal.type.SmoothRotationMode(), false, false, false);
            case GRIM: return new RotationConfig(new aethereal.type.GrimRotationMode(), false, false, false);
            case SLOTHAC: return new RotationConfig(new aethereal.type.SlothAcRotationMode(), false, false, false);
            case HOLYWORLD: return new RotationConfig(new aethereal.type.HolyWorldRotationMode(), false, false, false);
            case BEZIER: return new RotationConfig(new aethereal.type.BezierRotationMode(), false, false, false);
            default: return RotationConfig.LINEAR;
        }
    }

    private LivingEntity findTarget(ClientPlayerEntity player) {
        float dist = maxDistance.currentValue();
        if (player.isCreative()) {
            dist = (float) Math.max(dist, player.getEntityInteractionRange());
        }

        Vec3d lookVec = RotationMath.INSTANCE.rotationToVector(Rotation.playerRotation()).normalize();

        if (target != null && isValidTarget(target, player, dist)) {
            double dot = lookVec.dotProduct(target.getPos().subtract(player.getPos()).normalize());
            if (dot > Math.cos(Math.toRadians(fov.currentValue() / 2.0))) {
                return target;
            }
        }

        EntityFilter filter = new EntityFilter();
        if (targetTypes.isSelected(AuraTargetType.PLAYERS)) filter.add(EntityCategory.PLAYER);
        if (targetTypes.isSelected(AuraTargetType.FRIENDS)) filter.add(EntityCategory.FRIEND);
        if (targetTypes.isSelected(AuraTargetType.MOBS)) filter.add(EntityCategory.MOB);
        if (targetTypes.isSelected(AuraTargetType.ANIMALS)) filter.add(EntityCategory.ANIMAL);

        List<LivingEntity> candidates = new ArrayList<>();
        for (Entity entity : mc.getWorld().getEntities()) {
            if (!(entity instanceof LivingEntity)) continue;
            LivingEntity living = (LivingEntity) entity;
            if (!filter.matches(living)) continue;
            if (!isValidTarget(living, player, dist)) continue;

            Vec3d toEntity = living.getPos().subtract(player.getPos()).normalize();
            if (lookVec.dotProduct(toEntity) <= Math.cos(Math.toRadians(fov.currentValue() / 2.0))) continue;

            candidates.add(living);
        }

        List<LivingEntity> sorted = TargetSorters.of(sortModes.selectedValues()).sort(candidates, player);
        target = sorted.isEmpty() ? null : sorted.getFirst();
        return target;
    }

    private boolean isValidTarget(LivingEntity entity, ClientPlayerEntity player, float dist) {
        if (entity == null || entity == player || !entity.isAlive() || entity.getHealth() <= 0) return false;
        if (AntiBotModule.isBot(entity)) return false;
        if (ignoreNaked.isValue() && entity instanceof PlayerEntity p) {
            if (StreamSupport.stream(p.getArmorItems().spliterator(), false).allMatch(v -> v.isEmpty())) {
                return false;
            }
        }
        return hitPointResolver.hasValidPoint(entity, dist, ignoreWalls.isValue());
    }

    private float getDeltaTime() {
        long now = System.nanoTime();
        if (lastTickTime == 0) {
            lastTickTime = now;
            return 0.016666668f;
        }
        float dt = (float) (now - lastTickTime) / 1.0E9f;
        lastTickTime = now;
        return MathHelper.clamp(dt, 0.004166667f, 0.033333335f);
    }

    @Override
    public void deactivate() {
        target = null;
        lastTickTime = 0;
        prevJitterYaw = 0;
        prevJitterPitch = 0;
        super.deactivate();
    }

    public LivingEntity getTarget() {
        return target;
    }
}
