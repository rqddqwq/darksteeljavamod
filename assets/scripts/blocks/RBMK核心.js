var aaaa=[-2,2,-1,2,0,2,1,2,2,2,-2,1,-1,1,0,1,1,1,2,1,-2,0,-1,0,1,0,2,0,-2,-1,-1,-1,0,-1,1,-1,2,-1,-2,-2,-1,-2,0,-2,1,-2,2,-2];
var list=[3,2,3,2,3,
          2,2,1,2,2,
          3,1,1,3,
          2,2,1,2,2,
          3,2,3,2,3];

function bbbb(a){
    var b;
    var name = a.name;
    if (name == "玄钢重工-堆芯"){b=1}
    if (name == "玄钢重工-盾墙"){b=2}
    if (name == "玄钢重工-电脑控制主机"){b=3}
    return b;
}

function getbyname(name){
    var k = Vars.content.getByName(ContentType.block, name);
    if (k != null) return k;
    k = Vars.content.getByName(ContentType.item, name);
    if (k != null) return k;
    k = Vars.content.getByName(ContentType.liquid, name);
    return k;
}

var auto = false;
var RBMK核心 = extend(GenericCrafter, 'RBMK核心', {});
RBMK核心.configurable = true;
RBMK核心.buildType = prov(function(){
    var other;
    var ii = 0;
    var d = 1;
    var bb;
    var cc = 0;
    var e = 0;
    return new JavaAdapter(GenericCrafter.GenericCrafterBuild, {
        buildConfiguration: function(table){
            table.button("操作", Icon.book, run(function(){
                var dialog = new BaseDialog("RBMK核心");

                dialog.cont.add("多方块结构:RBMK").row();
                dialog.cont.add(" ").row();

                dialog.cont.button("教程", Icon.info, run(function(){
                    var tut = new BaseDialog("教程");
                    tut.cont.add("请按照以下结构搭建（暂无贴图）").row();
                    tut.cont.image(Core.atlas.find("玄钢重工-RBMK图")).row();
                    tut.buttons.button("@close", function(){ tut.hide(); }).size(120, 50);
                    tut.show();
                })).size(140, 70).row();

                dialog.cont.add(" ").row();

                if (cc == 0){
                    dialog.cont.add("[yellow]你可以试试放前线当墙用").row();
                } else {
                    dialog.cont.add("[blue]造好了还不点建造?").row();
                    dialog.cont.add(" ").row();
                    dialog.cont.button("建造", Icon.infoCircle, run(function(){
                        dialog.hide();
                        e = 1;
                    })).size(140, 70);
                }

                dialog.buttons.button("@close", function(){ dialog.hide(); }).size(120, 50);
                dialog.show();
            })).size(100, 50);
        },
        updateTile: function(){
            if (auto) e = 1;
            this.super$updateTile();
            other = Vars.world.build(this.tileX() + aaaa[2*ii], this.tileY() + aaaa[(2*ii)+1]);
            if (cc == 1 && e == 1){
                Vars.world.tile(this.tileX(), this.tileY()).setBlock(getbyname("玄钢重工-RBMK"), this.team);
            }
            if (other != null){ bb = bbbb(other.block); }
            else { bb = null; }
            if (bb != list[ii]){ d = 0; }
            if (ii < 23){ ii = ii + 1; }
            else {
                ii = 0;
                if (d == 1){ cc = 1; }
                else { cc = 0; d = 1; }
            }
        }
    }, RBMK核心);
});