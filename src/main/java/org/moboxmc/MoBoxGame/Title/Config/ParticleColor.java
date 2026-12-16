package org.moboxmc.MoBoxGame.Title.Config;

import java.util.Locale;

/**
 * 粒子颜色快照，使用 0-255 RGB 通道。
 */
public final class ParticleColor {
    private final int red;
    private final int green;
    private final int blue;

    public ParticleColor(int red,int green,int blue) {
        this.red = clamp(red);
        this.green = clamp(green);
        this.blue = clamp(blue);
    }

    private static int clamp(int value) {
        return Math.max(0,Math.min(255,value));
    }

    public int getRed() {
        return red;
    }

    public int getGreen() {
        return green;
    }

    public int getBlue() {
        return blue;
    }

    public int getRgb() {
        return (red << 16) | (green << 8) | blue;
    }

    public String toHex() {
        return String.format(Locale.ROOT,"#%02X%02X%02X",Integer.valueOf(red),Integer.valueOf(green),
                Integer.valueOf(blue));
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ParticleColor)) {
            return false;
        }
        ParticleColor color = (ParticleColor) other;
        return red == color.red && green == color.green && blue == color.blue;
    }

    @Override
    public int hashCode() {
        return getRgb();
    }

    @Override
    public String toString() {
        return toHex();
    }
}
