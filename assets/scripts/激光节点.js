//部分代码来源于armored
const items = require("items");

const 激光节点 = extend(BeamNode, "激光节点", {
    hasPower: true,
    consumesPower: true,
    outputsPower: true,
    laserColor1: Color.valueOf("FFFFFF"),
    laserColor2: Color.valueOf("8CA9E8"),
    init: function() {
        this.super$init();
        this.consumePower(0.1);
    },
    setStats: function() {
        this.super$setStats();
        this.stats.add(Stat.powerUse, 6, StatUnit.powerSecond);
    }
});

let activeArcs = [];

激光节点.buildType = function() {
    return extend(BeamNode.BeamNodeBuild, 激光节点, {
        isActive: function() {
            return this.power != null && this.power.status >= 0.99;
        },

        draw: function() {
            this.super$draw();
            if (!this.isActive() || this.power.links == null) return;

            let links = this.power.links.toArray();
            let myTeam = this.team;

            let blink = 0.5 + Mathf.absin(Time.time, 10, 0.5);
            Draw.color(激光节点.laserColor2);
            Draw.alpha(blink * this.efficiency);

            for (let i = 0; i < links.length; i++) {
                let other = Vars.world.build(links[i]);
                if (other != null && other.team == myTeam
                    && other.id > this.id && other.block == this.block) {
                    Drawf.laser(
                        Core.atlas.find("laser"),
                        Core.atlas.find("laser-end"),
                        this.x, this.y,
                        other.x, other.y,
                        0.6 * this.efficiency
                    );
                }
            }

            this.drawPersistentArcs();
            Draw.reset();
        },

        drawPersistentArcs: function() {
            for (let i = activeArcs.length - 1; i >= 0; i--) {
                let arc = activeArcs[i];
                arc.life -= Time.delta;

                if (arc.life <= 0) {
                    activeArcs.splice(i, 1);
                    continue;
                }

                let alpha = arc.life / arc.maxLife;
                let visualAlpha = Interp.pow3Out.apply(alpha);

                Draw.color(激光节点.laserColor1);
                Draw.alpha(visualAlpha);
                Lines.stroke(arc.stroke * visualAlpha);

                for (let j = 0; j < arc.points.length - 1; j++) {
                    Lines.line(
                        arc.points[j].x, arc.points[j].y,
                        arc.points[j + 1].x, arc.points[j + 1].y
                    );
                }
            }
        },

        updateTile: function() {
            this.super$updateTile();
            if (!this.isActive() || this.power.links == null) return;

            let myTeam = this.team;
            let links = this.power.links.toArray();

            for (let i = 0; i < links.length; i++) {
                let other = Vars.world.build(links[i]);
                if (other != null && other.team == myTeam
                    && other.id > this.id && other.block == this.block) {

                    let x1 = this.x, y1 = this.y;
                    let x2 = other.x, y2 = other.y;

                    if (Mathf.chance(0.08)) {
                        this.createArcData(x1, y1, x2, y2);
                    }

                    if (Mathf.chance(0.35)) {
                        let pos = Mathf.random();
                        let fx = x1 + (x2 - x1) * pos;
                        let fy = y1 + (y2 - y1) * pos;
                        Fx.lightning.at(fx, fy, Mathf.random(360), 激光节点.laserColor2);
                    }
                }
            }
        },

        createArcData: function(x1, y1, x2, y2) {
            let dist = Mathf.dst(x1, y1, x2, y2);
            let segments = Math.max(3, Math.floor(dist / 12));
            let points = [{ x: x1, y: y1 }];

            for (let i = 1; i < segments; i++) {
                let rel = i / segments;
                let px = x1 + (x2 - x1) * rel + Mathf.range(12);
                let py = y1 + (y2 - y1) * rel + Mathf.range(6);
                points.push({ x: px, y: py });
            }
            points.push({ x: x2, y: y2 });

            activeArcs.push({
                points: points,
                life: 120,
                maxLife: 180,
                stroke: 1.2 + Mathf.random(1.0)
            });
        }
    });
};