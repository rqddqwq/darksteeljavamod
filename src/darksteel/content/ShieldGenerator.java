package darksteel.content;

import arc.Core;
import arc.audio.Sound;
import arc.func.Cons;
import arc.graphics.Color;
import arc.graphics.g2d.Draw;
import arc.graphics.g2d.Lines;
import arc.math.Mathf;
import arc.scene.ui.layout.Table;
import arc.util.Strings;
import arc.util.Time;
import mindustry.content.Fx;
import mindustry.entities.abilities.Ability;
import mindustry.gen.Bullet;
import mindustry.gen.Groups;
import mindustry.gen.Sounds;
import mindustry.gen.Unit;
import mindustry.graphics.Layer;

/**
 * 分段式旋转护盾。
 * 每段护盾是一段与单位同心的圆弧的切线（即正多边形的一条边），
 * 被打碎后进入冷却，冷却结束再从 0 恢复耐久。
 */
class ShieldState {
    /** 每段护盾当前耐久。 */
    public final float[] hp;
    /** 每段护盾剩余冷却（帧）。 */
    public final float[] cd;
    /** 每段护盾命中闪光，仅用于绘制。 */
    public final float[] flash;
    /** 整体旋转角度（度）。 */
    public float rot;

    public ShieldState(int count) {
        hp = new float[count];
        cd = new float[count];
        flash = new float[count];
    }
}

public class ShieldGenerator extends Ability {
    /** 护盾分段数（至少 3 段才能围成一圈）。 */
    public int shieldCount = 3;
    /** 每段护盾的最大耐久。 */
    public float maxShieldPer = 120f;
    /** 每帧回复的耐久。 */
    public float regenSpeed = 4f;
    /** 每段护盾实际覆盖的角度占所在扇区的比例（0~1）。 */
    public float sectorFraction = 0.7f;
    /** 绘制线宽。 */
    public float shieldThickness = 10f;
    /** 旋转速度（度/帧）。 */
    public float rotateSpeed = 1.2f;
    /** 一段护盾破碎后的恢复冷却（帧）。 */
    public float shieldBreakCooldown = 180f;
    /** 护盾线到单位中心的距离。 */
    public float shieldRadius = 42f;
    /** 碰撞判定厚度（单侧）。 */
    public float shieldHitWidth = 8f;
    /** 命中时反弹子弹（而不是吸收）的概率。 */
    public float reflectChance = 0f;

    public Sound hitSound = Sounds.shieldHit;
    public Sound breakSound = Sounds.shieldBreakSmall;
    public float hitSoundVolume = 0.12f;

    /**
     * 每帧状态。能力实例会被 UnitType 复制给每个单位，
     * 但单位对象会被对象池复用，所以必须在 created() 里重置。
     */
    protected transient ShieldState state;

    private static final Color defaultShieldColor = Color.valueOf("ffe48c");
    /** 空间查询外扩余量，避免高速子弹在一帧内飞出查询范围。 */
    private static final float queryPadding = 64f;

    // Groups.bullet.intersect 的静态回调参数，避免每帧创建 lambda。
    private static Unit paramUnit;
    private static ShieldGenerator paramField;
    private static float paramSectorAngle, paramHalfLen;

    private static final Cons<Bullet> shieldConsumer = bullet -> {
        if (paramField != null) {
            paramField.tryBlock(paramUnit, bullet, paramSectorAngle, paramHalfLen);
        }
    };

    @Override
    public void created(Unit unit) {
        resetState();
    }

    private void resetState() {
        int count = Math.max(shieldCount, 0);
        state = new ShieldState(count);
        for (int i = 0; i < count; i++) {
            state.hp[i] = maxShieldPer;
        }
        state.rot = 0f;
    }

