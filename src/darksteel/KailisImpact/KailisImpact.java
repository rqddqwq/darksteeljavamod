package darksteel.KailisImpact;

import arc.Core;
import arc.Events;
import arc.graphics.Color;
import arc.graphics.g2d.Draw;
import arc.graphics.g2d.Lines;
import arc.math.Interp;
import arc.math.Mathf;
import arc.math.geom.Mat3D;
import arc.math.geom.Vec3;
import arc.scene.Action;
import arc.scene.Element;
import arc.scene.actions.Actions;
import arc.scene.event.Touchable;
import arc.scene.ui.Image;
import arc.scene.ui.Label;
import arc.scene.ui.layout.Stack;
import arc.scene.ui.layout.Table;
import arc.util.Align;
import arc.util.Log;
import arc.util.Time;
import arc.util.Tmp;
import mindustry.Vars;
import mindustry.game.EventType.ClientLoadEvent;
import mindustry.game.EventType.SectorCaptureEvent;
import mindustry.game.EventType.Trigger;
import mindustry.gen.Sounds;
import mindustry.gen.Tex;
import mindustry.graphics.g3d.PlanetRenderer.PlanetInterfaceRenderer;
import mindustry.type.Planet;
import mindustry.type.Sector;
import mindustry.type.SectorPreset;
import mindustry.ui.Styles;

/**
 * 「血晶撞击凯利斯」过场动画。
 * <p>
 * 仿写自参考文件 {@code 塞普罗撞击动画}，但不再依赖那个模组的剧情动作注册表，
 * 而是做成可以直接从 Java 调用的独立过场：
 * <ul>
 *   <li>目标星球通过名字从已注册星球里找脚本星球「凯利斯」（{@code assets/scripts/planets/凯利斯.js}）；</li>
 *   <li>落点默认是挂着「猩红盆地」预设的区块（{@code assets/content/sectors/猩红盆地.json}），
 *       找不到才退回起始区块；也可以用 {@link #targetSectorId} 强制指定；</li>
 *   <li>晶簇配色改成血肉色，见 {@link KailisImpactCrystalMesh}；</li>
 *   <li>{@link #install()} 挂接星球界面的渲染器；占领「融石要塞」区块时自动播放一次；</li>
 *   <li>播放结束后晶簇会永久留在凯利斯表面，直到下一次启动（用设置项记录）。</li>
 * </ul>
 * 也可以在控制台（聊天栏）输入 {@code /血晶撞击} 或 {@code /kailisimpact} 手动触发；
 * 想改成每次打开星球地图都播，把 {@link #autoPlay} 设为 {@code true}。
 */
public class KailisImpact {
    /** 脚本星球的内部名。模组内容名会带「玄钢重工-」前缀，所以按后缀匹配。 */
    private static final String PLANET_NAME = "凯利斯";

    /** 猩红盆地区块预设的内部名（同样带模组前缀，按后缀匹配）。 */
    private static final String BASIN_PRESET_NAME = "猩红盆地";

    /** 占领这个区块时自动播放撞击过场：融石要塞。 */
    private static final String FORTRESS_PRESET_NAME = "融石要塞";

    /** 占领要塞后等多久（秒）再切到星球界面播放，先让「区块已占领」的提示显示一下。 */
    private static final float captureDelay = 2.0F;

    /** 撞击之前，猩红盆地区块显示的名字。 */
    private static final String BASIN_PENDING_NAME = "要塞再战!";

    /** 撞击结束、晶簇落地之后，猩红盆地区块显示的名字（[red] 是游戏内的红色文本标记）。 */
    private static final String BASIN_FINAL_NAME = "[red]猩红盆地";

    /** 「猩红盆地」的纯文字部分，逐字做渐变时按字拆分。 */
    private static final String BASIN_FINAL_TEXT = "猩红盆地";

    /** 改名文字动画的总时长（秒）。 */
    private static final float basinTextDuration = 0.9F;

    /** 每个字从暗红渐变到正红所用的时间（秒）。 */
    private static final float basinCharFade = 0.45F;

    /** 相邻两个字开始渐变的间隔（秒），形成从左到右扫过去的效果。 */
    private static final float basinCharDelay = 0.12F;

    /** 逐字渐变的起始颜色（暗红）和结束颜色（正红，与 [red] 一致）。 */
    private static final Color basinTextFrom = Color.valueOf("4a1218"), basinTextTo = Color.valueOf("ff0000");

