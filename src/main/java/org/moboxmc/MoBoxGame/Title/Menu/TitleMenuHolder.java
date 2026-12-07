package org.moboxmc.MoBoxGame.Title.Menu;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 头衔菜单标识与槽位映射。
 */
public final class TitleMenuHolder implements InventoryHolder {
    private final Map<Integer,String> slotTitles;
    private Inventory inventory;

    public TitleMenuHolder(Map<Integer,String> slotTitles) {
        this.slotTitles = Collections.unmodifiableMap(new LinkedHashMap<Integer,String>(slotTitles));
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public String getTitleId(int slot) {
        return slotTitles.get(Integer.valueOf(slot));
    }
}