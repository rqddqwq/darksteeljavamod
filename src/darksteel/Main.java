package darksteel;

import arc.math.Angles;
import arc.math.Mathf;
import arc.struct.Seq;
import arc.util.CommandHandler;
import arc.util.Strings;
import mindustry.Vars;
import mindustry.gen.Player;
import mindustry.mod.Mod;
import mindustry.mod.Mods;
import darksteel.content.CrimsonTerrain;
import darksteel.content.Dunit;
import darksteel.content.DarksteelFaction;
import darksteel.content.FleshPlanet;
import darksteel.content.Liquid;
import darksteel.content.ModMixGuard;
//import darksteel.content.MrUnits;
import darksteel.multicrafter.MultiCrafter;
import darksteel.KailisImpact.KailisImpact;


public class Main extends Mod {

    public static Mods.LoadedMod mod;

    @Override
    public void loadContent() {
        mod = Vars.mods.getMod(this.getClass());
        // 多配方体系（darksteel 自己的实现，取代 dev.jojofr.multicrafter）
        MultiCrafter.register();
        // 液体内容（血液），必须在喷口使用它之前注册
        Liquid.load();
        // 猩红系地形方块（墙 / 地板 / 喷口）
        CrimsonTerrain.load();
        // 单位仓库（蜈蚣等自定义单位）
        Dunit.load();
        // 自定义阵营：玄钢远征军（一个独立的敌对 Team）
        DarksteelFaction.load();
        // 血肉星球（围绕脚本星球「凯利斯」运行，必须放在它之后）
        FleshPlanet.load();
     //   MrUnits.load();
        // 血晶撞击凯利斯的过场（客户端渲染钩子，服务端会自动跳过）
        KailisImpact.install();
        // 防混模检测：检测到其他模组时隐藏主菜单入口（服务端自动跳过）
        ModMixGuard.install();
    }

    @Override
    public void registerClientCommands(CommandHandler handler) {
        handler.<Player>register("血晶撞击", "[区块id]",
                "播放「血晶撞击凯利斯」过场动画。可选区块 id，默认凯利斯起始区块。",
                Main::playImpact);
        handler.<Player>register("kailisimpact", "[sector]",
                "Play the blood-crystal impact cutscene on Kailis.",
                Main::playImpact);
        handler.<Player>register("蜈蚣", "[数量]",
                "在玩家位置生成蜈蚣（默认 1 条）。",
                (args, player) -> {
                    int count = args.length > 0 && Strings.canParseInt(args[0])
                            ? Mathf.clamp(Strings.parseInt(args[0]), 1, 20) : 1;
                    for (int i = 0; i < count; i++) {
                        float ang = i * 360f / count;
                        Dunit.centipede.spawn(player.team(),
                                player.x + Angles.trnsx(ang, 24f),
                                player.y + Angles.trnsy(ang, 24f), ang);
                    }
                });
    }

    private static void playImpact(String[] args, Player player) {
        if (Vars.headless) {
            return;
        }

        boolean ok;
        if (args.length > 0) {
            if (!Strings.canParseInt(args[0])) {
                if (player != null) {
                    player.sendMessage("[scarlet]区块 id 必须是数字。");
                }
                return;
            }
            ok = KailisImpact.playAt(Strings.parseInt(args[0]));
        } else {
            ok = KailisImpact.play();
        }

        if (!ok && player != null) {
            player.sendMessage("[scarlet]血晶撞击无法播放：没找到凯利斯、正在播放，或区块 id 无效。");
        }
    }
}
