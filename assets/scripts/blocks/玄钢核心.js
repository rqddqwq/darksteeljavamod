const items = require("items");

const kl = new UnitType("kl");
Object.assign(kl, {
	coreUnitDock: true,
	aiController: UnitTypes.evoke.aiController,
	isEnemy: false,
	fogRadius: 0,
	lowAltitude: true,
	flying: true,
	mineSpeed: 3,
	mineHardnessScaling: true,
	mineTier: 1,
	buildSpeed: 1.5,
	drag: 0.05,
	speed: 4,
	rotateSpeed: 15,
	accel: 0.1,
	itemCapacity: 20,
	health: 300,
	engineOffset: 7,
	hitSize: 15,
	alwaysUnlocked: true,
	targetable: false,
	hittable: true,
	constructor: () => new UnitEntity.create(),
});
/*  weapons.add(new RepairBeamWeapon(){{
                widthSinMag = 0.11f;
                reload = 20f;
                x = 0f;
                y = 6.5f;
                rotate = false;
                shootY = 0f;
                beamWidth = 0.7f;
                repairSpeed = 3.1f;
                fractionRepairSpeed = 0.06f;
                aimDst = 0f;
                shootCone = 15f;
                mirror = false;

                targetUnits = false;
                targetBuildings = true;
                autoTarget = false;
                controllable = true;
                laserColor = Pal.accent;
                healColor = Pal.accent;

                bullet = new BulletType(){{
                    maxRange = 60f;
                }};
            }});
        }};
*/
kl.weapons.add(extend(RepairBeamWeapon, {
    widthSinMag: 0.11,
    reload: 20,
    x: 0,
    y: 6.5,
    rotate: false,
    shootY: 0,
    beamWidth: 0.7,
    repairSpeed: 3.1,
    fractionRepairSpeed: 0.06,
    shootCone: 15,
    mirror: false,
    targetUnits: false,
    targetBuildings: true,
    autoTarget: false,
    controllable: true,
    laserColor: Pal.accent,
    healColor: Pal.accent,
    bullet: extend(BulletType, {
        maxRange: 60
    })
}));

const 玄钢核心 = new CoreBlock('玄钢核心');
玄钢核心.size = 3;
玄钢核心.health = 1500;
玄钢核心.configurable = true;
玄钢核心.buildVisibility = BuildVisibility.shown;
玄钢核心.category = Category.effect;
玄钢核心.alwaysUnlocked = true;
玄钢核心.solid = true;
玄钢核心.update = true;
玄钢核心.unitType = kl;
玄钢核心.itemCapacity = 3000;
玄钢核心.unitCapModifier = 8;
玄钢核心.destructible = true;
玄钢核心.requirements = ItemStack.with(
	items.玄钢, 3000,
);
玄钢核心.buildType = prov(() => extend(CoreBlock.CoreBuild, 玄钢核心, {
	updateTile(){
		this.super$updateTile();
		if(this.healthf() < 1 && this.timer.get(600)){
			this.heal(10);
		}
	}
}));

exports.玄钢核心 = 玄钢核心;
