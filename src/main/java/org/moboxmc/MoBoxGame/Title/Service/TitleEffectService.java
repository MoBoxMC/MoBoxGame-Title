package org.moboxmc.MoBoxGame.Title.Service;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.API.TitleView;
import org.moboxmc.MoBoxGame.Title.Config.BuffDefinition;
import org.moboxmc.MoBoxGame.Title.Config.ParticleDefinition;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;
import org.moboxmc.MoBoxGame.Title.Util.ParticleRenderer;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 按玩家当前选中头衔执行粒子与 Buff 表现。
 *
 * <p>仅主线程操作 Bukkit 实体。功能总开关关闭时不创建对应周期任务，并立即清理
 * 本插件已施加的 Buff。</p>
 */
public final class TitleEffectService {
    private static final long PARTICLE_TASK_TICKS = 5L;
    private static final long BUFF_TASK_TICKS = 20L;

    private final MoBoxGameTitle plugin;
    private final TitleServiceImpl titleService;
    private final LibLogger logger;
    private final ParticleRenderer particleRenderer;
    private final Map<UUID,PlayerEffectState> states =
            new ConcurrentHashMap<UUID,PlayerEffectState>();
    private volatile TitleSettings settings;
    private BukkitTask particleTask;
    private BukkitTask buffTask;

    public TitleEffectService(MoBoxGameTitle plugin,TitleServiceImpl titleService,
                              TitleSettings settings) {
        if (plugin == null || titleService == null || settings == null) {
            throw new IllegalArgumentException("头衔表现服务依赖不能为空");
        }
        this.plugin = plugin;
        this.titleService = titleService;
        this.settings = settings;
        this.logger = plugin.getLibLogger();
        this.particleRenderer = new ParticleRenderer(logger);
    }

    public synchronized void start() {
        reconcileTasks();
        syncOnline(true);
    }

    public synchronized void reload(TitleSettings newSettings) {
        if (newSettings == null) {
            return;
        }
        this.settings = newSettings;
        reconcileTasks();
        syncOnline(true);
    }

    public void onJoin(Player player) {
        syncPlayer(player,true);
    }

    public void onTitleChanged(Player player) {
        syncPlayer(player,true);
    }

    public void onQuit(Player player) {
        if (player == null) {
            return;
        }
        PlayerEffectState state = states.remove(player.getUniqueId());
        if (state != null) {
            cleanupAllOwnedBuffs(player,state);
        }
    }

    public synchronized void shutdown() {
        cancelTasks();
        clearAllOwnedBuffs();
        states.clear();
    }

    private void reconcileTasks() {
        cancelTasks();
        TitleSettings current = settings;
        if (current == null) {
            return;
        }
        if (TitleEffectPolicy.shouldScheduleParticleTask(current)) {
            particleTask = Bukkit.getScheduler().runTaskTimer(plugin,new Runnable() {
                @Override
                public void run() {
                    tickParticles();
                }
            },PARTICLE_TASK_TICKS,PARTICLE_TASK_TICKS);
        } else {
            clearParticleState();
        }
        if (TitleEffectPolicy.shouldScheduleBuffTask(current)) {
            buffTask = Bukkit.getScheduler().runTaskTimer(plugin,new Runnable() {
                @Override
                public void run() {
                    tickBuffs();
                }
            },BUFF_TASK_TICKS,BUFF_TASK_TICKS);
        } else {
            clearAllOwnedBuffs();
        }
    }

    private void cancelTasks() {
        if (particleTask != null) {
            particleTask.cancel();
            particleTask = null;
        }
        if (buffTask != null) {
            buffTask.cancel();
            buffTask = null;
        }
    }

