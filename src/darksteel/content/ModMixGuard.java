package darksteel.content;

import arc.Core;
import arc.Events;
import arc.scene.Element;
import arc.scene.ui.Label;
import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import arc.util.Log;
import arc.util.Timer;
import mindustry.Vars;
import mindustry.game.EventType.ClientLoadEvent;
import mindustry.game.EventType.ResizeEvent;
import mindustry.gen.Icon;
import mindustry.mod.Mods.LoadedMod;
import mindustry.ui.MobileButton;
import mindustry.ui.dialogs.BaseDialog;
import mindustry.ui.dialogs.SettingsMenuDialog;
import mindustry.ui.fragments.MenuFragment;
import mindustry.ui.fragments.MenuFragment.MenuButton;

/**
 * 防混模检测（客户端）。
 *
 * 只要启用了本模组以外的其他模组，就把主菜单的游戏入口隐藏，
 * 只留下一个「怎么了」按钮；点进去弹出说明文本。
 * 玩家可以在 设置 -> 游戏 里勾掉「启用混模检测」来关闭。
 *
 * 实现要点（v160）：
 * - 桌面端：MenuFragment.desktopButtons 是唯一的按钮数据源，每次重建都会重读它。
 *   所以这里只在状态变化时替换这个字段（混模版 / 原版），再通过游戏自己的
 *   ResizeEvent 监听触发一次重建即可。因此绝不会循环重建。
 * - 移动端：按钮是 buildMobile 硬编码的 MobileButton，每次重建都会清掉我们的改动，
 *   所以每次游戏重建后（Delta ResizeEvent）延迟补一次（幂等）。
 * - 绝不调用 frag.build()（会泄漏 ResizeEvent 监听器并反复重绘背景 ——
 *   这就是以前「背景一直在刷新」的根因）。
 *
 * 服务端（headless）不做任何事。
 */
public class ModMixGuard {

    /** 设置项 key：是否启用混模检测。默认开启。 */
    public static final String PREF_ENABLED = "darksteel-modmixguard-enabled";

    /**
     * 白名单：这些模组不会被视为混模。
     * MindustryX 端自带 kotlin 运行时，因此 kotlin 相关模组直接放行。
     */
    private static final Seq<String> WHITELIST = Seq.with(
            "kotlin", "kotlinstdlib", "kotlin-stdlib", "kotlin stdlib",
            "kotlinmod", "kotlin mod", "mindustry kotlin mod",
            "mindustryx");

    /** 本模组在 mod 列表里的名字（mod.hjson 的 name 字段）。 */
    private static final String SELF_MOD_NAME = "玄钢重工";

    /** 被隐藏的桌面端按钮 key（带 @ 的原 key）。@play 是带子菜单的父按钮。 */
    private static final Seq<String> BLOCKED_BUTTONS = Seq.with(
            "@play", "@campaign", "@joingame", "@customgame", "@loadgame", "@editor");

    /** 移动端按钮显示的是本地化后的文本，这里同时匹配中英文。 */
    private static final Seq<String> BLOCKED_TEXTS = Seq.with(
            "@play", "@campaign", "@joingame", "@customgame", "@loadgame", "@editor",
            "开始游戏", "战役模式", "加入游戏", "自定义游戏", "读取存档", "地图编辑器",
            "Play", "Campaign", "Join Game", "Custom Game", "Load Game", "Editor", "Load");

    /** 替换按钮的文本。 */
    private static final String REPLACE_TEXT = "发生什么了";

    /** 我们自己加到移动端菜单里的按钮的 name 标记。 */
    private static final String OURS_TAG = "darksteel-why-button";

    private static boolean installed;

    /** 桌面端原始按钮列表（首次捕获，之后永远不再修改）。 */
    private static Seq<MenuButton> originalButtons;

    /** 桌面端混模版按钮列表（懒构建，只建一次）。 */
    private static Seq<MenuButton> mixedButtons;

    /** 是否已安排一次桌面重建（防止重复触发）。 */
    private static boolean rebuildScheduled;

