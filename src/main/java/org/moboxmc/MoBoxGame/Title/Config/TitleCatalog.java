package org.moboxmc.MoBoxGame.Title.Config;

import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.moboxmc.MoBoxGame.Title.API.TitleView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 头衔定义目录，按优先级从高到低排序。
 */
public final class TitleCatalog {
    private final Map<String,TitleDefinition> definitions;
    private final List<TitleDefinition> ordered;
    private final Map<String,TitleView> views;
    private final String defaultTitleId;

    private TitleCatalog(Map<String,TitleDefinition> definitions,List<TitleDefinition> ordered,
                         String defaultTitleId) {
        this.definitions = Collections.unmodifiableMap(definitions);
        this.ordered = Collections.unmodifiableList(ordered);
        this.views = createViews(ordered);
        this.defaultTitleId = defaultTitleId;
    }

    public static TitleCatalog fromConfig(Config config) {
        return fromConfig(config,new ArrayList<String>());
    }

    public static TitleCatalog fromConfig(Config config,List<String> warnings) {
        if (warnings == null) {
            warnings = new ArrayList<String>();
        }
        Object raw = config.get("titles");
        if (!(raw instanceof Map)) {
            throw new IllegalArgumentException("config.yml 缺少 titles 映射");
        }
        Map<String,TitleDefinition> parsed = new LinkedHashMap<String,TitleDefinition>();
        for (Map.Entry<?,?> entry : ((Map<?,?>) raw).entrySet()) {
            String id = String.valueOf(entry.getKey()).trim();
            if (!id.matches("[A-Za-z0-9_-]{1,32}")) {
                throw new IllegalArgumentException("头衔 ID 只能包含字母、数字、下划线和短横线，最长 32 个字符：" + id);
            }
            if (!(entry.getValue() instanceof Map)) {
                throw new IllegalArgumentException("头衔节点必须是映射：" + id);
            }
            Config section = new MapConfig(toStringMap((Map<?,?>) entry.getValue()));
            String displayName = section.getString("display-name",id);
            String color = section.getString("color","");
            String prefix = section.getString("prefix",color + displayName);
            ParticleDefinition particle = TitleFeatureParser.parseParticle(id,section,warnings);
            List<BuffDefinition> buffs = TitleFeatureParser.parseBuffs(id,section,warnings);
            TitleDefinition definition = new TitleDefinition(
                    id,displayName,prefix,color,
                    section.getString("group",""),
                    section.getString("permission",""),
                    section.getInt("priority",0),
                    section.getBoolean("always-unlocked",false),
                    section.getString("source","配置文件"),
                    section.getString("material","PAPER"),
                    section.getInt("data",0),
                    particle,
                    buffs
            );
            parsed.put(id,definition);
        }
        if (parsed.isEmpty()) {
            throw new IllegalArgumentException("config.yml 至少需要定义一个头衔");
        }
        String defaultId = config.getString("default-title","player").trim();
        if (!parsed.containsKey(defaultId)) {
            throw new IllegalArgumentException("default-title 不存在：" + defaultId);
        }
        if (!parsed.get(defaultId).isAlwaysUnlocked()) {
            throw new IllegalArgumentException("default-title 必须设置 always-unlocked: true：" + defaultId);
        }
        List<TitleDefinition> ordered = new ArrayList<TitleDefinition>(parsed.values());
        Collections.sort(ordered,new Comparator<TitleDefinition>() {
            @Override
            public int compare(TitleDefinition left,TitleDefinition right) {
                int priority = Integer.compare(right.getPriority(),left.getPriority());
                if (priority != 0) {
                    return priority;
                }
                return left.getId().compareTo(right.getId());
            }
        });
        return new TitleCatalog(parsed,ordered,defaultId);
    }

    static Map<String,Object> toStringMap(Map<?,?> source) {
        Map<String,Object> result = new LinkedHashMap<String,Object>();
        for (Map.Entry<?,?> entry : source.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map) {
                value = toStringMap((Map<?,?>) value);
            }
            result.put(String.valueOf(entry.getKey()),value);
        }
        return result;
    }

    private static Map<String,TitleView> createViews(List<TitleDefinition> definitions) {
        Map<String,TitleView> result = new LinkedHashMap<String,TitleView>();
        for (TitleDefinition definition : definitions) {
            result.put(definition.getId(),toView(definition));
        }
        return Collections.unmodifiableMap(result);
    }

    public static TitleView toView(TitleDefinition definition) {
        return new TitleView(definition.getId(),definition.getDisplayName(),
                definition.getColoredPrefix(),definition.getColor(),definition.getSource(),
                definition.getPriority(),definition.getGroup(),definition.getPermission(),
                definition.isAlwaysUnlocked());
    }

    public TitleDefinition getDefinition(String id) {
        return definitions.get(id);
    }

    public TitleView getView(String id) {
        return views.get(id);
    }

    public List<TitleDefinition> asList() {
        return ordered;
    }

    public List<TitleView> asViews() {
        return Collections.unmodifiableList(new ArrayList<TitleView>(views.values()));
    }

    public TitleDefinition getDefaultTitle() {
        return definitions.get(defaultTitleId);
    }

    public String getDefaultTitleId() {
        return defaultTitleId;
    }

    public boolean hasParticleDefinitions() {
        for (TitleDefinition definition : ordered) {
            if (definition.hasParticleDefinition()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasBuffDefinitions() {
        for (TitleDefinition definition : ordered) {
            if (definition.hasBuffDefinitions()) {
                return true;
            }
        }
        return false;
    }

    public boolean contains(String id) {
        return definitions.containsKey(id);
    }
}