    /**
     * 记录撞击是否已经发生过的设置项（只用来决定晶簇是否留在星球表面）。
     * 用 v3：v2 时期猩红盆地还是脚本注册的，改用 JSON 注册后落点会错误地退回起始区块，
     * 那时写下的记录并不代表晶簇真的落在盆地上，沿用旧开关会让晶簇提前出现在盆地上。
     */
    private static final String SAVE_KEY = "darksteel-kailis-impact-done-v3";

    /**
     * 记录「猩红盆地」是否已经改名的设置项。
     * 必须和 {@link #SAVE_KEY} 分开：以前的撞击可能落在别的区块上，
     * 不能因为晶簇已经落地就把盆地提前改名。
     */
    private static final String BASIN_RENAMED_KEY = "darksteel-basin-renamed";

    /** 撞击闪光与冲击环的颜色：血肉红。 */
    private static final Color impactColor = Color.valueOf("ff3b52");

    /** 动画总时长（秒）。 */
    private static final float duration = 2.2F;

    /** 接触进度：到这个进度时晶体落到地面、播放爆炸音效。 */
    private static final float contactProgress = 0.82F;

    /**
     * 落点区块 id；{@code -1} 表示使用凯利斯的起始区块。
     * 需要在 {@link #install()} 之前设置（例如放在 {@code Main.loadContent()} 里）。
     */
    public static int targetSectorId = -1;

    /** 第一次打开星球地图时是否自动播放。默认关闭，改用控制台命令触发。 */
    public static boolean autoPlay = false;

    private static KailisImpactCrystalMesh crystalMesh;
    private static Planet kailis;
    private static Sector targetSector;
    private static Sector basinSector;
    private static SectorPreset basinPreset;
    private static KailisImpact current;
    private static boolean installed;
    private static boolean deferredInstall;
    /** 晶簇是否已经落地（控制晶簇是否留在星球表面）。 */
    private static boolean landed;
    /** 猩红盆地是否已经改名。和 {@link #landed} 分开，避免旧存档的撞击记录提前改名。 */
    private static boolean basinRenamed;
    /** 改名文字动画是否正在播放。 */
    private static boolean basinTextAnimating;
    /** 改名文字动画已经播放的时间（秒）。 */
    private static float basinTextTime;
    /** 改名时叠在星球界面上的临时文字，和区块名同步渐变。 */
    private static Table renameText;

    private Table overlay;
    private Image flash;
    private ImpactRing ring;
    private long started;
    private boolean active;
    private boolean impactTriggered;

    private KailisImpact() {
    }

