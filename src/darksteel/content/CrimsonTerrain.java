package darksteel.content;

import arc.graphics.g2d.Fill;
import mindustry.entities.Effect;
import mindustry.world.blocks.environment.Floor;
import mindustry.world.blocks.environment.StaticWall;
import mindustry.world.blocks.environment.SteamVent;
import mindustry.world.meta.Attribute;

import static arc.graphics.g2d.Draw.alpha;
import static arc.graphics.g2d.Draw.color;
import static arc.math.Angles.randLenVectors;

/**
 * 猩红系地形方块。
 * <p>
 * 贴图放在 {@code assets/sprites/blocks/environment/}，文件名必须等于
 * 方块名 + 变体序号（Mindustry 用 {@code name + (i + 1)} 查找变体贴图）：
 * <pre>
 *   crimson-wall1 ~ 3   猩红墙（3 变体）
 *   crimson-floor1      猩红地板（1 变体）
 *   crimson-vent1 ~ 2   猩红喷口（2 变体，3x3 大贴图）
 * </pre>
 * 内容名会被自动加上模组名前缀（玄钢重工-），贴图打包时同样加前缀，两边正好对上。
 */
public final class CrimsonTerrain {

    /** 猩红地板：只有一种贴图。 */
    public static Floor crimsonFloor;
    /** 猩红墙：3 种随机变体。 */
    public static StaticWall crimsonWall;
    /** 猩红喷口：2 种随机变体，铺满 3x3 时整体绘制并喷出血液。 */
    public static SteamVent crimsonVent;

    /**
     * 猩红属性：只有猩红喷口带有它。
     * <p>
     * 血液冷凝器用这个属性而不是原版的 {@link Attribute#steam} 取热，
     * 所以放在普通蒸汽喷口上时求和为 0，效率也为 0，且放不下去。
     * 内容加载时先于 JSON 方块注册，JSON 里写 {@code "attribute": "crimson"} 即可引用。
     */
    public static final Attribute crimson = Attribute.exists("crimson")
            ? Attribute.get("crimson") : Attribute.add("crimson");

    /** 喷口喷出的血滴：用血液自身的颜色绘制，比蒸汽效果更接近液体。 */
    private static final Effect bloodSpray = new Effect(110f, e -> {
        color(e.color);
        alpha(e.fslope() * 0.9f);

        randLenVectors(e.id, 5, 2f + e.finpow() * 10f, (x, y) -> {
            // 血滴随寿命稍微下落，看起来像是被喷出来又落回去
            float fall = e.finpow() * 3f;
            Fill.circle(e.x + x, e.y + y - fall, 0.6f + (1f - e.fin()) * 2.4f);
        });
    });

    private CrimsonTerrain() {
    }

    public static void load() {
        crimsonFloor = new Floor("crimson-floor", 1) {{
            localizedName = "猩红地板";
        }};

        crimsonWall = new StaticWall("crimson-wall") {{
            localizedName = "猩红墙";
            variants = 3;
        }};

        crimsonVent = new SteamVent("crimson-vent") {{
            localizedName = "猩红喷口";
            variants = 2;
            // 喷口画在地板上，两者共用一个混合组，边缘不会互相描边
            parent = blendGroup = crimsonFloor;
            attributes.set(Attribute.steam, 1f);
            // 血液冷凝器只认这个属性，普通蒸汽喷口上没有
            attributes.set(crimson, 1f);
            // 喷出的是血液而不是蒸汽
            effect = bloodSpray;
            effectColor = Liquid.blood.color;
        }};

        // 地板的配套墙体（地图生成/编辑器里成对使用）
        crimsonFloor.wall = crimsonWall;
    }
}
