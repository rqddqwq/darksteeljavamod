package darksteel.content;

import arc.graphics.Color;
import arc.struct.Seq;
import mindustry.Vars;
import mindustry.content.Planets;
import mindustry.game.Team;
import mindustry.graphics.g3d.HexMesh;
import mindustry.graphics.g3d.HexSkyMesh;
import mindustry.graphics.g3d.MultiMesh;
import mindustry.type.Planet;
import mindustry.world.meta.Env;
import darksteel.world.planets.FleshPlanetGenerator;

/**
 * 血肉主题的小星球——血髓星。
 * <p>
 * 它围绕 JS 脚本里定义的「凯利斯」（{@code assets/scripts/planets/凯利斯.js}）运行。
 * 脚本内容先于 Java 内容加载（{@code mods.loadScripts()} 在 {@code loadContent()} 之前），
 * 所以这里可以按名字找到凯利斯。找不到时退回太阳，保证星球仍然会出现在星图上。
 * <p>
 * 星球半径只有 0.45（凯利斯为 1），是颗明显偏小的卫星。
 */
public final class FleshPlanet {

    /** 母星在脚本里的名字。模组内容名会被加上「玄钢重工-」前缀，所以用后缀匹配。 */
    private static final String PARENT_NAME = "凯利斯";

    /** 血髓星。 */
    public static Planet bloodMarrow;

    private FleshPlanet() {
    }

    public static void load() {
        Planet kaelis = findKaelis();
        Planet parent = kaelis != null ? kaelis : Planets.sun;

        Planet planet = new Planet("blood-marrow", parent, 0.45f, 2) {{
            localizedName = "血髓星";
            description = "血肉凝成的猩红小星球，表面布满缓缓搏动的血管与肉瘤。";
            generator = new FleshPlanetGenerator();

            // 星球本体：猩红血肉色的低多边形球
            meshLoader = () -> new HexMesh(this, 6);
            // 两层血雾云
            cloudMeshLoader = () -> new MultiMesh(
                    new HexSkyMesh(this, 2, 0.12f, 0.16f, 5, Color.valueOf("4a0912").a(0.65f), 2, 0.45f, 1.1f, 0.42f),
                    new HexSkyMesh(this, 13, 7f, 0.22f, 5, Color.valueOf("8c1225").a(0.55f), 3, 0.5f, 1.6f, 0.47f)
            );

            alwaysUnlocked = accessible = visible = true;
            hasAtmosphere = true;
            atmosphereColor = Color.valueOf("8c1225");
            atmosphereRadIn = 0.02f;
            atmosphereRadOut = 0.24f;
            landCloudColor = Color.valueOf("8c1225").a(0.6f);
            iconColor = Color.valueOf("b3263a");

            // 潮汐锁定：一面永远朝向凯利斯
            tidalLock = true;
            rotateTime = 60f * 60f;
            orbitTime = 60f * 60f * 3f;

            clearSectorOnLose = true;
            startSector = 0;
            allowLaunchToNumbered = true;

            // 战役星球需要的开关：allowWaves 默认是 false，
            // 为 false 时 SectorInfo.write() 会把 winWave 清零，守到第几波就没意义了
            allowWaves = true;
            allowLaunchLoadout = true;
            allowLaunchSchematics = true;
            allowSectorInvasion = true;
            ruleSetter = r -> {
                r.waveTeam = Team.crux;
                r.placeRangeCheck = false;
                // 生成器放了 spawn 地板，但战役里不把它们画出来
                r.hideSpawns = true;
                r.coreDestroyClear = true;
            };

            // 大气里有孢子与氧气，但没有水
            defaultEnv = Env.terrestrial | Env.spores | Env.oxygen;
        }};

        // 把轨道压到凯利斯表面之外一点，避免和「星环」的轨道（约 13）重叠
        if (kaelis != null) {
            planet.orbitRadius = kaelis.radius * 2.6f + planet.totalRadius;
        }
        // 轨道半径改过之后要重算母星的总半径
        parent.updateTotalRadius();

        bloodMarrow = planet;
    }

    /** 在已注册的星球里按内部名或本地化名找凯利斯。 */
    private static Planet findKaelis() {
        Seq<Planet> planets = Vars.content.planets();
        for (Planet planet : planets) {
            String name = planet.name;
            if (name != null && (name.equals(PARENT_NAME) || name.endsWith("-" + PARENT_NAME))) {
                return planet;
            }
            if (PARENT_NAME.equals(planet.localizedName)) {
                return planet;
            }
        }
        return null;
    }
}
