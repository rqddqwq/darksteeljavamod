const items = require("items");


const 裂变体 = extend(Liquid, "裂变体", Color.valueOf("4CAF50"), {
    heatCapacity: 0.4,
    temperature: 0.54,
    viscosity: 0.85,
    flammability: 0,
    capPuddles: false,
    spreadTarget: Liquids.water,
    moveThroughBlocks: true,
    incinerable: false,
    blockReactive: false,
    colorFrom: Color.valueOf("4CAF50"),
    colorTo: Color.valueOf("2E7D32"),
    init(){
        this.canStayOn.add(Liquids.water);
        this.canStayOn.add(items["废液"]);
    }
});

exports.裂变体 = 裂变体;
const 硫酸 = extend(Liquid, "硫酸", {
    heatCapacity: 0.4,
    temperature: 0.54,
    viscosity: 0.85,
    flammability: 0,
    capPuddles: false,
    moveThroughBlocks: true,
    incinerable: false,
    blockReactive: false,
    color: Color.valueOf("4CAF50"),
    colorFrom: Color.valueOf("4CAF50"),
    colorTo: Color.valueOf("2E7D32"),
});

exports.硫酸 = 硫酸;

var ti = 6;
var 腐蚀伤害 = 2.0;
var 硫酸液体 = 硫酸;

Events.on(EventType.ClientLoadEvent, () => {
    Vars.content.blocks().each(cons(block => {
        if (block.name === "conduit" || 
            block.name === "liquid-router" || 
            block.name === "liquid-junction" || 
            block.name === "liquid-container" || 
            block.name === "玄钢重工-铁导管" || 
            block.name === "玄钢重工-铁导管路由器" || 
            block.name === "玄钢重工-铁导管桥" || 
            block.name === "liquid-tank") {
            
            const build = block.buildType.get().getClass();
            block.buildType = prov(() => new JavaAdapter(build, {
                _t: 0,
                update() {
                    this.super$update();
                    this._t++;
                    if (this._t < ti) return;
                    this._t = 0;
                    
                    var li = this.liquids.current();
                    if (!li) return;
                   

                    if (li != 硫酸液体) return;
                    var f = this.liquids.get(li);
                    
                    if (f <= 0.01) return;
                   
                    this.health -= 腐蚀伤害 * ti * f / this.block.liquidCapacity;
                    if (this.health <= 0) this.kill();
                },
            }, block));
        }
    }));
});