    @Override
    public void update(Unit unit) {
        if (!unit.isValid()) return;

        int count = Math.max(shieldCount, 0);
        if (count == 0) return;

        float delta = Time.delta;

        if (state == null || state.hp.length != count) {
            resetState();
        }

        // 取模，避免角度无限增长
        state.rot = (state.rot + rotateSpeed * delta) % 360f;

        // 冷却、回复、命中闪光衰减
        for (int i = 0; i < count; i++) {
            if (state.cd[i] > 0f) {
                state.cd[i] = Math.max(state.cd[i] - delta, 0f);
                state.hp[i] = 0f;
            } else if (state.hp[i] < maxShieldPer) {
                state.hp[i] = Math.min(state.hp[i] + regenSpeed * delta, maxShieldPer);
            } else if (state.hp[i] > maxShieldPer) {
                state.hp[i] = maxShieldPer;
            }

            state.flash[i] = Math.max(state.flash[i] - delta * 0.08f, 0f);
        }

        float sectorAngle = 360f / count;
        float halfLen = halfLen(sectorAngle);

        // 能覆盖到的最远距离是盾段端点，用它做粗筛半径
        float reach = Mathf.sqrt(shieldRadius * shieldRadius + halfLen * halfLen);
        float detectRadius = reach + shieldHitWidth + queryPadding;

        paramUnit = unit;
        paramField = this;
        paramSectorAngle = sectorAngle;
        paramHalfLen = halfLen;
        try {
            Groups.bullet.intersect(unit.x - detectRadius, unit.y - detectRadius, detectRadius * 2f, detectRadius * 2f, shieldConsumer);
        } finally {
            paramUnit = null;
            paramField = null;
        }
    }

    /** 盾段半长：以半径为单位外的切线构造正多边形的一条边。 */
    private float halfLen(float sectorAngle) {
        // 限制在 85° 以内，避免段数太少时 tan 溢出或盾段方向反转
        float halfDeg = Mathf.clamp(sectorAngle * Mathf.clamp(sectorFraction, 0.05f, 1f) * 0.5f, 0.5f, 85f);
        return shieldRadius * (float) Math.tan(halfDeg * Mathf.degRad);
    }

    private void tryBlock(Unit unit, Bullet bullet, float sectorAngle, float halfLen) {
        if (bullet == null || !bullet.isAdded()) return;
        if (bullet.team == unit.team || !bullet.type.absorbable) return;

        // 子弹本帧走过的线段。只检查落点会让高速子弹直接穿过护盾。
        float px = bullet.x - bullet.vel.x * Time.delta;
        float py = bullet.y - bullet.vel.y * Time.delta;

        for (int i = 0; i < state.hp.length; i++) {
            if (state.hp[i] <= 0f || state.cd[i] > 0f) continue;

            float rad = (state.rot + sectorAngle * i) * Mathf.degRad;
            float cos = Mathf.cos(rad), sin = Mathf.sin(rad);

            // 圆在角度 rad 处的切线：中点在半径 shieldRadius 上，方向垂直于半径
            float cx = unit.x + cos * shieldRadius;
            float cy = unit.y + sin * shieldRadius;
            float sx1 = cx - sin * halfLen;
            float sy1 = cy + cos * halfLen;
            float sx2 = cx + sin * halfLen;
            float sy2 = cy - cos * halfLen;

            if (segSegDist(px, py, bullet.x, bullet.y, sx1, sy1, sx2, sy2) > shieldHitWidth) continue;

            onHit(unit, bullet, i, rad, sx1, sy1, sx2, sy2);

            // 一颗子弹一帧最多打中一段护盾
            return;
        }
    }

    private void onHit(Unit unit, Bullet bullet, int index, float rad,
                       float sx1, float sy1, float sx2, float sy2) {
        state.flash[index] = 1f;

        if (reflectChance > 0f && Mathf.random() < reflectChance) {
            reflect(bullet, sx1, sy1, sx2, sy2);

            // 沿护盾外法线推出判定范围，避免下一帧再次命中同一段
            float push = shieldHitWidth + 2f;
            bullet.x += Mathf.cos(rad) * push;
            bullet.y += Mathf.sin(rad) * push;
            return;
        }

        // 使用盾伤（会应用 shieldDamageMultiplier），而不是裸伤害
        float damage = Math.max(bullet.type.shieldDamage(bullet), 0f);
        float hp = state.hp[index] - damage;

        if (hp <= 0f) {
            state.hp[index] = 0f;
            state.cd[index] = shieldBreakCooldown;
            if (breakSound != null) breakSound.at(unit.x, unit.y);
            Fx.shieldBreak.at(unit.x, unit.y, shieldRadius, colorFor(unit), this);
        } else {
            state.hp[index] = hp;
        }

        if (hitSound != null) {
            hitSound.at(bullet.x, bullet.y, 1f + Mathf.range(0.1f), hitSoundVolume);
        }
        Fx.absorb.at(bullet);
        bullet.absorb();
    }