    /**
     * 客户端入口：找到凯利斯、构建晶簇网格、包一层星球界面渲染器，并注册自动播放。
     * 服务端或找不到凯利斯时什么都不做。
     */
    public static void install() {
        if (Vars.headless) {
            return;
        }

        if (kailis == null) {
            kailis = findKailis();
            if (kailis == null) {
                Log.warn("darksteel: 没找到脚本星球「@」，血晶撞击过场未安装。", PLANET_NAME);
                return;
            }
        }

        // 区块预设可能来自 content/sectors 下的 JSON，而 JSON 内容要等 Java loadContent() 跑完
        // 才会解析。所以不能在这里一次性把落点定死，否则会一直停在「还没解析到盆地 → 退回起始区块」。
        // 每次 install()（包括 play()/playAt() 触发的）都重新解析一遍。
        resolveTargets();

        if (installed) {
            return;
        }

        if (targetSector == null) {
            Log.warn("darksteel: 凯利斯没有可用区块，血晶撞击过场未安装。");
            return;
        }

        // 有的客户端分支在内容注册阶段还没构造 PlanetDialog（Vars.ui.planet 为 null），
        // 这里不能直接读 state；等客户端加载完成后再挂渲染器。
        if (!uiReady()) {
            if (!deferredInstall) {
                deferredInstall = true;
                Events.on(ClientLoadEvent.class, e -> {
                    deferredInstall = false;
                    install();
                });
            }
            return;
        }

        final PlanetInterfaceRenderer original = Vars.ui.planet.state.renderer;
        Vars.ui.planet.state.renderer = new PlanetInterfaceRenderer() {
            private final Mat3D transform = new Mat3D();
            private final Mat3D planetTransform = new Mat3D();
            private final Mat3D animation = new Mat3D();
            private final Vec3 offset = new Vec3();

            @Override
            public void renderSectors(Planet planet) {
                original.renderSectors(planet);
            }

            @Override
            public void renderProjections(Planet planet) {
                original.renderProjections(planet);
            }

            @Override
            public void renderOverProjections(Planet planet) {
                original.renderOverProjections(planet);

                KailisImpact running = KailisImpact.current;
                if (planet != kailis || crystalMesh == null) {
                    return;
                }
                // 动画中始终画；撞击完成之后持久留在星球表面
                if (!landed && (running == null || !running.active)) {
                    return;
                }

                transform.set(planet.getTransform(planetTransform));

                if (running != null && running.active) {
                    // 从行星外沿切向滑入：先快后慢地砸到落点
                    float travel = Interp.pow3In.apply(Mathf.clamp(running.progress() / contactProgress));
                    Vec3 normal = targetSector.tile.v;
                    Vec3 tangent = Tmp.v31.set(normal)
                            .crs(Math.abs(normal.y) < 0.9F ? Vec3.Y : Vec3.X)
                            .nor();

                    offset.set(tangent).scl(Mathf.lerp(2.8F, 0.0F, travel))
                            .mulAdd(normal, Mathf.lerp(1.7F, 0.0F, travel));
                    animation.idt().translate(offset);
                    transform.mul(animation);
                }

                crystalMesh.render(Vars.ui.planet.state, Vars.renderer.planets.cam.combined, transform);
            }
        };

        // 第一次打开星球地图时自动来一次（autoPlay 默认关闭，改用控制台命令）
        Vars.ui.planet.shown(() -> {
            if (autoPlay && !landed && current == null) {
                Core.app.post(KailisImpact::play);
            }
        });

        // 每帧推进「要塞再战!」→「猩红盆地」的逐字渐变
        Events.run(Trigger.update, KailisImpact::updateBasinText);

        // 占领「融石要塞」时自动播放撞击过场：血晶从要塞砸到猩红盆地上
        Events.on(SectorCaptureEvent.class, e -> {
            if (!presetMatches(e.sector.preset, FORTRESS_PRESET_NAME)) {
                return;
            }
            // 刷新落点/盆地状态（区块预设可能是 JSON 注册的，晚于 Java 加载）
            install();
            // 已经砸过就不再重复播放（例如重新夺回要塞）
            if (basinRenamed) {
                return;
            }
            Time.run(60.0F * captureDelay, KailisImpact::play);
        });

        installed = true;
    }

    /** 星球界面是否已经可以安全访问（部分客户端在内容注册阶段还没构造它）。 */
    private static boolean uiReady() {
        return Vars.ui != null && Vars.ui.planet != null && Vars.ui.planet.state != null;
    }

    /** 手动播放一次撞击过场。已经播放过、正在播放或找不到目标时返回 {@code false}。 */
    public static boolean play() {
        if (Vars.headless) {
            return false;
        }
        install();

        if (!uiReady() || kailis == null || targetSector == null || current != null) {
            return false;
        }

        KailisImpact anim = new KailisImpact();
        current = anim;

        if (!Vars.ui.planet.isShown()) {
            Vars.ui.planet.show();
        }
        Core.app.post(anim::begin);
        return true;
    }

    /**
     * 在指定区块重新播放撞击过场：重建晶簇网格后再播放。
     * 区块 id 无效、正在播放或找不到凯利斯时返回 {@code false}。
     */
    public static boolean playAt(int sectorId) {
        if (Vars.headless) {
            return false;
        }
        install();

        if (!uiReady() || kailis == null || current != null || sectorId < 0 || sectorId >= kailis.sectors.size) {
            return false;
        }

        targetSectorId = sectorId;
        targetSector = kailis.sectors.get(sectorId);
        crystalMesh = new KailisImpactCrystalMesh(kailis, targetSector.tile.v);
        return play();
    }

    private void begin() {
        Vars.ui.planet.viewPlanet(kailis, false);
        Vars.ui.planet.lookAt(targetSector);
        active = true;
        impactTriggered = false;
        started = Time.millis();
        showOverlay();
    }

    private void showOverlay() {
        overlay = new Table();
        overlay.setFillParent(true);
        overlay.touchable = Touchable.disabled;

        flash = new Image(Tex.whiteui);
        flash.setColor(impactColor);
        flash.color.a = 0.0F;
        flash.touchable = Touchable.disabled;

        ring = new ImpactRing();
        ring.touchable = Touchable.disabled;

        overlay.add(new Stack(flash, ring)).grow();
        overlay.update(this::update);
        Core.scene.add(overlay);
    }

