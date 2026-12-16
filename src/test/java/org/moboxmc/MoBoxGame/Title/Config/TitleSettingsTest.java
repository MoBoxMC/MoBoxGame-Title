package org.moboxmc.MoBoxGame.Title.Config;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.moboxmc.MoBoxGame.Title.Util.PotionTypeResolver;

import java.net.URL;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 默认配置和头衔排序测试。
 */
public class TitleSettingsTest {
    @Test
    public void defaultConfigLoadsAllRequiredTitles() throws Exception {
        TitleSettings settings = TitleSettings.load(config("moboxgame/title/config.yml"));
        TitleCatalog catalog = settings.getCatalog();

        assertEquals(1,settings.getConfigVersion());
        assertEquals("player",catalog.getDefaultTitleId());
        assertEquals(8,catalog.asList().size());
        assertEquals("玩家",catalog.getDefinition("player").getDisplayName());
        assertEquals("vip",catalog.getDefinition("vip").getGroup());
        assertEquals("vip+",catalog.getDefinition("vip_plus").getGroup());
        assertEquals("svip+",catalog.getDefinition("svip_plus").getGroup());
        assertEquals("mvp+",catalog.getDefinition("mvp_plus").getGroup());
        assertTrue(catalog.getDefinition("player").isAlwaysUnlocked());
    }

    @Test
    public void requiredColorsAndPriorityAreConfigured() throws Exception {
        TitleCatalog catalog = TitleSettings.load(config("moboxgame/title/config.yml")).getCatalog();

        assertEquals("&a",catalog.getDefinition("player").getColor());
        assertEquals("&9",catalog.getDefinition("vip").getColor());
        assertEquals("&6",catalog.getDefinition("vip_plus").getColor());
        assertEquals("&c",catalog.getDefinition("svip").getColor());
        assertEquals("&9",catalog.getDefinition("svip_plus").getColor());
        assertEquals("&6",catalog.getDefinition("mvp").getColor());
        assertEquals("&6",catalog.getDefinition("mvp_plus").getColor());
        assertEquals("&c",catalog.getDefinition("admin").getColor());
        assertTrue(catalog.getDefinition("admin").getPriority()
                > catalog.getDefinition("mvp_plus").getPriority());
        assertEquals("admin",catalog.asList().get(0).getId());
    }

    @Test
    public void menuAndIntegrationSettingsAreReadable() throws Exception {
        TitleSettings settings = TitleSettings.load(config("moboxgame/title/config.yml"));

        assertTrue(settings.isApplyDisplayName());
        assertFalse(settings.isApplyPlayerListName());
        assertTrue(settings.isLuckPermsEnabled());
        assertEquals(54,settings.getMenuSettings().getSize());
        assertEquals(49,settings.getMenuSettings().getCloseSlot());
        assertEquals("BARRIER",settings.getMenuSettings().getCloseMaterial());
    }

    @Test
    public void featureSwitchesDefaultToOff() throws Exception {
        TitleSettings settings = TitleSettings.load(config("moboxgame/title/config.yml"));

        assertFalse(settings.isParticlesEnabled());
        assertFalse(settings.isBuffsEnabled());
        assertTrue(settings.getCatalog().hasParticleDefinitions());
        assertFalse(settings.getCatalog().hasBuffDefinitions());
        assertTrue(settings.getWarnings().isEmpty());
    }

    @Test
    public void defaultVipTitlesHaveColoredHeadParticles() throws Exception {
        TitleCatalog catalog = TitleSettings.load(config("moboxgame/title/config.yml")).getCatalog();
        Map<String,String> expectedColors = new LinkedHashMap<String,String>();
        expectedColors.put("vip","#3B82F6");
        expectedColors.put("vip_plus","#F59E0B");
        expectedColors.put("svip","#EF4444");
        expectedColors.put("svip_plus","#60A5FA");
        expectedColors.put("mvp","#FBBF24");
        expectedColors.put("mvp_plus","#FB923C");

        for (Map.Entry<String,String> entry : expectedColors.entrySet()) {
            ParticleDefinition particle = catalog.getDefinition(entry.getKey())
                    .getParticleDefinition();
            assertNotNull("缺少粒子：" + entry.getKey(),particle);
            assertEquals("DUST",particle.getType());
            assertEquals("head",particle.getLocation());
            assertTrue(particle.getCount() >= 2 && particle.getCount() <= 4);
            assertTrue(particle.getSpread() >= 0.15D && particle.getSpread() <= 0.3D);
            assertEquals(0.0D,particle.getSpeed(),0.0001D);
            assertEquals(2.1D,particle.getYOffset(),0.0001D);
            assertEquals(1,particle.getRefreshIntervalSeconds());
            assertFalse(particle.isSelfOnly());
            assertEquals(ParticleColorParser.parse(entry.getValue()),particle.getColor());
        }
        assertNull(catalog.getDefinition("player").getParticleDefinition());
        assertNull(catalog.getDefinition("admin").getParticleDefinition());
    }

