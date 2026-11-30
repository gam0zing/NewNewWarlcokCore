package com.gam0zing.newnew_warlock_core.mob.config;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * 配置注释里显示的名称。
 * <p>按注册名拼出翻译键（{@code biome.<命名空间>.<路径>}、{@code entity.<命名空间>.<路径>}、
 * {@code dimension.<命名空间>.<路径>}），取当前客户端语言的名称：原版条目来自原版语言文件，
 * 模组条目来自各模组自己的语言文件。</p>
 * <p>专用服务端没有客户端语言，只能拿到原版 en_us 的内建翻译，模组条目会原样返回翻译键；
 * 此时返回 {@code null}，由调用方回退到内置别名表或注册名路径。</p>
 */
final class ConfigTranslation {

    private ConfigTranslation() {}

    /** 群系名称；没有对应翻译时返回 null。 */
    @Nullable
    static String biome(Identifier id) {
        return lookup("biome", id);
    }

    /** 生物名称；没有对应翻译时返回 null。 */
    @Nullable
    static String entity(Identifier id) {
        return lookup("entity", id);
    }

    /** 维度名称；没有对应翻译时返回 null。 */
    @Nullable
    static String dimension(Identifier id) {
        return lookup("dimension", id);
    }

    /**
     * 维度注释里显示的名称：优先用当前语言的翻译，其次原版内置名，最后回退完整注册名。
     * <p>返回完整注册名表示没有可用名称，调用方据此省略名称部分。</p>
     */
    static String dimensionLabel(Identifier id) {
        String translated = dimension(id);
        if (translated == null) {
            translated = unboundDimension(id);
        }
        if (translated != null) {
            return translated;
        }
        return switch (id.toString()) {
            case "minecraft:overworld" -> "主世界";
            case "minecraft:the_nether" -> "下界";
            case "minecraft:the_end" -> "末地";
            default -> id.toString();
        };
    }

    /**
     * Unbound 的维度名不放在 {@code dimension.*} 下，而是在天体/世界相关的自定义键里，
     * 按 {@code space.unbound.<路径>}、{@code space.unbound.body.<路径>}、
     * {@code gear.unbound.world.<路径>} 依次查找；其它命名空间不套用这套规则。
     */
    @Nullable
    private static String unboundDimension(Identifier id) {
        if (!"unbound".equals(id.getNamespace())) {
            return null;
        }
        String path = id.getPath();
        for (String key : List.of("space.unbound." + path, "space.unbound.body." + path,
            "gear.unbound.world." + path)) {
            String value = translate(key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    @Nullable
    private static String lookup(String category, Identifier id) {
        return translate(category + "." + id.getNamespace() + "." + id.getPath());
    }

    @Nullable
    private static String translate(String key) {
        String value = Component.translatable(key).getString();
        return value.isBlank() || value.equals(key) ? null : value;
    }
}
