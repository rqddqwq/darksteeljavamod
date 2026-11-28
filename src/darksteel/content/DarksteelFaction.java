package darksteel.content;

import arc.graphics.Color;
import mindustry.game.Team;

/**
 * 自定义阵营：玄钢远征军。
 * <p>
 * 一个独立的敌对 {@link Team}，用 Mindustry 阵营 id 里预留的空位注册，
 * 拥有专属的 3 色调色板。它不占用战役默认的 crux 位置，
 * 适合作为某个星球/战役的专属敌对方（例如配合 {@code FleshPlanet} 或 {@code BlackHolePlanet}）。
 * <p>
 * 实现要点：
 * <ul>
 *   <li>{@link Team} 的构造器是 protected，所以必须用一个子类来调用 {@code super(...)}。</li>
 *   <li>Mindustry 启动时已经把 id 7~255 的「占位」队伍都建好了（team#7 ~ team#255）。
 *       {@code Team.all[id]} 只是默认值，用这个 id new 一个新队伍会覆盖它；
 *       由于没有任何逻辑依赖占位队伍对象本身，覆盖是安全的。</li>
 *   <li>{@code TeamRules.get(team)} 与 {@code Teams.get(team)} 都是按 {@code team.id} 懒创建的，
 *       所以新队伍自动获得自己的规则和队伍数据，无需额外注册。</li>
 *   <li>{@link #load()} 必须在内容加载阶段（{@code loadContent()}）调用，
 *       保证在规则/队伍数据被查询之前完成替换。</li>
 * </ul>
 */
public final class DarksteelFaction {

    /** 阵营内部名（bundle key 会用 team.&lt;name&gt;.name）。 */
    public static final String NAME = "darksteel-legion";

    /** 使用的阵营 id。7 是第一个被占位队伍占用的 id，用它即可；也可换成其他空位。 */
    public static final int ID = 7;

    /** 玄钢远征军。 */
    public static Team legion;

    private DarksteelFaction() {
    }

    /** 注册阵营，替换掉 id=ID 的占位队伍。必须在内容加载阶段调用。 */
    public static void load() {
        legion = new LegionTeam(ID, NAME,
                Color.valueOf("8fd0ff"),   // 主色：冷钢蓝
                Color.valueOf("aee3ff"),   // 亮部
                Color.valueOf("5a8fd0"),   // 中调
                Color.valueOf("2c4a78")    // 暗部
        );
    }

    /** 必须的 Team 子类：用于访问 protected 构造器。 */
    private static final class LegionTeam extends Team {
        private LegionTeam(int id, String name, Color color, Color pal1, Color pal2, Color pal3) {
            super(id, name, color, pal1, pal2, pal3);
        }
    }
}