    @Test
    public void particleAndBuffDefinitionsAreParsed() {
        Map<String,Object> particle = map(
                "enabled",Boolean.TRUE,
                "type","FLAME",
                "count",Integer.valueOf(12),
                "spread",Double.valueOf(0.5D),
                "speed",Double.valueOf(0.02D),
                "y-offset",Double.valueOf(1.5D),
                "refresh-interval-seconds",Integer.valueOf(2),
                "self-only",Boolean.TRUE,
                "permission","moboxgame.title.particles");
        Map<String,Object> buff = map(
                "enabled",Boolean.TRUE,
                "type","SPEED",
                "amplifier",Integer.valueOf(1),
                "ambient",Boolean.TRUE,
                "particles",Boolean.FALSE,
                "refresh-interval-seconds",Integer.valueOf(3),
                "permission","moboxgame.title.buffs.speed");
        Map<String,Object> rival = map(
                "type","HASTE",
                "amplifier",Integer.valueOf(0),
                "ambient",Boolean.FALSE,
                "particles",Boolean.FALSE,
                "refresh-interval-seconds",Integer.valueOf(5));
        Map<String,Object> title = baseTitleMap();
        title.put("particles",particle);
        title.put("buffs",new ArrayList<Object>(Arrays.<Object>asList(buff,rival)));

        TitleSettings settings = TitleSettings.load(configWithFeatures(true,true,title,null));
        ParticleDefinition parsedParticle = settings.getCatalog().getDefinition("player")
                .getParticleDefinition();
        List<BuffDefinition> parsedBuffs = settings.getCatalog().getDefinition("player")
                .getBuffDefinitions();

        assertTrue(settings.isParticlesEnabled());
        assertTrue(settings.isBuffsEnabled());
        assertNotNull(parsedParticle);
        assertEquals("FLAME",parsedParticle.getType());
        assertEquals(12,parsedParticle.getCount());
        assertEquals(0.5D,parsedParticle.getSpread(),0.0001D);
        assertEquals(0.02D,parsedParticle.getSpeed(),0.0001D);
        assertEquals(1.5D,parsedParticle.getYOffset(),0.0001D);
        assertEquals(2,parsedParticle.getRefreshIntervalSeconds());
        assertTrue(parsedParticle.isSelfOnly());
        assertEquals("moboxgame.title.particles",parsedParticle.getPermission());
        assertEquals("feet",parsedParticle.getLocation());
        assertNull(parsedParticle.getColor());
        assertEquals(2,parsedBuffs.size());
        assertEquals("SPEED",parsedBuffs.get(0).getConfiguredType());
        assertEquals(1,parsedBuffs.get(0).getAmplifier());
        assertTrue(parsedBuffs.get(0).isAmbient());
        assertFalse(parsedBuffs.get(0).hasParticles());
        assertEquals(80,parsedBuffs.get(0).getDurationTicks());
        assertEquals("moboxgame.title.buffs.speed",parsedBuffs.get(0).getPermission());
        assertNotNull(PotionTypeResolver.resolve("STRENGTH"));
        assertNotNull(PotionTypeResolver.resolve("HASTE"));
        assertNotNull(PotionTypeResolver.resolve("DAMAGE_RESISTANCE"));
    }

    @Test
    public void invalidFeatureConfigDegradesWithWarnings() {
        Map<String,Object> particle = map(
                "enabled",Boolean.TRUE,
                "type","FLAME",
                "count",Integer.valueOf(999),
                "spread","not-a-number");
        Map<String,Object> invalidBuff = map("type","NOT_A_REAL_EFFECT");
        Map<String,Object> validBuff = map(
                "type","SPEED",
                "amplifier","bad-amplifier");
        Map<String,Object> invalidEnabledBuff = map(
                "enabled","maybe",
                "type","REGENERATION");
        Map<String,Object> title = baseTitleMap();
        title.put("particles",particle);
        title.put("buffs",new ArrayList<Object>(Arrays.<Object>asList(
                invalidBuff,validBuff,invalidEnabledBuff)));
        Map<String,Object> missingTypeTitle = baseTitleMap();
        missingTypeTitle.put("particles",map("enabled",Boolean.TRUE));

        TitleSettings settings = TitleSettings.load(
                configWithFeatures(true,true,title,missingTypeTitle));
        ParticleDefinition parsedParticle = settings.getCatalog().getDefinition("player")
                .getParticleDefinition();

        assertNotNull(parsedParticle);
        assertEquals(100,parsedParticle.getCount());
        assertEquals(0.25D,parsedParticle.getSpread(),0.0001D);
        assertNull(settings.getCatalog().getDefinition("vip").getParticleDefinition());
        assertEquals(1,settings.getCatalog().getDefinition("player").getBuffDefinitions().size());
        assertEquals(0,settings.getCatalog().getDefinition("player")
                .getBuffDefinitions().get(0).getAmplifier());
        assertTrue(settings.getWarnings().size() >= 5);
        assertTrue(settings.getWarnings().toString().contains("count"));
        assertTrue(settings.getWarnings().toString().contains("NOT_A_REAL_EFFECT"));
        assertTrue(settings.getWarnings().toString().contains("player.buffs[2].enabled"));
        assertTrue(settings.getWarnings().toString().contains("vip.particles.type"));
    }

