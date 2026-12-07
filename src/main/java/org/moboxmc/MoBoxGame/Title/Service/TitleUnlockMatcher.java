package org.moboxmc.MoBoxGame.Title.Service;

import org.moboxmc.MoBoxGame.Title.Config.TitleCatalog;
import org.moboxmc.MoBoxGame.Title.Config.TitleDefinition;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 纯逻辑头衔解锁匹配器，便于单元测试。
 */
public final class TitleUnlockMatcher {
    public interface PermissionChecker {
        boolean hasPermission(String permission);
    }

    private TitleUnlockMatcher() {
    }

    public static Set<String> match(TitleCatalog catalog,Set<String> groups,PermissionChecker checker) {
        if (catalog == null) {
            return Collections.emptySet();
        }
        Set<String> normalizedGroups = new LinkedHashSet<String>();
        if (groups != null) {
            for (String group : groups) {
                if (group != null) {
                    normalizedGroups.add(group.toLowerCase(Locale.ROOT));
                }
            }
        }
        Set<String> result = new LinkedHashSet<String>();
        for (TitleDefinition definition : catalog.asList()) {
            boolean unlocked = definition.isAlwaysUnlocked();
            if (!unlocked && definition.hasGroup() && normalizedGroups.contains(definition.getGroupKey())) {
                unlocked = true;
            }
            if (!unlocked && definition.hasPermission()
                    && checker != null && checker.hasPermission(definition.getPermission())) {
                unlocked = true;
            }
            if (unlocked) {
                result.add(definition.getId());
            }
        }
        return result;
    }
}