    private void syncOnline(boolean immediate) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            syncPlayer(player,immediate);
        }
    }

    private void tickParticles() {
        TitleSettings current = settings;
        if (current == null || plugin.isShuttingDown() || !current.isParticlesEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerEffectState state = states.get(player.getUniqueId());
            if (state != null && state.activeParticle != null && now < state.nextParticleAt) {
                continue;
            }
            syncPlayer(player,false);
        }
    }

    private void tickBuffs() {
        TitleSettings current = settings;
        if (current == null || plugin.isShuttingDown() || !current.isBuffsEnabled()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            syncPlayer(player,false);
        }
    }

    private void syncPlayer(final Player player,boolean immediate) {
        if (player == null || !player.isOnline()) {
            return;
        }
        TitleSettings currentSettings = settings;
        if (currentSettings == null) {
            return;
        }
        TitleView view = titleService.getCurrent(player.getUniqueId());
        String selectedTitleId = view == null ? null : view.getId();
        TitleEffectPolicy.Plan plan = TitleEffectPolicy.resolve(currentSettings,selectedTitleId,
                new TitleEffectPolicy.PermissionChecker() {
                    @Override
                    public boolean hasPermission(String permission) {
                        return player.hasPermission(permission);
                    }
                });
        UUID playerId = player.getUniqueId();
        PlayerEffectState state = states.get(playerId);
        if (state == null) {
            state = new PlayerEffectState(plan.getTitleId());
            states.put(playerId,state);
        }
        if (!state.titleId.equals(plan.getTitleId())) {
            cleanupAllOwnedBuffs(player,state);
            state.titleId = plan.getTitleId();
            state.activeParticle = null;
            state.nextParticleAt = 0L;
        }
        long now = System.currentTimeMillis();
        applyBuffs(player,state,plan,now,immediate);
        applyParticle(player,state,plan,now,immediate);
    }

    private void applyBuffs(Player player,PlayerEffectState state,TitleEffectPolicy.Plan plan,
                            long now,boolean immediate) {
        Map<PotionEffectType,BuffDefinition> desired =
                new LinkedHashMap<PotionEffectType,BuffDefinition>();
        for (BuffDefinition definition : plan.getBuffs()) {
            desired.put(definition.getType(),definition);
        }
        Iterator<Map.Entry<PotionEffectType,AppliedBuff>> iterator =
                state.ownedBuffs.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<PotionEffectType,AppliedBuff> entry = iterator.next();
            BuffDefinition wanted = desired.get(entry.getKey());
            if (wanted == null || !entry.getValue().definition.sameConfig(wanted)) {
                cleanupOwnedBuff(player,entry.getKey(),entry.getValue());
                iterator.remove();
            }
        }
        for (Map.Entry<PotionEffectType,BuffDefinition> entry : desired.entrySet()) {
            PotionEffectType type = entry.getKey();
            BuffDefinition definition = entry.getValue();
            AppliedBuff owned = state.ownedBuffs.get(type);
            PotionEffect active = findActiveEffect(player,type);
            if (owned != null) {
                if (active != null && !BuffOwnershipPolicy.matches(active,owned.definition)) {
                    //其他插件已覆盖同类 Buff，不再由本插件接管或清理。
                    state.ownedBuffs.remove(type);
                    continue;
                }
                if (!immediate && active != null && now < owned.nextRefreshAt) {
                    continue;
                }
                if (active != null && !BuffOwnershipPolicy.canRemove(active,owned.definition)) {
                    //外部插件写入了更长的同类效果，避免覆盖。
                    state.ownedBuffs.remove(type);
                    continue;
                }
                applyOwnedBuff(player,state,type,definition,now);
            } else {
                if (active != null) {
                    //已有其他来源的同类效果，本插件不抢占。
                    continue;
                }
                applyOwnedBuff(player,state,type,definition,now);
            }
        }
    }

    private void applyOwnedBuff(Player player,PlayerEffectState state,PotionEffectType type,
                                BuffDefinition definition,long now) {
        try {
            boolean applied = player.addPotionEffect(definition.createPotionEffect(),true);
            if (applied) {
                state.ownedBuffs.put(type,new AppliedBuff(definition,
                        now + definition.getRefreshIntervalMillis()));
            } else {
                state.ownedBuffs.remove(type);
            }
        } catch (Exception e) {
            state.ownedBuffs.remove(type);
            if (logger != null) {
                logger.warn("为玩家 " + player.getName() + " 施加 Buff "
                        + definition.getConfiguredType() + " 失败：" + e.getMessage());
            }
        }
    }

    private void applyParticle(Player player,PlayerEffectState state,TitleEffectPolicy.Plan plan,
                               long now,boolean immediate) {
        ParticleDefinition desired = plan.getParticle();
        if (desired == null) {
            state.activeParticle = null;
            state.nextParticleAt = 0L;
            return;
        }
        if (state.activeParticle == null || !state.activeParticle.sameConfig(desired)) {
            state.activeParticle = desired;
            state.nextParticleAt = 0L;
        }
        if (!immediate && now < state.nextParticleAt) {
            return;
        }
        particleRenderer.render(player,desired);
        state.nextParticleAt = now + desired.getRefreshIntervalMillis();
    }

    private PotionEffect findActiveEffect(Player player,PotionEffectType type) {
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (type.equals(effect.getType())) {
                return effect;
            }
        }
        return null;
    }

    private void cleanupOwnedBuff(Player player,PotionEffectType type,AppliedBuff owned) {
        if (player == null || owned == null || !player.isOnline()) {
            return;
        }
        PotionEffect active = findActiveEffect(player,type);
        if (active == null || !BuffOwnershipPolicy.canRemove(active,owned.definition)) {
            return;
        }
        try {
            player.removePotionEffect(type);
        } catch (Exception e) {
            if (logger != null) {
                logger.warn("清理玩家 " + player.getName() + " 的 Buff "
                        + type.getName() + " 失败：" + e.getMessage());
            }
        }
    }

    private void cleanupAllOwnedBuffs(Player player,PlayerEffectState state) {
        if (state == null) {
            return;
        }
        for (Map.Entry<PotionEffectType,AppliedBuff> entry : state.ownedBuffs.entrySet()) {
            cleanupOwnedBuff(player,entry.getKey(),entry.getValue());
        }
        state.ownedBuffs.clear();
    }

    private void clearAllOwnedBuffs() {
        for (Map.Entry<UUID,PlayerEffectState> entry : states.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                cleanupAllOwnedBuffs(player,entry.getValue());
            } else {
                entry.getValue().ownedBuffs.clear();
            }
        }
    }

    private void clearParticleState() {
        for (PlayerEffectState state : states.values()) {
            state.activeParticle = null;
            state.nextParticleAt = 0L;
        }
    }

    private static final class PlayerEffectState {
        private String titleId;
        private ParticleDefinition activeParticle;
        private long nextParticleAt;
        private final Map<PotionEffectType,AppliedBuff> ownedBuffs =
                new LinkedHashMap<PotionEffectType,AppliedBuff>();

        private PlayerEffectState(String titleId) {
            this.titleId = titleId == null ? "" : titleId;
        }
    }

    private static final class AppliedBuff {
        private BuffDefinition definition;
        private long nextRefreshAt;

        private AppliedBuff(BuffDefinition definition,long nextRefreshAt) {
            this.definition = definition;
            this.nextRefreshAt = nextRefreshAt;
        }
    }
}
