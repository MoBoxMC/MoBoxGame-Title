package org.moboxmc.MoBoxGame.Title.Service;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;
import org.moboxmc.MoBoxGame.Title.Config.ParticleDefinition;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;

import java.net.URL;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 粒子/Buff 总开关、权限过滤与头衔切换策略测试。
 */
public class TitleEffectPolicyTest {
    @Test
    public void disabledFeaturesProduceEmptyPlansAndNoTasks() {
        TitleSettings settings = settings(false,false);
        TitleEffectPolicy.Plan plan = TitleEffectPolicy.resolve(settings,"vip",
                allowAll());

        assertTrue(plan.isEmpty());
        assertNull(plan.getParticle());
        assertFalse(plan.hasBuffs());
        assertEquals("vip",plan.getTitleId());
        assertFalse(TitleEffectPolicy.shouldScheduleParticleTask(settings));
        assertFalse(TitleEffectPolicy.shouldScheduleBuffTask(settings));
    }

    @Test
    public void defaultVipParticlesStayInactiveWhenFeatureDisabled() throws Exception {
        TitleSettings settings = defaultSettings();

        assertTrue(settings.getCatalog().hasParticleDefinitions());
        assertFalse(TitleEffectPolicy.shouldScheduleParticleTask(settings));
        assertFalse(TitleEffectPolicy.shouldScheduleBuffTask(settings));
        assertTrue(TitleEffectPolicy.resolve(settings,"vip",allowAll()).isEmpty());
    }

    @Test
    public void enabledFeaturesCreateOnlyConfiguredTasks() {
        TitleSettings both = settings(true,true);
        assertTrue(TitleEffectPolicy.shouldScheduleParticleTask(both));
        assertTrue(TitleEffectPolicy.shouldScheduleBuffTask(both));

        TitleSettings particlesOnly = settings(true,false);
        assertTrue(TitleEffectPolicy.shouldScheduleParticleTask(particlesOnly));
        assertFalse(TitleEffectPolicy.shouldScheduleBuffTask(particlesOnly));

        TitleSettings noDefinitions = TitleSettings.load(new MapConfig(map(
                "config-version",Integer.valueOf(1),
                "features",map(
                        "particles",map("enabled",Boolean.TRUE),
                        "buffs",map("enabled",Boolean.TRUE)),
                "titles",map("player",baseTitle("player",true)))));
        assertFalse(TitleEffectPolicy.shouldScheduleParticleTask(noDefinitions));
        assertFalse(TitleEffectPolicy.shouldScheduleBuffTask(noDefinitions));
    }

    @Test
    public void permissionsFilterParticleAndBuffIndependently() {
        TitleSettings settings = settings(true,true);
        TitleEffectPolicy.PermissionChecker onlyParticle =
                new TitleEffectPolicy.PermissionChecker() {
                    @Override
                    public boolean hasPermission(String permission) {
                        return "moboxgame.title.vip.particle".equals(permission);
                    }
                };

        TitleEffectPolicy.Plan limited = TitleEffectPolicy.resolve(settings,"vip",onlyParticle);
        assertNotNull(limited.getParticle());
        assertEquals("HEART",limited.getParticle().getType());
        assertEquals(1,limited.getBuffs().size());
        assertEquals("REGENERATION",limited.getBuffs().get(0).getConfiguredType());

        TitleEffectPolicy.Plan full = TitleEffectPolicy.resolve(settings,"vip",allowAll());
        assertEquals(2,full.getBuffs().size());
    }

    @Test
    public void switchingTitleSwitchesActiveDefinitions() {
        TitleSettings settings = settings(true,true);
        TitleEffectPolicy.Plan vip = TitleEffectPolicy.resolve(settings,"vip",allowAll());
        TitleEffectPolicy.Plan player = TitleEffectPolicy.resolve(settings,"player",allowAll());

        assertEquals("HEART",vip.getParticle().getType());
        assertEquals("FLAME",player.getParticle().getType());
        assertTrue(vip.hasBuffs());
        assertTrue(player.hasBuffs());
        assertFalse(vip.getBuffs().get(0).getConfiguredType()
                .equals(player.getBuffs().get(0).getConfiguredType()));
    }