    private void update() {
        if (!active) {
            return;
        }
        if (!Vars.ui.planet.isShown()) {
            finish();
            return;
        }

        float progress = progress();

        if (progress >= contactProgress && !impactTriggered) {
            impactTriggered = true;
            Sounds.explosionCore.play();
        }

        if (impactTriggered) {
            float aftermath = Mathf.clamp((progress - contactProgress) / (1.0F - contactProgress));
            flash.color.a = (1.0F - aftermath) * 0.72F;

            // 撞击后的短暂镜头震动
            float shake = (1.0F - aftermath) * 0.025F;
            Vars.ui.planet.lookAt(targetSector);
            Vars.ui.planet.state.camPos.add(Mathf.range(shake), Mathf.range(shake), Mathf.range(shake));
        }

        ring.progress = Mathf.clamp((progress - contactProgress) / (1.0F - contactProgress));

        if (progress >= 1.0F) {
            finish();
        }
    }

    private float progress() {
        return Mathf.clamp((float) Time.timeSinceMillis(started) / 1000.0F / duration);
    }

    private void finish() {
        if (!active) {
            return;
        }
        active = false;
        landed = true;
        Core.settings.put(SAVE_KEY, true);
        // 只有石头真的砸在猩红盆地区块上，才把区块名从「要塞再战!」改成「猩红盆地」
        if(basinSector != null && targetSector == basinSector){
            basinRenamed = true;
            Core.settings.put(BASIN_RENAMED_KEY, true);
            startBasinTextAnimation();
        }
        if (current == this) {
            current = null;
        }

        if (overlay != null) {
            overlay.touchable = Touchable.disabled;
            overlay.actions(Actions.delay(0.3F), Actions.fadeOut(0.35F), Actions.remove());
            overlay = null;
        }
    }

    /** 模组卸载 / 场景切换时清理。晶簇本身留在星球上。 */
    public static void dispose() {
        if (current != null) {
            current.active = false;
            current = null;
        }
        basinTextAnimating = false;
        hideRenameText();
    }

    /** 在已注册星球里按内部名或本地化名找凯利斯。 */
    private static Planet findKailis() {
        for (Planet planet : Vars.content.planets()) {
            String name = planet.name;
            if (name != null && (name.equals(PLANET_NAME) || name.endsWith("-" + PLANET_NAME))) {
                return planet;
            }
            if (PLANET_NAME.equals(planet.localizedName)) {
                return planet;
            }
        }
        return null;
    }

    /** 落点：优先用 {@link #targetSectorId}，否则落在猩红盆地，再退到起始区块。 */
    private static Sector findTargetSector(Planet planet) {
        if (targetSectorId >= 0 && targetSectorId < planet.sectors.size) {
            return planet.sectors.get(targetSectorId);
        }
        Sector basin = findBasinSector(planet);
        if (basin != null) {
            return basin;
        }
        Sector start = planet.getStartSector();
        return start != null ? start : (planet.sectors.isEmpty() ? null : planet.sectors.first());
    }

    /** 找挂着「猩红盆地」区块预设的区块。 */
    private static Sector findBasinSector(Planet planet) {
        for (Sector sector : planet.sectors) {
            if (presetMatches(sector.preset, BASIN_PRESET_NAME)) {
                return sector;
            }
        }
        return null;
    }

    /** 区块预设是否是指定内容。模组内容名会带「玄钢重工-」前缀，所以按后缀匹配。 */
    private static boolean presetMatches(SectorPreset preset, String name) {
        return preset != null && preset.name != null
                && (preset.name.equals(name) || preset.name.endsWith("-" + name));
    }

    /**
     * 重新解析落点区块和猩红盆地预设。
     * <p>
     * JSON 区块在 Java {@code loadContent()} 之后才注册，所以第一次安装时可能还找不到盆地；
     * 每次 {@link #install()} 都调用这里补找一次，找到后就把落点和晶簇网格（重新）建到盆地上。
     */
    private static void resolveTargets() {
        if (kailis == null) {
            return;
        }

        // 盆地晚一点才注册：之前没找到就再找，找到了就保持
        if (basinSector == null) {
            basinSector = findBasinSector(kailis);
            basinPreset = basinSector == null ? null : basinSector.preset;
        }

        Sector resolved;
        if (targetSectorId >= 0 && targetSectorId < kailis.sectors.size) {
            resolved = kailis.sectors.get(targetSectorId);
        } else {
            resolved = findTargetSector(kailis);
        }

        // 落点从起始区块换成盆地时，晶簇网格必须跟着重建
        if (resolved != null && (resolved != targetSector || crystalMesh == null)) {
            targetSector = resolved;
            crystalMesh = new KailisImpactCrystalMesh(kailis, targetSector.tile.v);
        }

        landed = Core.settings != null && Core.settings.getBool(SAVE_KEY, false);
        basinRenamed = Core.settings != null && Core.settings.getBool(BASIN_RENAMED_KEY, false);
        // 盆地还没被撞击过就保持「要塞再战!」，不要被旧的撞击记录带跑；
        // 改名动画播放中也不要打断它
        if (!basinTextAnimating) {
            updateBasinName();
        }
    }

