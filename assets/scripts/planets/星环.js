var 凯利斯 = require("planets/凯利斯").凯利斯;

var 星环 = extend(Planet, "星环", 凯利斯, 0.05, {
    scale: 1,
    base: Blocks.snow,
    tint: Blocks.ice,
    tintThresh: 0.5,
    pieces: 200
});

星环.localizedName = "星环";
星环.orbitRadius = 0;
星环.hasAtmosphere = false;
星环.camRadius = 星环.scale;
星环.minZoom = 0.01;
星环.alwaysUnlocked = true;

星环.meshLoader = function(){
    var meshes = new Seq();
    var tinted = 星环.tint.mapColor;
    var color = 星环.base.mapColor;
    var rand = new Packages.arc.math.Rand(星环.id + 2);

    // 关键：这些类都在 g3d 子包
    var Vec2 = Packages.arc.math.geom.Vec2;
    var Vec3 = Packages.arc.math.geom.Vec3;
    var Mat3D = Packages.arc.math.geom.Mat3D;
    var g3d = Packages.mindustry.graphics.g3d;
    var MatMesh = g3d.MatMesh;
    var NoiseMesh = g3d.NoiseMesh;
    var GenericMesh = g3d.GenericMesh;

    for(var j = 0; j < 星环.pieces; j++){
        var v2 = new Vec2();
        v2.setToRandomDirection().setLength(rand.random(0.7, 1.3));

        var v22 = new Vec2(v2.y, rand.random(-0.1, 0.1));
        v22.rotate(60);

        meshes.add(new MatMesh(
            new NoiseMesh(
                星环, j + 1, 1,
                0.022 + rand.random(0.039) * 星环.scale,
                2, 0.6, 0.38, 20,
                color, tinted,
                3, 0.6, 0.38, 星环.tintThresh
            ),
            new Mat3D().setToTranslation(
                new Vec3(v2.x, v22.x, v22.y).scl(5)
            )
        ));
    }

    return new JavaAdapter(GenericMesh, {
        meshes: meshes.toArray(),
        render: function(params, projection, transform){
            for(var i = 0; i < this.meshes.length; i++){
                this.meshes[i].render(params, projection, transform);
            }
        }
    });
};

module.exports = { 星环: 星环 };