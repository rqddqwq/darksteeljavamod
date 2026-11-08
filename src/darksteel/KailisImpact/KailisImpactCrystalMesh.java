package darksteel.KailisImpact;

import arc.graphics.Color;
import arc.graphics.GL20;
import arc.graphics.Gl;
import arc.graphics.Mesh;
import arc.graphics.VertexAttribute;
import arc.math.Rand;
import arc.math.geom.Mat3D;
import arc.math.geom.Vec3;
import arc.struct.FloatSeq;
import mindustry.graphics.Shaders;
import mindustry.graphics.g3d.PlanetMesh;
import mindustry.graphics.g3d.PlanetParams;
import mindustry.type.Planet;

/**
 * 撞击「凯利斯」用的血肉肿瘤网格。
 * <p>
 * 仿写自参考文件 {@code 塞普罗撞击晶体网格} 的渲染方式（同样继承 {@link PlanetMesh}、
 * 沿落点表面法线摆放、使用行星着色器），但形状从六棱水晶改成了肿瘤：
 * <ul>
 *   <li>一个大致球形的主瘤体，表面用低频正弦叠加出凹凸不平的肿块；</li>
 *   <li>主瘤体上再长出 7 块互相重叠的小瘤，形成菜花状轮廓；</li>
 *   <li>周围散落 11 颗更小的卫星瘤，像从主体扩散出去的病灶；</li>
 *   <li>颜色沿用本模组的血肉红：底部暗、顶部亮，越靠外自发光越强。</li>
 * </ul>
 * 网格坐标是行星本地坐标，渲染时由 {@code Planet#getTransform} 转到世界坐标。
 */
public class KailisImpactCrystalMesh extends PlanetMesh {
    /** 每个瘤体的纬线环数。 */
    private static final int rings = 8;

    /** 每个瘤体的经线分段数。 */
    private static final int segments = 12;

    /** 血肉色：暗血、静脉、鲜红。带 0x99 的透明度，给下面的发光色留出层次。 */
    private static final Color[] colors = new Color[]{
            Color.valueOf("3a060c99"),
            Color.valueOf("7d0f1c99"),
            Color.valueOf("c22a3f99")
    };

    /** 自发光色：越靠瘤体顶部越亮，像被血光照透的肿块。 */
    private static final Color[] emissiveColors = new Color[]{
            Color.valueOf("5c0710ff"),
            Color.valueOf("d61f3cff"),
            Color.valueOf("ff6b7fff")
    };

    public KailisImpactCrystalMesh(Planet planet, Vec3 surfaceNormal) {
        this.planet = planet;
        this.shader = Shaders.planet;
        this.mesh = build(planet, surfaceNormal);
    }

    @Override
    public void render(PlanetParams params, Mat3D projection, Mat3D transform) {
        // 肿瘤贴在星球表面，必须能看到背面，否则会有一半被裁掉
        Gl.disable(GL20.GL_CULL_FACE);
        super.render(params, projection, transform);
        Gl.enable(GL20.GL_CULL_FACE);
    }

    @Override
    public void preRender(PlanetParams params) {
        Shaders.planet.planet = this.planet;
        Shaders.planet.emissive = true;
        Shaders.planet.lightDir.set(this.planet.solarSystem.position)
                .sub(this.planet.position)
                .rotate(Vec3.Y, this.planet.getRotation())
                .nor();
        Shaders.planet.ambientColor.set(this.planet.solarSystem.lightColor);
    }

    private static Mesh build(Planet planet, Vec3 normal) {
        FloatSeq vertices = new FloatSeq();
        Rand rand = new Rand(1214869102L);

        Vec3 center = new Vec3(normal).nor();
        Vec3 tangent = tangent(center);
        Vec3 bitangent = new Vec3(center).crs(tangent).nor();

        // 与参考实现一致：底部略高于星球表面
        float baseRadius = planet.radius * 1.175F;
        float scale = planet.radius;

        // 主瘤体稍微鼓出表面
        Vec3 root = new Vec3(center).scl(baseRadius).mulAdd(center, scale * 0.05F);
        addTumorCluster(vertices, root, center, tangent, bitangent, scale * 0.23F, 1.0F, rand);

        // 周围一圈卫星瘤，贴着主瘤生长，避免看起来太分散
        for (int i = 0; i < 10; i++) {
            float angle = i * 360.0F / 10.0F + rand.range(24.0F);
            float distance = scale * rand.random(0.16F, 0.3F);
            Vec3 radial = localDirection(tangent, bitangent, angle);

            Vec3 blobCenter = new Vec3(root)
                    .mulAdd(radial, distance)
                    .mulAdd(center, scale * rand.random(-0.03F, 0.04F));

            float size = scale * rand.random(0.05F, 0.095F);
            addBlob(
                    vertices,
                    blobCenter,
                    center,
                    tangent,
                    bitangent,
                    size,
                    rand,
                    rand.random(0.55F, 0.95F),
                    rand.random(360.0F)
            );

            // 一部分卫星瘤上也冒一根小刺
            if (rand.chance(0.45F)) {
                Vec3 spikeDir = new Vec3(center).mulAdd(radial, rand.random(0.2F, 0.5F)).nor();
                addSpike(vertices, blobCenter, spikeDir, size * rand.random(1.0F, 1.6F),
                        size * rand.random(0.2F, 0.32F), rand, 0.8F);
            }
        }

        Mesh result = new Mesh(
                true,
                vertices.size / 8,
                0,
                new VertexAttribute[]{
                        VertexAttribute.position3,
                        VertexAttribute.normal,
                        VertexAttribute.color,
                        new VertexAttribute(4, 5121, true, "a_emissive")
                }
        );
        result.setVertices(vertices.items, 0, vertices.size);
        return result;
    }

