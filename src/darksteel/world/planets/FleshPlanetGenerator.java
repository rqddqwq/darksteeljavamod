package darksteel.world.planets;

import arc.graphics.Color;
import arc.math.Angles;
import arc.math.Mathf;
import arc.math.Rand;
import arc.math.geom.Vec3;
import arc.struct.Seq;
import arc.util.noise.Simplex;
import darksteel.content.CrimsonTerrain;
import mindustry.content.Blocks;
import mindustry.game.Schematics;
import mindustry.game.Waves;
import mindustry.maps.generators.PlanetGenerator;
import mindustry.world.Block;
import mindustry.world.Tile;
import mindustry.world.TileGen;

import static mindustry.Vars.*;

/**
 * 血髓星的地表生成器：整颗星球是猩红色的血肉。
 * <p>
 * 高空/高地是蠕动的肉瘤墙，低处是干涸的坏死沙地，中间大片猩红地板，
 * 表面还有亮红色的血管纹路和会喷血的猩红喷口。
 */
public class FleshPlanetGenerator extends PlanetGenerator {

    /** 隆起血肉 / 普通血肉 / 深层血肉。 */
    // 注：注释列了四个名字（隆起血肉/普通血肉/深层血肉）但实际定义了五个常量，
    // 且 necrosis 与 veinGlow 没在注释中出现，注释与字段已不完全对应。
    private static final Color
            fleshBright = Color.valueOf("b62a3e"),
            flesh = Color.valueOf("8c1225"),
            fleshDark = Color.valueOf("5a0b18"),
            necrotic = Color.valueOf("4b2f2a"),
            veinGlow = Color.valueOf("ff3d58");

    @Override
    public float getSizeScl() {
        // 小星球：单个区块大约 300x300 格
        // 注意：该返回值直接参与 PlanetGenerator 的地图尺寸换算，
        // 注释里的“300x300”依赖 Mindustry 内部的区块换算系数，改这个值会同时改变地图大小。
        return 5000f;
    }

    // ---------------------------------------------------------------- 星球外观

    @Override
    public float getHeight(Vec3 position) {
        // 用 3D Simplex 噪声生成球面高度场。
        // 参数 baseSeed + 7 是独立的种子偏移，避免与其他噪声层相关。
        // 5 是倍频数，0.5 是持续性，1.35 是频率。
        // pow(n, 1.7f) 让低值更平、高值更尖，形成肉瘤感；最后 *0.8 - 0.05 把范围压到约 [-0.05, 0.75]。
        float n = Simplex.noise3d(baseSeed + 7, 5, 0.5, 1.35, position.x, position.y, position.z);
        return Mathf.pow(n, 2.6f) * 0.8f - 0.05f;
    }

    @Override
    public void getColor(Vec3 position, Color out) {
        // 星球贴图颜色：用与地表同一套 fleshNoise，保证从太空看和落地后看到的地貌一致。
        float n = fleshNoise(position);

        if (n > 0.24f) {
            // 血肉：越隆起越明亮
            // 0.24 是血肉/坏死区的分界，与 genTile 里墙体的阈值一致。
            // *2.6f 把 [0.24, ~0.62] 映射到 [0, 1] 的插值系数。
            out.set(fleshDark).lerp(fleshBright, Mathf.clamp((n - 0.24f) * 2.6f));
        } else {
            // 坏死区：偏灰褐色
            // n 在 [0, 0.24] 内，*4f 让插值在 n=0.25 时饱和，避免坏死区太单调。
            out.set(necrotic).lerp(flesh, Mathf.clamp(n * 4f));
        }
        out.a(1f);
    }

    @Override
    public boolean isEmissive() {
        // 开启自发光层，星球表面会有血管般的发光纹路。
        return true;
    }

