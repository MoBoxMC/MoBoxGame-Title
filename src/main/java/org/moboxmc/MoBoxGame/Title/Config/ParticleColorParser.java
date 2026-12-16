package org.moboxmc.MoBoxGame.Title.Config;

import java.util.Locale;

/**
 * 粒子颜色解析：支持 #RRGGBB、RRGGBB、&amp;/§ 传统颜色码和 auto。
 */
public final class ParticleColorParser {
    public static final ParticleColor WHITE = new ParticleColor(255,255,255);

    private ParticleColorParser() {
    }

    public static ParticleColor resolve(String configuredColor,String titleColor) {
        if (isAuto(configuredColor)) {
            return parse(titleColor);
        }
        return parse(configuredColor);
    }

    public static boolean isAuto(String configuredColor) {
        return configuredColor == null || configuredColor.trim().isEmpty()
                || "auto".equalsIgnoreCase(configuredColor.trim());
    }

    public static ParticleColor parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String text = value.trim();
        if (text.length() == 2 && (text.charAt(0) == '&' || text.charAt(0) == '\u00a7')) {
            return legacy(text.charAt(1));
        }
        if (text.startsWith("#")) {
            text = text.substring(1);
        }
        if (text.length() != 6 || !text.matches("[0-9A-Fa-f]{6}")) {
            return null;
        }
        int rgb;
        try {
            rgb = Integer.parseInt(text,16);
        } catch (NumberFormatException e) {
            return null;
        }
        return new ParticleColor((rgb >> 16) & 0xFF,(rgb >> 8) & 0xFF,rgb & 0xFF);
    }

    public static boolean isColorableType(String type) {
        if (type == null) {
            return false;
        }
        String normalized = type.trim().toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9_]+","_");
        return "DUST".equals(normalized) || "REDSTONE".equals(normalized)
                || "COLOURED_DUST".equals(normalized);
    }

    private static ParticleColor legacy(char code) {
        switch (Character.toLowerCase(code)) {
            case '0':
                return new ParticleColor(0,0,0);
            case '1':
                return new ParticleColor(0,0,170);
            case '2':
                return new ParticleColor(0,170,0);
            case '3':
                return new ParticleColor(0,170,170);
            case '4':
                return new ParticleColor(170,0,0);
            case '5':
                return new ParticleColor(170,0,170);
            case '6':
                return new ParticleColor(255,170,0);
            case '7':
                return new ParticleColor(170,170,170);
            case '8':
                return new ParticleColor(85,85,85);
            case '9':
                return new ParticleColor(85,85,255);
            case 'a':
                return new ParticleColor(85,255,85);
            case 'b':
                return new ParticleColor(85,255,255);
            case 'c':
                return new ParticleColor(255,85,85);
            case 'd':
                return new ParticleColor(255,85,255);
            case 'e':
                return new ParticleColor(255,255,85);
            case 'f':
                return new ParticleColor(255,255,255);
            default:
                return null;
        }
    }
}
