const nodeProduce = TechTree.nodeProduce;
const nodeRoot = TechTree.nodeRoot;
const node = TechTree.node;

const {玄钢核心} = require("blocks/玄钢核心");
const lib = require("base/lib");
const 立场 = require("小型立场");
const {凯利斯} = require("planets/凯利斯");
const items = require("items");
//const 硫酸 = require("硫酸")
const a = require("特殊液体");
//const 墙 = require("blocks/墙")
const 电力 = require("电力");
//const b = require("激光节点")
const 激光节点 = Vars.content.getByName(ContentType.block, "玄钢重工-激光节点");


凯利斯.techTree = nodeRoot("凯利斯", 玄钢核心, () => {
    // 电力分支
    node(电力.太阳能板, () => {   
        node(电力.潮汐发电机, () => {});
    node(激光节点, () => {        
    //    node(电力.雷石东直放站, () => {});
    });
});
  //  node(墙.石英墙, () => {
  //  node(墙.大型石英墙, () => {});
//    });
    // 资源分支
    nodeProduce(items.石英, () => {
        nodeProduce(items.铁, () => {
            nodeProduce(items.钢, () => {
                nodeProduce(a.裂变体, () => {});
                nodeProduce(items.玄钢, () => {
                    nodeProduce(items.电池, () => {});
                    nodeProduce(items.硅钢, () => {
                        nodeProduce(items.废液, () => {});
                    });
                    nodeProduce(a.硫酸, () => {});
                });
            });
        });
    });
});