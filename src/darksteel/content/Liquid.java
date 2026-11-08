package darksteel.content;

import arc.graphics.Color;

/**
 * 本模组的液体内容统一在这里注册。
 * <p>
 * 液体内容名会自动加上模组名前缀，贴图放在 {@code assets/sprites/liquids/}，
 * 文件名与内容名一致（打包时同样加前缀）：
 * <pre>
 *   blood.png   血液
 * </pre>
 */
public final class Liquid {

    /** 血液：猩红喷口喷出的液体。 */
    public static mindustry.type.Liquid blood;

    private Liquid() {
    }

    public static void load() {
        blood = new mindustry.type.Liquid("blood", Color.valueOf("8c1225")) {{
            localizedName = "血液";
            // 比水更粘稠，不能当冷却液用
            viscosity = 0.85f;
            heatCapacity = 0.4f;
            temperature = 0.5f;
            flammability = 0f;
            coolant = false;
            barColor = Color.valueOf("a81c2c");
            // 凯利斯（heat = 0.8）上原值 0.65 会让血液一落地就蒸发；
            // 血液不该被星球热度直接烧干，保持原版默认上限（永不沸腾）
            boilPoint = 2f;
        }};
    }
}