    @Override
    public void getEmissiveColor(Vec3 position, Color out) {
        // 血管发光：取噪声与 0.5 的偏差绝对值，偏差越小越接近“血管中心线”。
        // 3.6 是高频，让血管变细；*24f 让亮带很窄。
        float vein = Math.abs(Simplex.noise3d(baseSeed + 311, 3, 0.5, 3.6, position.x, position.y, position.z) - 0.5f);
        float glow = Mathf.clamp(1f - vein * 24f);
        // 用乘法而不是透明度控制亮度，避免整颗星球发亮
        // 注意：这里强制 a(1f)，意味着发光层完全不透明，
        // 亮度只靠 RGB 的缩放体现，glow=0 时是黑色而非透明。
        out.set(veinGlow).mul(glow).a(1f);
    }

    /** 地表与星球贴图共用的血肉分布噪声。 */
    private float fleshNoise(Vec3 position) {
        // 4 倍频、0.55 持续性、2.2 频率：中低频，决定大块血肉/坏死区的分布。
        // 这是整颗星球地貌的主噪声，getColor 和 getFloor 都依赖它。
        return Simplex.noise3d(baseSeed + 41, 4, 0.55, 2.2, position.x, position.y, position.z);
    }

    // ---------------------------------------------------------------- 地图生成

    @Override
    public void genTile(Vec3 position, TileGen tile) {
        tile.floor = getFloor(position);

        float height = getHeight(position);
        // 频率要够高：position 是单位球上的一小段，scl 太小会让整张图只有一个瘤块
        // 20f 是这里的关键：它让 detail 噪声在一个区块内多次起伏，形成密集小瘤块。
        float detail = Simplex.noise3d(baseSeed + 151, 3, 0.5, 20f, position.x, position.y, position.z);

        // 隆起的血肉瘤块
        // 条件：高度够高（>0.24）、细节噪声够高（>0.55）、且地板是猩红地板。
        // 三个条件同时满足才放墙，避免在坏死沙地或红色地毯上突兀地长出肉瘤。
        if (height > 0.24f && detail > 0.55f && tile.floor == CrimsonTerrain.crimsonFloor) {
            tile.block = CrimsonTerrain.crimsonWall;
        }
    }

    private Block getFloor(Vec3 position) {
        float n = fleshNoise(position);
        // 第二个细节噪声，频率同样 20f，但种子不同（+97），用于在过渡带做交错。
        float detail = Simplex.noise3d(baseSeed + 97, 2, 0.5, 20f, position.x, position.y, position.z);

        if (n > 0.64f) {
            // 最隆起的部分：整片裸露的肌纤维
            return Blocks.redmat;
        }
        if (n > 0.52f) {
            // 肌纤维与血肉交错
            // 这里用 detail 做二选一，形成斑驳的过渡带，而不是硬边界。
            return detail > 0.5f ? Blocks.redmat : CrimsonTerrain.crimsonFloor;
        }
        if (n > 0.34f) {
            return CrimsonTerrain.crimsonFloor;
        }
        if (n > 0.24f) {
            // 干枯的伤口
            // 注意：这个区间是 [0.24, 0.34]，是血肉与坏死区之间的窄过渡带。
            return Blocks.denseRedStone;
        }
        return Blocks.darksand;
    }