    @Test
    public void coloredParticlesSupportLegacyColorAndLocationParsing() {
        Map<String,Object> player = baseTitleMap();
        player.put("color","&a");
        player.put("particles",map(
                "enabled",Boolean.TRUE,
                "type","REDSTONE",
                "color","auto",
                "location","head",
                "count",Integer.valueOf(3)));
        Map<String,Object> vip = baseTitleMap();
        vip.put("color","&9");
        vip.put("particles",map(
                "enabled",Boolean.TRUE,
                "type","DUST",
                "color","\u00a79",
                "location","sky"));

        TitleSettings settings = TitleSettings.load(
                configWithFeatures(false,false,player,vip));
        ParticleDefinition autoParticle = settings.getCatalog().getDefinition("player")
                .getParticleDefinition();
        ParticleDefinition legacyParticle = settings.getCatalog().getDefinition("vip")
                .getParticleDefinition();

        assertNotNull(autoParticle);
        assertEquals("head",autoParticle.getLocation());
        assertTrue(autoParticle.isHeadLocation());
        assertEquals(new ParticleColor(85,255,85),autoParticle.getColor());
        assertNotNull(legacyParticle);
        assertEquals("feet",legacyParticle.getLocation());
        assertFalse(legacyParticle.isHeadLocation());
        assertEquals(new ParticleColor(85,85,255),legacyParticle.getColor());
        assertTrue(settings.getWarnings().toString().contains("vip.particles.location"));
    }

    @Test
    public void invalidParticleColorDisablesParticleWithWarning() {
        Map<String,Object> title = baseTitleMap();
        title.put("particles",map(
                "enabled",Boolean.TRUE,
                "type","DUST",
                "color","#GGGGGG"));
        Map<String,Object> invalidAuto = baseTitleMap();
        invalidAuto.put("color","not-a-color");
        invalidAuto.put("particles",map(
                "enabled",Boolean.TRUE,
                "type","DUST",
                "color","auto"));

        TitleSettings settings = TitleSettings.load(
                configWithFeatures(false,false,title,invalidAuto));

        assertNull(settings.getCatalog().getDefinition("player").getParticleDefinition());
        assertTrue(settings.getWarnings().toString().contains("player.particles.color"));
        ParticleDefinition fallback = settings.getCatalog().getDefinition("vip")
                .getParticleDefinition();
        assertNotNull(fallback);
        assertEquals(ParticleColorParser.WHITE,fallback.getColor());
        assertTrue(settings.getWarnings().toString().contains("vip.particles.color"));
    }

    private org.moboxmc.MoBoxGame.Lib.Config.Config configWithFeatures(boolean particles,
            boolean buffs,Map<String,Object> playerTitle,Map<String,Object> vipTitle) {
        Map<String,Object> root = map("config-version",Integer.valueOf(1));
        root.put("features",map(
                "particles",map("enabled",Boolean.valueOf(particles)),
                "buffs",map("enabled",Boolean.valueOf(buffs))));
        Map<String,Object> titleMap = new LinkedHashMap<String,Object>();
        titleMap.put("player",playerTitle == null ? baseTitleMap() : playerTitle);
        if (vipTitle != null) {
            titleMap.put("vip",vipTitle);
        }
        root.put("titles",titleMap);
        return new MapConfig(root);
    }

    private Map<String,Object> baseTitleMap() {
        return map(
                "display-name","玩家",
                "prefix","&a[玩家] ",
                "priority",Integer.valueOf(0),
                "always-unlocked",Boolean.TRUE,
                "material","WOOL",
                "data",Integer.valueOf(5));
    }

    private Map<String,Object> map(Object... pairs) {
        Map<String,Object> result = new LinkedHashMap<String,Object>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            result.put(String.valueOf(pairs[i]),pairs[i + 1]);
        }
        return result;
    }

    private YamlConfig config(String resource) throws Exception {
        URL url = getClass().getClassLoader().getResource(resource);
        assertNotNull("缺少资源：" + resource,url);
        return new YamlConfig(Paths.get(url.toURI()));
    }
}