    /** 同步猩红盆地区块的显示名：撞击前「要塞再战!」，撞击后「猩红盆地」。 */
    private static void updateBasinName() {
        if (basinPreset != null) {
            basinPreset.localizedName = basinRenamed ? BASIN_FINAL_NAME : BASIN_PENDING_NAME;
        }
    }

    /** 撞击落定后开始播放改名动画：从「要塞再战!」逐字渐变到「[red]猩红盆地」。 */
    private static void startBasinTextAnimation() {
        basinTextAnimating = true;
        basinTextTime = 0.0F;
        if (basinPreset != null) {
            basinPreset.localizedName = basinNameAt(0.0F);
        }
        showRenameText();
    }

    /** 在星球界面底部叠一行临时文字，让玩家能直接看到改名的逐字渐变。 */
    private static void showRenameText() {
        if (!uiReady() || renameText != null) {
            return;
        }

        Table table = new Table();
        table.setFillParent(true);
        table.touchable = Touchable.disabled;
        table.bottom();

        Label label = new Label(BASIN_PENDING_NAME);
        label.setStyle(Styles.outlineLabel);
        label.setAlignment(Align.center);
        table.add(label).padBottom(110.0F);
        table.update(() -> {
            if (basinPreset != null) {
                label.setText(basinPreset.localizedName);
            }
        });

        renameText = table;
        Core.scene.add(table);
    }

    private static void hideRenameText() {
        if (renameText == null) {
            return;
        }
        Table table = renameText;
        renameText = null;
        table.actions(Actions.fadeOut(0.45F), Actions.remove());
    }

    /**
     * 每帧推进改名动画。
     * 只改 {@code basinPreset.localizedName}，星球地图上的名字（悬停提示等）会实时读到，
     * 所以玩家能直接看到从左到右依次变红的过程。
     * 星球界面关着时暂停计时，等玩家重新打开地图再继续，避免动画在看不到的时候播完。
     */
    private static void updateBasinText() {
        if (!basinTextAnimating || !basinRenamed || basinPreset == null) {
            return;
        }
        if (!uiReady() || !Vars.ui.planet.isShown()) {
            // 地图关了就先把临时文字收掉，重新打开时再继续
            hideRenameText();
            return;
        }
        if (renameText == null) {
            showRenameText();
        }

        // Time.delta 的单位是 1/60 秒，换算成秒
        basinTextTime += Time.delta / 60.0F;
        if (basinTextTime >= basinTextDuration) {
            basinTextAnimating = false;
            basinPreset.localizedName = BASIN_FINAL_NAME;
            hideRenameText();
        } else {
            basinPreset.localizedName = basinNameAt(basinTextTime);
        }
    }

    /** 取动画第 {@code time} 秒的区块名：每个字按顺序由暗红渐变到正红，形成从左到右的扫光。 */
    private static String basinNameAt(float time) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < BASIN_FINAL_TEXT.length(); i++) {
            float progress = Interp.smooth.apply(Mathf.clamp((time - i * basinCharDelay) / basinCharFade));
            Tmp.c1.set(basinTextFrom).lerp(basinTextTo, progress);
            out.append("[#").append(Tmp.c1.toString()).append(']').append(BASIN_FINAL_TEXT.charAt(i));
        }
        return out.toString();
    }

    /** 撞击时从落点向外扩散的 2D 冲击环。 */
    private static class ImpactRing extends Element {
        float progress;

        @Override
        public void draw() {
            if (progress <= 0.0F || progress >= 1.0F || Vars.ui.planet.state.planet != kailis) {
                return;
            }

            Vec3 projected = kailis.project(targetSector, Vars.renderer.planets.cam, Tmp.v33);
            Draw.color(impactColor, 1.0F - progress);
            Lines.stroke(6.0F * (1.0F - progress));
            Lines.circle(projected.x, projected.y, 20.0F + progress * 220.0F);
            Draw.reset();
        }
    }
}
