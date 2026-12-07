package org.moboxmc.MoBoxGame.Title.Config;

import org.moboxmc.MoBoxGame.Lib.Config.Config;

/**
 * 菜单显示配置。
 */
public final class TitleMenuSettings {
    private final int size;
    private final int closeSlot;
    private final String closeMaterial;
    private final int closeData;
    private final boolean keepTitleMaterial;
    private final String unlockedFallbackMaterial;
    private final int unlockedFallbackData;
    private final String lockedMaterial;
    private final int lockedData;
    private final String selectedMaterial;
    private final int selectedData;

    private TitleMenuSettings(int size,int closeSlot,String closeMaterial,int closeData,
                              boolean keepTitleMaterial,String unlockedFallbackMaterial,int unlockedFallbackData,
                              String lockedMaterial,int lockedData,String selectedMaterial,int selectedData) {
        this.size = size;
        this.closeSlot = closeSlot;
        this.closeMaterial = closeMaterial;
        this.closeData = closeData;
        this.keepTitleMaterial = keepTitleMaterial;
        this.unlockedFallbackMaterial = unlockedFallbackMaterial;
        this.unlockedFallbackData = unlockedFallbackData;
        this.lockedMaterial = lockedMaterial;
        this.lockedData = lockedData;
        this.selectedMaterial = selectedMaterial;
        this.selectedData = selectedData;
    }

    public static TitleMenuSettings load(Config config) {
        int size = config.getInt("menu.size",54);
        if (size < 9 || size > 54 || size % 9 != 0) {
            throw new IllegalArgumentException("menu.size 必须是 9-54 之间且为 9 的倍数");
        }
        int closeSlot = config.getInt("menu.close-slot",size - 5);
        if (closeSlot < 0 || closeSlot >= size) {
            throw new IllegalArgumentException("menu.close-slot 必须位于 0 到 " + (size - 1));
        }
        return new TitleMenuSettings(
                size,closeSlot,
                config.getString("menu.close-material","BARRIER").trim(),
                Math.max(0,config.getInt("menu.close-data",0)),
                config.getBoolean("menu.keep-title-material",true),
                config.getString("menu.unlocked-fallback-material","PAPER").trim(),
                Math.max(0,config.getInt("menu.unlocked-fallback-data",0)),
                config.getString("menu.locked-material","STAINED_GLASS_PANE").trim(),
                Math.max(0,config.getInt("menu.locked-data",8)),
                config.getString("menu.selected-material","EMERALD").trim(),
                Math.max(0,config.getInt("menu.selected-data",0))
        );
    }

    public int getSize() {
        return size;
    }

    public int getCloseSlot() {
        return closeSlot;
    }

    public String getCloseMaterial() {
        return closeMaterial;
    }

    public int getCloseData() {
        return closeData;
    }

    public boolean isKeepTitleMaterial() {
        return keepTitleMaterial;
    }

    public String getUnlockedFallbackMaterial() {
        return unlockedFallbackMaterial;
    }

    public int getUnlockedFallbackData() {
        return unlockedFallbackData;
    }

    public String getLockedMaterial() {
        return lockedMaterial;
    }

    public int getLockedData() {
        return lockedData;
    }

    public String getSelectedMaterial() {
        return selectedMaterial;
    }

    public int getSelectedData() {
        return selectedData;
    }
}