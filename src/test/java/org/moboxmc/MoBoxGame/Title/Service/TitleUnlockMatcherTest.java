package org.moboxmc.MoBoxGame.Title.Service;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;
import org.moboxmc.MoBoxGame.Title.Config.TitleCatalog;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;
import org.moboxmc.MoBoxGame.Title.Config.TitleDefinition;
import org.moboxmc.MoBoxGame.Title.Model.PlayerTitleState;

import java.net.URL;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * LuckPerms 解锁匹配与优先级回退测试。
 */
public class TitleUnlockMatcherTest {
    @Test
    public void groupAndPermissionBothUnlockTitles() throws Exception {
        final TitleCatalog catalog = catalog();
        Set<String> groups = new HashSet<String>(Arrays.asList("VIP+","admin"));
        Set<String> unlocked = TitleUnlockMatcher.match(catalog,groups,
                new TitleUnlockMatcher.PermissionChecker() {
                    @Override
                    public boolean hasPermission(String permission) {
                        return "moboxgame.title.mvp".equals(permission);
                    }
                });

        assertTrue(unlocked.contains("player"));
        assertTrue(unlocked.contains("vip_plus"));
        assertTrue(unlocked.contains("mvp"));
        assertTrue(unlocked.contains("admin"));
        assertFalse(unlocked.contains("vip"));
        assertFalse(unlocked.contains("svip"));
    }

    @Test
    public void firstResolveSelectsHighestPriorityUnlockedTitle() throws Exception {
        TitleCatalog catalog = catalog();
        Set<String> unlocked = new HashSet<String>(Arrays.asList("player","vip","admin"));
        PlayerTitleState state = PlayerTitleState.initial(java.util.UUID.randomUUID(),"Tester",catalog)
                .withUnlocked(unlocked,catalog,1000L);

        assertEquals("admin",state.getSelectedTitleId());
        assertFalse(state.isDirty());
    }

    @Test
    public void adminPriorityWinsWhenCurrentTitleBecomesLocked() throws Exception {
        TitleCatalog catalog = catalog();
        Set<String> vip = new HashSet<String>(Arrays.asList("player","vip"));
        PlayerTitleState state = PlayerTitleState.initial(java.util.UUID.randomUUID(),"Tester",catalog);
        state = state.withUnlocked(vip,catalog,1000L).withSelected("vip",2000L);
        assertEquals("vip",state.getSelectedTitleId());

        Set<String> admin = new HashSet<String>(Arrays.asList("player","vip_plus","admin"));
        PlayerTitleState refreshed = state.withUnlocked(admin,catalog,3000L);
        assertEquals("admin",refreshed.getSelectedTitleId());
        assertTrue(refreshed.isDirty());
    }

    @Test
    public void storedLowerPrioritySelectionOverridesFirstResolve() throws Exception {
        TitleCatalog catalog = catalog();
        Set<String> unlocked = new HashSet<String>(Arrays.asList("player","vip","admin"));
        PlayerTitleState state = PlayerTitleState.initial(java.util.UUID.randomUUID(),"Tester",catalog)
                .withUnlocked(unlocked,catalog,1000L);
        assertEquals("admin",state.getSelectedTitleId());
        PlayerTitleState loaded = state.withStoredSelection(
                new org.moboxmc.MoBoxGame.Title.Database.StoredSelection("Tester","player",1500L),
                catalog,2000L);

        assertEquals("player",loaded.getSelectedTitleId());
        assertFalse(loaded.isDirty());
    }

    @Test
    public void storedSelectionRestoresAcrossServers() throws Exception {
        TitleCatalog catalog = catalog();
        Set<String> unlocked = new HashSet<String>(Arrays.asList("player","vip_plus"));
        PlayerTitleState state = PlayerTitleState.initial(java.util.UUID.randomUUID(),"Tester",catalog)
                .withUnlocked(unlocked,catalog,1000L);
        PlayerTitleState loaded = state.withStoredSelection(
                new org.moboxmc.MoBoxGame.Title.Database.StoredSelection("Tester","vip_plus",1500L),
                catalog,2000L);

        assertEquals("vip_plus",loaded.getSelectedTitleId());
        assertEquals(1500L,loaded.getPersistedUpdatedAt());
        assertFalse(loaded.isDirty());
    }

    private TitleCatalog catalog() throws Exception {
        URL url = getClass().getClassLoader().getResource("moboxgame/title/config.yml");
        return TitleSettings.load(new YamlConfig(Paths.get(url.toURI()))).getCatalog();
    }
}