    /** 主瘤体：一个大瘤加上一圈重叠的小瘤，拼成菜花状的肉团。 */
    private static void addTumorCluster(FloatSeq vertices, Vec3 center, Vec3 up, Vec3 tangent, Vec3 bitangent,
                                        float size, float glow, Rand rand) {
        addBlob(vertices, center, up, tangent, bitangent, size, rand, glow, rand.random(360.0F));

        for (int i = 0; i < 7; i++) {
            float angle = i * 360.0F / 7.0F + rand.range(40.0F);
            Vec3 radial = localDirection(tangent, bitangent, angle);

            Vec3 blobCenter = new Vec3(center)
                    .mulAdd(radial, size * rand.random(0.42F, 0.66F))
                    .mulAdd(up, size * rand.random(-0.18F, 0.2F));

            addBlob(
                    vertices,
                    blobCenter,
                    up,
                    tangent,
                    bitangent,
                    size * rand.random(0.34F, 0.55F),
                    rand,
                    glow * rand.random(0.7F, 1.0F),
                    rand.random(360.0F)
            );
        }

        // 主瘤体上冒出几根弯曲的尖刺
        for (int i = 0; i < 8; i++) {
            float angle = i * 360.0F / 8.0F + rand.range(45.0F);
            Vec3 radial = localDirection(tangent, bitangent, angle);

            Vec3 base = new Vec3(center)
                    .mulAdd(radial, size * rand.random(0.5F, 0.9F))
                    .mulAdd(up, size * rand.random(0.1F, 0.45F));

            Vec3 direction = new Vec3(up)
                    .mulAdd(radial, rand.random(0.25F, 0.75F))
                    .nor();

            addSpike(
                    vertices,
                    base,
                    direction,
                    size * rand.random(0.5F, 0.95F),
                    size * rand.random(0.08F, 0.14F),
                    rand,
                    glow
            );
        }
    }

    /** 从瘤体表面长出的短尖刺，稍微弯曲，像病灶上冒出的骨刺。 */
    private static void addSpike(FloatSeq vertices, Vec3 base, Vec3 direction, float length, float radius,
                                 Rand rand, float glow) {
        Vec3 axis = new Vec3(direction).nor();
        int spikeSides = 5;

        // 尖端稍微偏向一侧，避免直愣愣的圆锥
        Vec3 side = tangent(axis).rotate(axis, rand.random(360.0F));
        Vec3 bend = new Vec3(side).scl(length * rand.random(-0.3F, 0.3F));
        Vec3 middle = new Vec3(base).mulAdd(axis, length * 0.45F).add(new Vec3(bend).scl(0.4F));
        Vec3 tip = new Vec3(base).mulAdd(axis, length).add(bend);

        Vec3 right = tangent(axis).rotate(axis, rand.random(360.0F));
        Vec3[] bottom = new Vec3[spikeSides];
        Vec3[] shoulder = new Vec3[spikeSides];

        for (int i = 0; i < spikeSides; i++) {
            Vec3 radial = new Vec3(right).rotate(axis, i * 360.0F / spikeSides);
            bottom[i] = new Vec3(base).mulAdd(radial, radius * rand.random(0.85F, 1.15F));
            shoulder[i] = new Vec3(middle).mulAdd(radial, radius * 0.42F * rand.random(0.85F, 1.15F));
        }

        Color baseColor = colors[1];
        Color baseEmissive = new Color(emissiveColors[1]).a(glow * 0.7F);
        Color tipColor = colors[2];
        Color tipEmissive = new Color(emissiveColors[2]).a(glow);

        for (int i = 0; i < spikeSides; i++) {
            int next = (i + 1) % spikeSides;
            triangle(vertices, bottom[i], bottom[next], shoulder[next], baseColor, baseEmissive);
            triangle(vertices, bottom[i], shoulder[next], shoulder[i], baseColor, baseEmissive);
            triangle(vertices, shoulder[i], shoulder[next], tip, tipColor, tipEmissive);
        }
    }

    private static void triangle(FloatSeq vertices, Vec3 a, Vec3 b, Vec3 c, Color color, Color emissive) {
        Vec3 normal = new Vec3(b).sub(a).crs(new Vec3(c).sub(a)).nor();
        vertex(vertices, a, normal, color, emissive);
        vertex(vertices, b, normal, color, emissive);
        vertex(vertices, c, normal, color, emissive);
    }

