//代码来源于北斗重工
const powerProduction = 3;
const productionEfficiency = 1.0;

const 感光核心 = extend(CoreBlock, "感光核心", {
    hasPower: true,
    outputsPower: true,
    consumesPower: false,
    squareSprite: false,

    setStats() {
        this.super$setStats();
        this.stats.add(Stat.basePowerGeneration, powerProduction * 60, StatUnit.powerSecond);
    },
    
    setBars() {
        this.super$setBars();
        // 保留电力条
        this.addBar("poweroutput", entity => new Bar(
            () => Core.bundle.format("bar.poweroutput", powerProduction * 60),
            () => Pal.powerBar,
            () => 1
        ));
    },
});

感光核心.buildType = () => new JavaAdapter(CoreBlock.CoreBuild, {
    getPowerProduction() {
        return powerProduction * productionEfficiency;
    }
}, 感光核心);