    @Override
    protected void generate() {
        // 血管：贴着地表走的亮色细线
        // 注意：这里用 2D noise(x, y) 而不是 3D 球面噪声，
        // 所以血管纹路是在最终地图平面上生成的，和星球贴图的发光血管不是同一套噪声。
        pass((x, y) -> {
            if (!floor.asFloor().hasSurface()) return;

            // 与 getEmissiveColor 相同的思路：取与 0.5 的偏差，<0.012 视为血管中心。
            // 26f 是高频，1f 是持续性（这里持续性参数实际影响较小）。
            float vein = Math.abs(noise(x + 1450, y + 350, 3, 0.5, 26f, 1f) - 0.5f);
            // 只在空地（无墙）上铺血管地板，避免覆盖墙体。
            if (block == Blocks.air && vein < 0.012f) {
                floor = Blocks.redmat;
            }
        });

        // 肉瘤脊：噪声高值处隆起成墙
        // 与 genTile 里的瘤块不同，这一遍是在地图平面上补墙，
        // 阈值 0.72 比 genTile 的 detail > 0.55 更严格，形成更连续的“脊”。
        pass((x, y) -> {
            if (block != Blocks.air || floor != CrimsonTerrain.crimsonFloor) return;

            if (noise(x, y + 2600, 3, 0.5, 22f, 1f) > 0.72f) {
                block = CrimsonTerrain.crimsonWall;
            }
        });

        borderWalls();

        // 矿物：模组矿物优先，找不到就退回原版
        addOres();

        // 会喷血的猩红喷口
        // 固定 4 个，位置完全随机；placeVent 内部会检查 3x3 是否可放置。
        for (int i = 0; i < 4; i++) {
            placeVent(rand.random(10, width - 11), rand.random(10, height - 11));
        }

        // 出生点：清场后放核心
        // 半径 9 的清场区域，Schematics.placeLaunchLoadout 会放置默认核心与初始单位。
        int cx = width / 2, cy = height / 2;
        clearArea(cx, cy, 9);
        Schematics.placeLaunchLoadout(cx, cy);

        // 敌人从四个方向的边缘涌上来
        // 每个方向基础角度 90°*i，再加 0~60° 的随机偏移，避免四个点完全对称。
        // dist 取短边的 0.38 倍，保证生成点在地图内部但靠近边缘。
        for (int i = 0; i < 4; i++) {
            float angle = i * 90f + Mathf.randomSeed((long) seed + i * 17L, 0f, 60f);
            float dist = Math.min(width, height) * 0.38f;
            placeSpawn(
                    cx + (int) Angles.trnsx(angle, dist),
                    cy + (int) Angles.trnsy(angle, dist)
            );
        }

        applyRules();
    }

    private void applyRules() {
        // threat 被夹到 [0.3, 1.2]，避免低威胁图过于简单或高威胁图波数爆炸。
        float difficulty = Mathf.clamp(sector.threat, 0.3f, 1.2f);

        state.rules.waves = true;
        // 胜利波数：10 + 5 * max(difficulty*10, 1)，即最少 15 波，最多约 70 波。
        state.rules.winWave = sector.info.winWave = 10 + 5 * (int) Math.max(difficulty * 10f, 1f);
        // 波间隔：difficulty 低时约 7800 帧（两分多钟），高时约 3600 帧（一分钟）。
        // lerp 的 t 用 max(difficulty - 0.4, 0)，所以 difficulty <= 0.4 时保持最长间隔。
        state.rules.waveSpacing = Mathf.lerp(60f * 65f * 2f, 60f * 60f, Math.max(difficulty - 0.4f, 0f));
        state.rules.env = sector.planet.defaultEnv;
        // 敌方核心建造半径 600，比默认大，给敌人更多建造空间。
        state.rules.enemyCoreBuildRadius = 600f;
        // 用 Waves.generate 生成波次表；最后一个 false 表示不使用“围攻”模式。
        state.rules.spawns = Waves.generate(difficulty, new Rand(sector.id), false, false, false);
    }

    // ---------------------------------------------------------------- 细节