    /** 沿盾段切线反射速度，保持速率不变。 */
    private static void reflect(Bullet bullet, float sx1, float sy1, float sx2, float sy2) {
        float tx = sx2 - sx1, ty = sy2 - sy1;
        float len = Mathf.sqrt(tx * tx + ty * ty);
        if (len < 0.0001f) return;

        tx /= len;
        ty /= len;

        float dot = bullet.vel.x * tx + bullet.vel.y * ty;
        bullet.vel.x = 2f * dot * tx - bullet.vel.x;
        bullet.vel.y = 2f * dot * ty - bullet.vel.y;
    }

    @Override
    public void addStats(Table t) {
        super.addStats(t);

        t.add(Core.bundle.format("ability.shieldgenerator.shieldcount", shieldCount));

        t.row();
        t.add(Core.bundle.format("ability.shieldgenerator.shieldhealth", Strings.autoFixed(maxShieldPer, 1)));

        t.row();
        t.add(Core.bundle.format("ability.shieldgenerator.regen", Strings.autoFixed(regenSpeed * 60f, 1)));

        t.row();
        t.add(Core.bundle.format("ability.shieldgenerator.cooldown", Strings.autoFixed(shieldBreakCooldown / 60f, 1)));
    }

    @Override
    public void draw(Unit unit) {
        if (state == null || !unit.isValid()) return;

        int count = state.hp.length;
        if (count == 0) return;

        Color color = colorFor(unit);
        float sectorAngle = 360f / count;
        float halfLen = halfLen(sectorAngle);

        Draw.z(Layer.shields);

        for (int i = 0; i < count; i++) {
            if (state.hp[i] <= 0f || state.cd[i] > 0f) continue;

            float ratio = maxShieldPer <= 0f ? 0f : Mathf.clamp(state.hp[i] / maxShieldPer);
            float alpha = Math.min(0.25f + 0.45f * ratio + 0.3f * state.flash[i], 1f);

            float rad = (state.rot + sectorAngle * i) * Mathf.degRad;
            float cos = Mathf.cos(rad), sin = Mathf.sin(rad);

            float cx = unit.x + cos * shieldRadius;
            float cy = unit.y + sin * shieldRadius;
            float sx1 = cx - sin * halfLen;
            float sy1 = cy + cos * halfLen;
            float sx2 = cx + sin * halfLen;
            float sy2 = cy - cos * halfLen;

            Draw.color(color, alpha);
            Lines.stroke(shieldThickness);
            Lines.line(sx1, sy1, sx2, sy2);
        }

        Draw.reset();
    }

    private static Color colorFor(Unit unit) {
        if (unit.type != null && unit.type.shieldColor != null) {
            return unit.type.shieldColor;
        }
        if (unit.team != null && unit.team.color != null) {
            return unit.team.color;
        }
        return defaultShieldColor;
    }

    // ---------------- 几何工具 ----------------

    /** 点到线段的最短距离。 */
    private static float pointSegDist(float px, float py, float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len2 = dx * dx + dy * dy;
        if (len2 < 0.0001f) return Mathf.dst(px, py, x1, y1);

        float t = Mathf.clamp(((px - x1) * dx + (py - y1) * dy) / len2, 0f, 1f);
        return Mathf.dst(px, py, x1 + t * dx, y1 + t * dy);
    }

    private static float cross(float ax, float ay, float bx, float by, float cx, float cy) {
        return (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
    }

    private static boolean segmentsIntersect(float ax, float ay, float bx, float by,
                                             float cx, float cy, float dx, float dy) {
        float d1 = cross(cx, cy, dx, dy, ax, ay);
        float d2 = cross(cx, cy, dx, dy, bx, by);
        float d3 = cross(ax, ay, bx, by, cx, cy);
        float d4 = cross(ax, ay, bx, by, dx, dy);

        return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f))
                && ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f));
    }

    /** 两线段之间的最短距离；相交时为 0。 */
    private static float segSegDist(float ax, float ay, float bx, float by,
                                    float cx, float cy, float dx, float dy) {
        if (segmentsIntersect(ax, ay, bx, by, cx, cy, dx, dy)) return 0f;

        float dist = pointSegDist(ax, ay, cx, cy, dx, dy);
        dist = Math.min(dist, pointSegDist(bx, by, cx, cy, dx, dy));
        dist = Math.min(dist, pointSegDist(cx, cy, ax, ay, bx, by));
        dist = Math.min(dist, pointSegDist(dx, dy, ax, ay, bx, by));
        return dist;
    }

    @Override
    public String toString() {
        return "ShieldGenerator";
    }
}
