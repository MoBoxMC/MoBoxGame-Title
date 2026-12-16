package org.moboxmc.MoBoxGame.Title.Service;

import org.moboxmc.MoBoxGame.Title.Config.BuffDefinition;
import org.moboxmc.MoBoxGame.Title.Config.ParticleDefinition;
import org.moboxmc.MoBoxGame.Title.Config.TitleCatalog;
import org.moboxmc.MoBoxGame.Title.Config.TitleDefinition;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 纯逻辑的粒子/Buff 生效策略，便于单元测试。
 */
public final class TitleEffectPolicy {
    public interface PermissionChecker {
        boolean hasPermission(String permission);
    }

    public static final class Plan {
        private final String titleId;
        private final ParticleDefinition particle;
        private final List<BuffDefinition> buffs;

        private Plan(String titleId,ParticleDefinition particle,List<BuffDefinition> buffs) {
            this.titleId = titleId == null ? "" : titleId;
            this.particle = particle;
            this.buffs = buffs == null || buffs.isEmpty()
                    ? Collections.<BuffDefinition>emptyList()
                    : Collections.unmodifiableList(new ArrayList<BuffDefinition>(buffs));
        }

        public String getTitleId() {
            return titleId;
        }

        public ParticleDefinition getParticle() {
            return particle;
        }

        public boolean hasParticle() {
            return particle != null;
        }

        public List<BuffDefinition> getBuffs() {
            return buffs;
        }

        public boolean hasBuffs() {
            return !buffs.isEmpty();
        }

        public boolean isEmpty() {
            return particle == null && buffs.isEmpty();
        }
    }

    private TitleEffectPolicy() {
    }

    public static Plan resolve(TitleSettings settings,String selectedTitleId,
                               PermissionChecker checker) {
        if (settings == null || settings.getCatalog() == null) {
            return new Plan("",null,Collections.<BuffDefinition>emptyList());
        }
        TitleCatalog catalog = settings.getCatalog();
        TitleDefinition effective = selectedTitleId == null
                ? null : catalog.getDefinition(selectedTitleId);
        if (effective == null) {
            effective = catalog.getDefaultTitle();
        }
        if (effective == null) {
            return new Plan("",null,Collections.<BuffDefinition>emptyList());
        }
        ParticleDefinition particle = null;
        if (settings.isParticlesEnabled() && effective.hasParticleDefinition()) {
            ParticleDefinition candidate = effective.getParticleDefinition();
            if (allowed(candidate.getPermission(),checker)) {
                particle = candidate;
            }
        }
        List<BuffDefinition> buffs = new ArrayList<BuffDefinition>();
        if (settings.isBuffsEnabled() && effective.hasBuffDefinitions()) {
            for (BuffDefinition buff : effective.getBuffDefinitions()) {
                if (allowed(buff.getPermission(),checker)) {
                    buffs.add(buff);
                }
            }
        }
        return new Plan(effective.getId(),particle,buffs);
    }

    public static boolean shouldScheduleParticleTask(TitleSettings settings) {
        return settings != null && settings.isParticlesEnabled()
                && settings.getCatalog() != null
                && settings.getCatalog().hasParticleDefinitions();
    }

    public static boolean shouldScheduleBuffTask(TitleSettings settings) {
        return settings != null && settings.isBuffsEnabled()
                && settings.getCatalog() != null
                && settings.getCatalog().hasBuffDefinitions();
    }

    private static boolean allowed(String permission,PermissionChecker checker) {
        if (permission == null || permission.trim().isEmpty()) {
            return true;
        }
        return checker != null && checker.hasPermission(permission.trim());
    }
}