    private static boolean isOurs(Element e) {
        return OURS_TAG.equals(e.name);
    }

    /** 该按钮文本（key）是否属于要被隐藏的入口。 */
    private static boolean isBlockedKey(String t) {
        return t != null && (BLOCKED_BUTTONS.contains(t) || BLOCKED_TEXTS.contains(t));
    }

    /** 取元素里第一个 Label 的文本（MobileButton 的文字在子 Label 里），没有则返回 null。 */
    private static String labelText(Element e) {
        if (e instanceof Label) return ((Label)e).getText().toString();
        if (e instanceof arc.scene.Group) {
            Label l = ((arc.scene.Group)e).find(x -> x instanceof Label);
            if (l != null) return l.getText().toString();
        }
        return null;
    }

    /** 当前是否检测到混模（且未被玩家关闭）。 */
    public static boolean mixed() {
        if (Vars.headless) return false;
        if (!Core.settings.getBool(PREF_ENABLED, true)) return false;
        return findForeignMods().any();
    }

    /** 列出除本模组和白名单以外所有已启用的模组名，用于日志和弹窗。 */
    public static Seq<String> findForeignMods() {
        Seq<String> foreign = new Seq<>();
        if (Vars.mods == null) return foreign;
        for (LoadedMod mod : Vars.mods.list()) {
            if (mod == null || !mod.enabled()) continue;
            String name = mod.name == null ? "" : mod.name;
            String metaName = mod.meta == null ? "" : mod.meta.name;
            if (SELF_MOD_NAME.equals(name) || SELF_MOD_NAME.equals(metaName)) continue;
            if (isWhitelisted(name) || isWhitelisted(metaName)) continue;
            foreign.add(name);
        }
        return foreign;
    }

    /** 大小写不敏感地匹配白名单（包含匹配，覆盖 kotlin / kotlin-stdlib 之类的名字）。 */
    private static boolean isWhitelisted(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase();
        for (String w : WHITELIST) {
            if (lower.contains(w)) return true;
        }
        return false;
    }

    public static void install() {
        if (Vars.headless || installed) return;
        installed = true;

        // UI 初始化完成后：加设置项并应用一次。
        Events.on(ClientLoadEvent.class, e -> {
            addSettingsEntry();
            applyDesktop();
            applyMobile();
        });

        // 每次游戏重建菜单后（窗口缩放等），移动端的改动会被硬编码按钮清掉，需要补一次。
        // 这里绝不再 fire ResizeEvent，所以不会循环。
        Events.on(ResizeEvent.class, e -> {
            if (Vars.mobile) {
                // 等游戏自己的 buildMobile 重建完再补
                Timer.schedule(ModMixGuard::applyMobile, 0.05f);
            }
        });
    }

    /** 桌面端：按当前状态切换按钮数据源。幂等且可逆。 */
    private static void applyDesktop() {
        if (Vars.mobile) return;
        MenuFragment frag = Vars.ui == null ? null : Vars.ui.menufrag;
        if (frag == null || frag.desktopButtons == null) return;

        if (originalButtons == null) {
            originalButtons = new Seq<>(frag.desktopButtons);
        }

        if (mixed()) {
            if (mixedButtons == null) {
                mixedButtons = new Seq<>(originalButtons);
                mixedButtons.removeAll(b -> b != null && isBlockedKey(b.text));
                mixedButtons.insert(0, new MenuButton(REPLACE_TEXT, Icon.warning, ModMixGuard::showNotice));
            }
            if (frag.desktopButtons != mixedButtons) {
                frag.desktopButtons = mixedButtons;
                scheduleRebuild();
            }
        } else if (frag.desktopButtons != originalButtons) {
            frag.desktopButtons = originalButtons;
            scheduleRebuild();
        }
    }