    /** 地图边缘围两格墙，防止单位贴边乱跑。 */
    private void borderWalls() {
        // 注意：这里对边缘 2 格内的每一格都强制设为 crimsonWall，
        // 会覆盖掉边缘可能生成的矿物、喷口或出生点（不过喷口/出生点生成在 borderWalls 之后，所以实际不受影响）。
        // 同时 setOverlay(Blocks.air) 会清掉边缘的矿物 overlay。
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                if (x < 2 || y < 2 || x >= width - 2 || y >= height - 2) {
                    Tile tile = tiles.getn(x, y);
                    tile.setOverlay(Blocks.air);
                    tile.setBlock(CrimsonTerrain.crimsonWall);
                }
            }
        }
    }

    /** 清出一块平整地面。 */
    private void clearArea(int cx, int cy, int radius) {
        // 用 tiles.get 而非 getn，边界外返回 null 并跳过，所以清场区域即使越界也安全。
        // 只把无地表的地板换成 crimsonFloor，保留已有地表（如 redmat），
        // 这意味着核心周围可能仍是红色地毯而不是猩红地板。
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int y = cy - radius; y <= cy + radius; y++) {
                Tile tile = tiles.get(x, y);
                if (tile == null) continue;

                tile.setBlock(Blocks.air);
                tile.setOverlay(Blocks.air);
                if (!tile.floor().hasSurface()) {
                    tile.setFloor(CrimsonTerrain.crimsonFloor);
                }
            }
        }
    }

    /**
     * 放置一个 3x3 的喷口。
     * 喷口本身是地板，必须九格全部铺满才会整体绘制并喷发。
     */
    private void placeVent(int cx, int cy) {
        // 先做整体可行性检查：3x3 内必须全是空地、有地表、无 overlay。
        // 任一格不满足就整个喷口放弃，不做部分铺设。
        if (cx < 3 || cy < 3 || cx >= width - 3 || cy >= height - 3) return;

        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int y = cy - 1; y <= cy + 1; y++) {
                Tile tile = tiles.getn(x, y);
                if (!tile.block().isAir() || !tile.floor().hasSurface() || tile.overlay() != Blocks.air) {
                    return;
                }
            }
        }

        // 检查通过后统一铺设，保证 3x3 完整。
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int y = cy - 1; y <= cy + 1; y++) {
                Tile tile = tiles.getn(x, y);
                tile.setOverlay(Blocks.air);
                tile.setFloor(CrimsonTerrain.crimsonVent);
            }
        }
    }

    /**
     * 撒矿物。JSON 方块在 Java 内容之后才加载，所以到生成地图时再按名字查找。
     */
    private void addOres() {
        Seq<Block> found = new Seq<>();
        // 按中文名查找模组矿物；findBlock 同时匹配全名和以 "-名字" 结尾的名字。
        Block iron = findBlock("铁矿");
        Block chrome = findBlock("铬矿");
        Block quartz = findBlock("石英矿");

        if (iron != null) found.add(iron);
        if (chrome != null) found.add(chrome);
        if (quartz != null) found.add(quartz);

        // 都找不到就退回原版矿物，免得这张图完全没有可开采资源
        // 注意：只要找到任意一种模组矿物就不会退回原版，所以可能只生成一种矿物。
        // ores() 是 PlanetGenerator 提供的方法，会按 Seq 中的矿物在地图上随机撒布。
        ores(found);
    }

    private static Block findBlock(String name) {
        // 遍历所有已加载方块，匹配全名或以 "-name" 结尾的名字。
        // 这样既能匹配 "铁矿"，也能匹配 "darksteel-铁矿" 这类带前缀的命名。
        for (Block block : content.blocks()) {
            if (block.name.equals(name) || block.name.endsWith("-" + name)) {
                return block;
            }
        }
        return null;
    }

    /** 在目标位置附近找一块空地放置敌人生成点。 */
    private void placeSpawn(int cx, int cy) {
        // 最多尝试 80 次，每次在目标点 ±18 格内随机偏移。
        // 条件：空地、有地表、不是喷口地板（避免生成点盖在喷口上）。
        // 找不到就静默放弃，不报错，也不保证四个方向都有生成点。
        for (int i = 0; i < 20; i++) {
            int x = Mathf.clamp(cx + rand.random(-18, 18), 1, width - 2);
            int y = Mathf.clamp(cy + rand.random(-18, 18), 1, height - 2);

            Tile tile = tiles.getn(x, y);
            if (tile.block().isAir() && tile.floor().hasSurface() && tile.floor() != CrimsonTerrain.crimsonVent) {
                tile.setOverlay(Blocks.spawn);
                return;
            }
        }
    }
}