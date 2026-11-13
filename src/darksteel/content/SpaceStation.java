package darksteel.content;

import arc.math.geom.Mat3D;
import arc.scene.ui.layout.Table;
import arc.util.Log;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.gen.Building;
import mindustry.graphics.g3d.GenericMesh;
import mindustry.graphics.g3d.PlanetParams;
import mindustry.maps.planet.AsteroidGenerator;
import mindustry.type.Category;
import mindustry.type.Planet;
import mindustry.type.Sector;
import mindustry.world.Block;
import mindustry.world.meta.BuildVisibility;
import mindustry.world.meta.Env;

import static mindustry.Vars.*;

/**
 * 轨道空间站。
 * <p>
 * 「空间站终端」方块提供两个按钮：
 * <ul>
 *   <li>创建空间站：在当前星球的轨道上动态生成一个隐藏的 {@link Planet}，
 *       地图生成完全套用原版 {@link AsteroidGenerator}（500x500，核心在正中央），
 *       但不渲染星球本体（没有可见的外貌，星图上也看不到）。</li>
 *   <li>返回空间站：进入该星球唯一的区块；若之前在空间站存过档，会直接读档回去。</li>
 * </ul>
 * 空间站星球按「母星名-空间站」命名并注册进 content，下次启动游戏重新进入时
 * 重新按同名创建，旧的区块存档（按 星球名-区块id 保存）会自动接上。
 */
public final class SpaceStation {

    /** 空间站名后缀（星球全名 = 母星名 + 后缀）。 */
    private static final String SUFFIX = "-空间站";

    /** 什么都不画的网格：让空间站星球在 3D 渲染里完全隐形。 */
    private static final GenericMesh EMPTY_MESH = new GenericMesh() {
        @Override
        public void render(PlanetParams params, Mat3D projection, Mat3D transform) {
        }

        @Override
        public void dispose() {
        }
    };

    /** 空间站终端方块。 */
    public static Block stationTerminal;

    private SpaceStation() {
    }

    public static void load() {
        stationTerminal = new Block("空间站终端") {{
            localizedName = "空间站终端";
            description = "在本星球轨道上创建一个空间站，或返回已建成的空间站。";
            details = "空间站地图为 500x500，核心生成在正中央。";

            solid = true;
            destructible = true;
            configurable = true;
            update = false;
            size = 2;
            category = Category.effect;
            buildVisibility = BuildVisibility.shown;
            alwaysUnlocked = true;
            requirements = mindustry.type.ItemStack.empty;
            buildType = StationTerminalBuild::new;
        }};
    }

    // ---------------------------------------------------------------- 空间站星球

    /** 判断一个星球是否是空间站。 */
    public static boolean isStation(Planet planet) {
        return planet != null && planet.name.endsWith(SUFFIX);
    }

    /** 找某颗母星已有的空间站，没有则返回 null。 */
    public static Planet findStation(Planet parent) {
        if (parent == null) return null;
        return content.planets().find(p -> p.name.equals(parent.name + SUFFIX));
    }

    /** 找任意一个已存在的空间站（用于「返回空间站」）。 */
    public static Planet anyStation() {
        return content.planets().find(SpaceStation::isStation);
    }

    /**
     * 在母星轨道上创建空间站星球。
     * 地图生成套用原版小行星逻辑（{@link AsteroidGenerator}：500x500，核心在正中央），
     * 但网格全部换成空实现，星球本体与区块网格都不渲染。
     */
    public static Planet createStation(Planet parent) {
        Planet station = new Planet(parent.name + SUFFIX, parent, 0.2f, 1) {{
            localizedName = parent.localizedName + " · 轨道空间站";
            description = "环绕 " + parent.localizedName + " 运行的轨道空间站。";

            // 地图生成：直接套用小行星逻辑
            generator = new AsteroidGenerator();

            // 不显示小行星（或者说任何）外貌：本体/云层/区块网格全部为空
            meshLoader = () -> EMPTY_MESH;
            cloudMeshLoader = () -> null;
            gridMeshLoader = () -> null;
            visible = false;
            accessible = false;
            hasAtmosphere = false;
            bloom = false;
            updateLighting = false;

            alwaysUnlocked = true;
            clearSectorOnLose = false;
            allowSectorInvasion = false;
            allowLaunchToNumbered = false;
            allowLaunchSchematics = false;
            allowLaunchLoadout = false;
            defaultEnv = Env.space;
            defaultCore = Blocks.coreShard;

            ruleSetter = r -> {
                r.placeRangeCheck = false;
                r.hideSpawns = false;
            };
        }};

        // 运行时创建不会走 Content#init，这里手动补上区块信息的读取，
        // 让旧的区块存档（核心、仓库、波次进度）能接上
        for (Sector sector : station.sectors) {
            sector.loadInfo();
        }
        return station;
    }

    // ---------------------------------------------------------------- 按钮动作

    /** 「创建空间站」：在当前星球轨道上建站（已存在则直接进入），随后进入空间站。 */
    public static void createAndEnter() {
        Sector current = state.rules.sector;
        if (current == null) return;

        Planet parent = current.planet;
        if (isStation(parent)) {
            // 已经在空间站里了，直接把它当作要进入的目标
            enter(parent);
            return;
        }

        Planet station = findStation(parent);
        if (station == null) {
            station = createStation(parent);
            Log.info("已在 @ 轨道上创建空间站：@", parent.name, station.name);
        }
        enter(station);
    }

    /** 「返回空间站」：进入任意一个已存在的空间站。 */
    public static void enterStation() {
        Planet station = anyStation();
        if (station == null) {
            if (player != null) {
                player.sendMessage("[scarlet]还没有空间站，请先在星球上用「空间站终端」创建一个。");
            }
            return;
        }
        enter(station);
    }

    /** 进入空间站的第一个区块（有存档则读档）。 */
    private static void enter(Planet station) {
        if (station.sectors.isEmpty()) return;
        control.playSector(station.sectors.first());
    }

    // ---------------------------------------------------------------- 终端建筑

    /** 终端建筑：提供两个按钮的配置界面。 */
    public static class StationTerminalBuild extends Building {

        @Override
        public void buildConfiguration(Table table) {
            if (Vars.headless) return;

            table.center();
            table.defaults().padBottom(6f);

            table.button("创建空间站", () -> {
                try {
                    createAndEnter();
                } catch (Throwable e) {
                    Log.err(e);
                }
            }).size(220f, 52f).row();

            table.button("返回空间站", () -> {
                try {
                    enterStation();
                } catch (Throwable e) {
                    Log.err(e);
                }
            }).size(220f, 52f).row();
        }
    }
}