    /** 桌面端：触发一次重建，让新数据源生效。 */
    private static void scheduleRebuild() {
        if (Vars.mobile || rebuildScheduled) return;
        rebuildScheduled = true;
        // 延迟到当前事件分发结束后再触发；游戏自己的 ResizeEvent 监听会用
        // 新的 desktopButtons 重建菜单，然后一切稳定，不会再次触发我们。
        Timer.schedule(() -> {
            rebuildScheduled = false;
            if (Vars.ui != null && Vars.ui.menufrag != null) Events.fire(new ResizeEvent());
        }, 0.1f);
    }

    /** 移动端：隐藏入口按钮并保证只有一个「怎么了」。幂等。 */
    private static void applyMobile() {
        if (Vars.mobile && mixed()) {
            Table buttons = Vars.ui != null && Vars.ui.menuGroup != null ? Vars.ui.menuGroup.find("buttons") : null;
            if (buttons == null) return;
            for (Element child : buttons.getChildren().toArray()) {
                String t = labelText(child);
                if (t != null && (BLOCKED_TEXTS.contains(t) || (REPLACE_TEXT.equals(t) && !isOurs(child)))) {
                    child.remove();
                }
            }
            if (buttons.find(e -> isOurs(e) && REPLACE_TEXT.equals(labelText(e))) == null) {
                MobileButton why = new MobileButton(Icon.warning, REPLACE_TEXT, ModMixGuard::showNotice);
                why.name = OURS_TAG;
                // 与游戏其余移动端按钮一致：正方形 120x120（MenuFragment.buildMobile 的默认 size）。
                // 不要写成 120x60，否则和周围按钮大小不统一。
                buttons.add(why).size(120f);
            }
        }
    }

    /** 弹出说明文本。 */
    private static void showNotice() {
        BaseDialog dialog = new BaseDialog("怎么了");
        dialog.cont.pane(t -> {
            t.add("为了防止我mod出 bug 而被投诉，我们将其他模组全部禁用了。\n\n" +
                    "检测到以下模组与本模组同时启用：\n" +
                    "[accent]" + (findForeignMods().isEmpty() ? "（无）" : findForeignMods().toString("\n")) + "[]\n\n" +
                    "如果你不满意，可以在 设置 -> 游戏 中关闭「混模检测」。")
                    .width(520f).wrap().pad(10f);
        });
        dialog.addCloseButton();
        dialog.show();
    }

    /** 在 设置 -> 游戏 分类里加一个开关。 */
    private static void addSettingsEntry() {
        SettingsMenuDialog settings = Vars.ui.settings;
        if (settings == null || settings.game == null) return;
        Seq<SettingsMenuDialog.SettingsTable.Setting> existing = settings.game.getSettings();
        for (int i = 0; i < existing.size; i++) {
            if (PREF_ENABLED.equals(existing.get(i).name)) return; // 避免重复添加
        }
        // 用带回调的版本，切换后立即刷新主菜单
        settings.game.checkPref(PREF_ENABLED, true, val -> refreshMenu());
        int idx = settings.game.getSettings().size - 1;
        if (idx >= 0) {
            settings.game.getSettings().get(idx).title = "混模检测";
            settings.game.getSettings().get(idx).description = "检测到其他模组时隐藏主菜单的游戏入口。关闭后不再检测。";
        }
    }

    /** 供设置开关变化时立即刷新主菜单。 */
    public static void refreshMenu() {
        if (Vars.headless) return;
        applyDesktop();
        if (Vars.mobile) {
            // 关掉检测后移动端的硬编码按钮需要一次真正的重建来恢复
            scheduleRebuildSafe();
        }
    }

    private static void scheduleRebuildSafe() {
        if (rebuildScheduled) return;
        rebuildScheduled = true;
        Timer.schedule(() -> {
            rebuildScheduled = false;
            if (Vars.ui != null && Vars.ui.menufrag != null) Events.fire(new ResizeEvent());
        }, 0.1f);
        // 等重建后（buildMobile 恢复原始按钮）再补一次应用
        Timer.schedule(ModMixGuard::applyMobile, 0.2f);
    }
}