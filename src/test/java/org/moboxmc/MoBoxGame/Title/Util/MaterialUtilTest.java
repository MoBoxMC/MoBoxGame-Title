package org.moboxmc.MoBoxGame.Title.Util;

import org.bukkit.Material;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * 旧版材质名称到新版 Paper 材质的兼容映射测试。
 */
public class MaterialUtilTest {
    @Test
    public void legacyWoolDataMapsToModernColor() {
        assertEquals("YELLOW_WOOL",MaterialUtil.modernName("WOOL",4));
        assertEquals("LIGHT_GRAY_WOOL",MaterialUtil.modernName("wool",8));
    }

    @Test
    public void legacyGlassPaneDataMapsToModernColor() {
        assertEquals("LIGHT_GRAY_STAINED_GLASS_PANE",
                MaterialUtil.modernName("STAINED_GLASS_PANE",8));
        assertEquals("BLACK_STAINED_GLASS_PANE",
                MaterialUtil.modernName("STAINED_GLASS_PANE",15));
        assertEquals("RED_STAINED_GLASS_PANE",
                MaterialUtil.modernName("STAINED_GLASS_PANE",14));
    }

    @Test
    public void unknownMaterialUsesSafeFallback() {
        assertEquals(Material.PAPER,MaterialUtil.resolve("NOT_A_MATERIAL",Material.PAPER,0));
    }
}
