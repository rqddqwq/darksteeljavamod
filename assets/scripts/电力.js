const item = require("items");

//部分代码来源于蔚蓝行星
const 水属性 = Attribute.water; 

function DeepWater(floor, amount){
    floor.attributes.set(水属性, amount / 4);
}

DeepWater(Blocks.deepwater, 1.5);
DeepWater(Blocks.water, 1);
DeepWater(Blocks.sandWater, 0.5);
DeepWater(Blocks.darksandWater, 0.5);


const 太阳能板 = new SolarGenerator("太阳能板");
Object.assign(太阳能板, {
    health: 200,
    size: 3,
    requirements: ItemStack.with(
        item.铁, 10
    ),
    powerProduction: 0.8,
    buildVisibility: BuildVisibility.shown,
    category: Category.power,
});

const 潮汐发电机 = new ThermalGenerator("潮汐发电机");
Object.assign(潮汐发电机, {
    requirements: ItemStack.with(
        item.钢, 20,
        item.铁, 60,
    ),
    buildVisibility: BuildVisibility.shown,
    category: Category.power,
    powerProduction: 0.9,
    size: 2,
    floating: true,
    attribute: 水属性,
});

module.exports = {
    太阳能板: 太阳能板,
    潮汐发电机: 潮汐发电机
};