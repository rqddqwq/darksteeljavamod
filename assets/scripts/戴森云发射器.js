const customItems = require("items");

var global = 0;
var solar = 400;

const 戴森云发射器 = extend(PowerGenerator, "戴森云发射器", {
    solid: true,
    update: true,
    hasPower: true,
    hasItems: true,
    hasLiquids: true,
    itemCapacity: 100,
    liquidCapacity: 100,
    outputsPower: true,

    canPlaceOn: function(tile, team, rotation){
        var exists = false;
        Groups.build.each(function(b){
            if(b.block == 戴森云发射器) exists = true;
        });
        return !exists;
    }
});

戴森云发射器.configurable = true;

戴森云发射器.buildType = prov(() => {
    return new JavaAdapter(PowerGenerator.GeneratorBuild, {
        launching: false,
        launchProgress: 0,
        autoMode: false,

        placed: function(){
            this.super$placed();
            // 放下去后检查：如果全场 >1，自己是"后放的"就拆
            var actual = 0;
            var firstId = 999999999;
            Groups.build.each(function(b){
                if(b.block == 戴森云发射器){
                    actual++;
                    if(b.id < firstId) firstId = b.id;
                }
            });
            if(actual > 1 && this.id != firstId){
                var self = this;
                Core.app.post(function(){ self.kill(); });
            }
        },

        onDestroyed: function(){
            this.super$onDestroyed();
            global = 0;
        },

        updateTile: function(){
            this.super$updateTile();

            // 每帧数世界实际数量（不依赖计数器）
            var actual = 0;
            var firstId = 999999999;
            Groups.build.each(function(b){
                if(b.block == 戴森云发射器){
                    actual++;
                    if(b.id < firstId) firstId = b.id;
                }
            });
            if(actual > 1 && this.id != firstId){
                this.kill();
                return;
            }

            // 发射逻辑
            if(this.launching){
                this.launchProgress += Time.delta / (1.5 * 60);
                if(this.launchProgress >= 1) this.launchProgress = 1;

                if(Mathf.chance(0.3)) Fx.smoke.at(this.x + Mathf.range(10), this.y + Mathf.range(10));
                if(Mathf.chance(0.1)) Fx.fire.at(this.x + Mathf.range(6), this.y + Mathf.range(6));
                if(Mathf.chance(0.05)) Fx.sparkShoot.at(this.x, this.y, Mathf.random(360));

                if(this.launchProgress >= 1){
                    this.launching = false;
                    global++;
                    Fx.shockwave.at(this.x, this.y);
                }
            }

            if(this.autoMode && !this.launching && global < solar){
                var hasBoard = this.items != null && this.items.get(customItems.电路板) >= 5;
                var hasSteel = this.items != null && this.items.get(customItems.硅钢) >= 5;
                var hasOil = this.liquids != null && this.liquids.get(Liquids.oil) >= 5;

                if(hasBoard && hasSteel && hasOil){
                    if(this.items) {
                        this.items.remove(customItems.电路板, 5);
                        this.items.remove(customItems.硅钢, 5);
                    }
                    if(this.liquids) {
                        this.liquids.remove(Liquids.oil, 5);
                    }
                    this.launching = true;
                    this.launchProgress = 0;
                    Fx.padlaunch.at(this.x, this.y);
                }
            }
        },

        acceptItem: function(source, item){
            if(item == customItems.电路板 || item == customItems.硅钢){
                if(!this.items) return true;
                return this.items.get(item) < this.block.itemCapacity;
            }
            return false;
        },

        acceptLiquid: function(source, liquid){
            if(liquid == Liquids.oil){
                if(!this.liquids) return true;
                return this.liquids.get(liquid) < this.block.liquidCapacity;
            }
            return false;
        },

        getPowerProduction: function(){
            return global * (70 / 60);
        },

        buildConfiguration: function(table){
            this.super$buildConfiguration(table);

            var pane = Core.atlas.find("pane");
            if(pane != null){
                table.background(new TextureRegionDrawable(pane));
            }

            table.margin(16);
            table.defaults().pad(6).left();

            var self = this;

            table.add("[accent]═══ 戴森云发射器 ═══").colspan(2).center().padBottom(10).row();

            table.add("[lightgray]当前太阳能板：").left();
            var countLabel = table.add("").left().get();
            countLabel.update(() => {
                countLabel.setText("[gold]" + global + " / " + solar +
                                  "\n[lightgray]发电量：" + (global * 70) + " 电力/秒");
            });
            table.row();

            table.add("[lightgray]物品：").left();
            var itemLabel = table.add("").left().get();
            itemLabel.update(() => {
                var hasBoard = self.items != null ? self.items.get(customItems.电路板) : 0;
                var hasSteel = self.items != null ? self.items.get(customItems.硅钢) : 0;
                itemLabel.setText(hasBoard + "/5 电路板, " + hasSteel + "/5 硅钢");
            });
            table.row();

            table.add("[lightgray]液体：").left();
            var liquidLabel = table.add("").left().get();
            liquidLabel.update(() => {
                var hasOil = self.liquids != null ? self.liquids.get(Liquids.oil) : 0;
                liquidLabel.setText(hasOil.toFixed(1) + " / 5 油");
            });
            table.row();

            var progressLabel = table.add("").colspan(2).left().padTop(8).get();
            progressLabel.update(() => {
                if(self.launching){
                    progressLabel.setText("[green]正在发射... " + Math.floor(self.launchProgress * 100) + "%");
                } else {
                    progressLabel.setText("[gray]就绪");
                }
            });
            table.row();

            table.table(cons(bt => {
                bt.button("发射", () => {
                    if(self.launching) return;
                    if(global >= solar) return;

                    var hasBoard = self.items != null && self.items.get(customItems.电路板) >= 5;
                    var hasSteel = self.items != null && self.items.get(customItems.硅钢) >= 5;
                    var hasOil = self.liquids != null && self.liquids.get(Liquids.oil) >= 5;

                    if(!hasBoard || !hasSteel || !hasOil){
                        Vars.ui.showInfoFade("[red]材料或液体不足！");
                        return;
                    }

                    if(self.items) {
                        self.items.remove(customItems.电路板, 5);
                        self.items.remove(customItems.硅钢, 5);
                    }
                    if(self.liquids) {
                        self.liquids.remove(Liquids.oil, 5);
                    }

                    self.launching = true;
                    self.launchProgress = 0;
                    Fx.padlaunch.at(self.x, self.y);
                }).size(140, 50).pad(4);

                bt.button(self.autoMode ? "[green]自动: 开" : "自动: 关", () => {
                    self.autoMode = !self.autoMode;
                }).size(140, 50).pad(4);
            })).colspan(2).padTop(10).row();

            table.table(cons(bt => {
                bt.button("[red]重置数量", () => {
                    global = 0;
                }).size(280, 50).pad(4);
            })).colspan(2).padTop(10).row();
        },

        write: function(write){
            this.super$write(write);
            write.s(global);
            write.bool(this.autoMode);
        },

        read: function(read, revision){
            this.super$read(read, revision);
            var 读到的数量 = read.s();
            if(读到的数量 > global){
                global = 读到的数量;
            }
            this.autoMode = read.bool();
        }
    }, 戴森云发射器);
});

module.exports = { 戴森云发射器: 戴森云发射器 };