    /**
     * 一个不规则的椭球瘤块。纬度/经度网格生成球面，半径用几层正弦叠加做出
     * 凹凸感；沿表面法线方向略压扁，让它更像贴在星球上鼓起来的一团肉。
     */
    private static void addBlob(FloatSeq vertices, Vec3 center, Vec3 up, Vec3 tangent, Vec3 bitangent,
                                float radius, Rand rand, float glow, float rotation) {
        Vec3 axisA = new Vec3(tangent).rotate(up, rotation);
        Vec3 axisB = new Vec3(bitangent).rotate(up, rotation);

        float phase1 = rand.random(0.0F, 6.2832F);
        float phase2 = rand.random(0.0F, 6.2832F);
        float phase3 = rand.random(0.0F, 6.2832F);
        float squash = rand.random(0.68F, 0.9F);

        int stride = segments + 1;
        Vec3[] positions = new Vec3[(rings + 1) * stride];
        Vec3[] normals = new Vec3[positions.length];

        for (int lat = 0; lat <= rings; lat++) {
            float v = (float) lat / rings;
            double theta = Math.PI * v - Math.PI / 2.0;
            double cosT = Math.cos(theta);
            double sinT = Math.sin(theta);

            for (int lon = 0; lon <= segments; lon++) {
                float u = (float) lon / segments;
                double phi = Math.PI * 2.0 * u;
                double cosP = Math.cos(phi);
                double sinP = Math.sin(phi);

                // 低频噪声：让表面鼓起一块块大小不一的肿块，而不是光滑的球
                float lump = 1.0F
                        + 0.17F * (float) Math.sin(theta * 2.3 + phase1)
                        + 0.12F * (float) Math.sin(phi * 2.6 + phase2)
                        + 0.07F * (float) Math.sin(theta * 4.9 + phi * 3.7 + phase3);

                float px = (float) (cosP * cosT);
                float py = (float) (sinP * cosT);
                float pz = (float) (sinT * squash);
                float r = radius * lump;

                Vec3 position = new Vec3(center)
                        .mulAdd(axisA, px * r)
                        .mulAdd(axisB, py * r)
                        .mulAdd(up, pz * r);

                // 椭球法线：三个轴按 1/squash 反向缩放
                Vec3 normal = new Vec3(axisA).scl(px)
                        .mulAdd(axisB, py)
                        .mulAdd(up, (float) (sinT / squash))
                        .nor();

                int index = lat * stride + lon;
                positions[index] = position;
                normals[index] = normal;
            }
        }

        // 底部暗、顶部亮，让瘤体有体积感
        Color[] rowColors = new Color[rings + 1];
        Color[] rowEmissive = new Color[rings + 1];
        for (int lat = 0; lat <= rings; lat++) {
            float v = (float) lat / rings;
            int colorIndex = Math.min(colors.length - 1, (int) (v * colors.length));
            rowColors[lat] = colors[colorIndex];
            rowEmissive[lat] = new Color(emissiveColors[colorIndex]).a(glow * (0.45F + 0.55F * v));
        }

        for (int lat = 0; lat < rings; lat++) {
            for (int lon = 0; lon < segments; lon++) {
                int i0 = lat * stride + lon;
                int i1 = i0 + 1;
                int i2 = (lat + 1) * stride + lon;
                int i3 = i2 + 1;

                vertex(vertices, positions[i0], normals[i0], rowColors[lat], rowEmissive[lat]);
                vertex(vertices, positions[i2], normals[i2], rowColors[lat + 1], rowEmissive[lat + 1]);
                vertex(vertices, positions[i1], normals[i1], rowColors[lat], rowEmissive[lat]);

                vertex(vertices, positions[i1], normals[i1], rowColors[lat], rowEmissive[lat]);
                vertex(vertices, positions[i2], normals[i2], rowColors[lat + 1], rowEmissive[lat + 1]);
                vertex(vertices, positions[i3], normals[i3], rowColors[lat + 1], rowEmissive[lat + 1]);
            }
        }
    }

    private static Vec3 localDirection(Vec3 tangent, Vec3 bitangent, float angle) {
        double radians = Math.toRadians(angle);
        return new Vec3(tangent)
                .scl((float) Math.cos(radians))
                .mulAdd(bitangent, (float) Math.sin(radians))
                .nor();
    }

    private static void vertex(FloatSeq vertices, Vec3 position, Vec3 normal, Color color, Color emissive) {
        vertices.add(position.x, position.y, position.z);
        vertices.add(normal.x, normal.y, normal.z);
        vertices.add(color.toFloatBits());
        vertices.add(emissive.toFloatBits());
    }

    private static Vec3 tangent(Vec3 normal) {
        Vec3 reference = Math.abs(normal.y) < 0.9F ? Vec3.Y : Vec3.X;
        return new Vec3(normal).crs(reference).nor();
    }
}