    @Test
    public void switchingVipTitleChangesColoredHeadParticle() {
        TitleSettings settings = coloredVipSettings();
        TitleEffectPolicy.Plan vip = TitleEffectPolicy.resolve(settings,"vip",allowAll());
        TitleEffectPolicy.Plan vipPlus = TitleEffectPolicy.resolve(settings,"vip_plus",allowAll());

        ParticleDefinition first = vip.getParticle();
        ParticleDefinition second = vipPlus.getParticle();
        assertNotNull(first);
        assertNotNull(second);
        assertEquals("DUST",first.getType());
        assertEquals("DUST",second.getType());
        assertTrue(first.isHeadLocation());
        assertTrue(second.isHeadLocation());
        assertFalse(first.getColor().equals(second.getColor()));
    }

    @Test
    public void invalidSelectedTitleFallsBackToDefaultTitleRules() {
        TitleSettings settings = settings(true,true);
        TitleEffectPolicy.Plan fallback = TitleEffectPolicy.resolve(settings,"deleted_title",
                allowAll());

        assertEquals("player",fallback.getTitleId());
        assertNotNull(fallback.getParticle());
        assertEquals("FLAME",fallback.getParticle().getType());
        assertEquals("SPEED",fallback.getBuffs().get(0).getConfiguredType());
    }

    private TitleSettings settings(boolean particles,boolean buffs) {
        Map<String,Object> player = baseTitle("player",true);
        player.put("particles",map(
                "enabled",Boolean.TRUE,
                "type","FLAME",
                "count",Integer.valueOf(4)));
        player.put("buffs",new ArrayList<Object>(Arrays.<Object>asList(map(
                "type","SPEED",
                "refresh-interval-seconds",Integer.valueOf(5)))));
        Map<String,Object> vip = baseTitle("vip",false);
        vip.put("permission","moboxgame.title.vip");
        vip.put("particles",map(
                "enabled",Boolean.TRUE,
                "type","HEART",
                "permission","moboxgame.title.vip.particle"));
        vip.put("buffs",new ArrayList<Object>(Arrays.<Object>asList(
                map("type","REGENERATION","refresh-interval-seconds",Integer.valueOf(5)),
                map("type","SPEED","refresh-interval-seconds",Integer.valueOf(3),
                        "permission","moboxgame.title.vip.buff"))));
        Map<String,Object> titles = new LinkedHashMap<String,Object>();
        titles.put("player",player);
        titles.put("vip",vip);
        Map<String,Object> root = map(
                "config-version",Integer.valueOf(1),
                "features",map(
                        "particles",map("enabled",Boolean.valueOf(particles)),
                        "buffs",map("enabled",Boolean.valueOf(buffs))),
                "titles",titles);
        return TitleSettings.load(new MapConfig(root));
    }

    private TitleSettings coloredVipSettings() {
        Map<String,Object> player = baseTitle("player",true);
        Map<String,Object> vip = baseTitle("vip",false);
        vip.put("particles",map(
                "enabled",Boolean.TRUE,
                "type","DUST",
                "color","#3B82F6",
                "location","head"));
        Map<String,Object> vipPlus = baseTitle("vip_plus",false);
        vipPlus.put("particles",map(
                "enabled",Boolean.TRUE,
                "type","DUST",
                "color","#F59E0B",
                "location","head"));
        Map<String,Object> titles = new LinkedHashMap<String,Object>();
        titles.put("player",player);
        titles.put("vip",vip);
        titles.put("vip_plus",vipPlus);
        return TitleSettings.load(new MapConfig(map(
                "config-version",Integer.valueOf(1),
                "features",map(
                        "particles",map("enabled",Boolean.TRUE),
                        "buffs",map("enabled",Boolean.FALSE)),
                "titles",titles)));
    }

    private TitleSettings defaultSettings() throws Exception {
        URL url = getClass().getClassLoader().getResource("moboxgame/title/config.yml");
        assertNotNull(url);
        return TitleSettings.load(new YamlConfig(Paths.get(url.toURI())));
    }

    private Map<String,Object> baseTitle(String id,boolean alwaysUnlocked) {
        return map(
                "display-name",id,
                "prefix","&a[" + id + "] ",
                "priority",Integer.valueOf("player".equals(id) ? 0 : 100),
                "always-unlocked",Boolean.valueOf(alwaysUnlocked));
    }

    private TitleEffectPolicy.PermissionChecker allowAll() {
        return new TitleEffectPolicy.PermissionChecker() {
            @Override
            public boolean hasPermission(String permission) {
                return true;
            }
        };
    }

    private Map<String,Object> map(Object... pairs) {
        Map<String,Object> result = new LinkedHashMap<String,Object>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            result.put(String.valueOf(pairs[i]),pairs[i + 1]);
        }
        return result;
    }
}
