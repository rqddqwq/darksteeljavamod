package darksteel.content;

import arc.graphics.Color;
import arc.graphics.g2d.Draw;
import arc.graphics.g2d.Fill;
import arc.graphics.g2d.Lines;
import arc.math.Angles;
import arc.math.Mathf;
import arc.struct.LongMap;
import mindustry.Vars;
import mindustry.ai.types.HugAI;
import mindustry.entities.Effect;
import mindustry.entities.Puddles;
import mindustry.entities.abilities.Ability;
import mindustry.gen.CrawlUnit;
import mindustry.gen.Crawlc;
import mindustry.gen.Unit;
import mindustry.type.UnitType;
import mindustry.world.Tile;

/**
 * 玄钢重工 · 单位仓库。
 * <p>
 * 以后所有自定义单位都写在这个文件里，{@link #load()} 统一注册。
 * 目前包含：蜈蚣（分段爬行单位）。
 */
public final class Dunit {

   /** 蜈蚣（分段爬行单位）。 */
   public static UnitType centipede;

   public static final Effect bloodBurst = new Effect(90.0F, e -> {
      Draw.color(Liquid.blood.color);
      float f = e.fin();
      float fade = 1.0F - f;
      Draw.alpha(fade);
      Angles.randLenVectors(e.id, 36, 4.0F + f * 58.0F, (x, y) -> {
         float r = fade * Mathf.randomSeed(e.id + (long)(x * 131.0F) + (long)(y * 17.0F), 2.0F, 6.5F);
         Fill.circle(e.x + x, e.y + y - f * f * 16.0F, r);
      });
      Draw.alpha(fade * 0.9F);
      Angles.randLenVectors(e.id + 7, 28, 2.0F + f * 28.0F, (x, y) -> {
         float r = fade * Mathf.randomSeed(e.id + 31 + (long)(x * 71.0F) + (long)(y * 53.0F), 1.0F, 3.5F);
         Fill.circle(e.x + x, e.y + y - f * f * 8.0F, r);
      });
      Draw.alpha(fade * 0.85F);
      Fill.circle(e.x, e.y, fade * 30.0F);
      Draw.reset();
   });

   private Dunit() {
   }

   /** 注册全部单位。应在 {@code loadContent()} 中调用。 */
   public static void load() {
      loadCentipede();
   }

   private static void loadCentipede() {
      centipede = new CentipedeType("centipede") {
         {
            this.localizedName = "蜈蚣";
            this.constructor = CrawlUnit::create;
            this.health = 1500.0F;
            this.armor = 3.0F;
            this.hitSize = 16.0F;
            this.speed = 1.05F;
            this.rotateSpeed = 2.6F;
            this.omniMovement = false;
            this.segments = 12;
            this.drawBody = false;
            this.drawCell = false;
            this.crushDamage = 2.0F;
            this.targetAir = false;
            this.abilities.add(new BloodExplodeAbility());
            this.aiController = HugAI::new;
            this.envDisabled = 0;
            this.clipSize = 320.0F;
            this.segmentMag = 2.2F;
            this.segmentScl = 5.0F;
            this.segmentPhase = 3.2F;
            this.alwaysUnlocked = true;
            this.hidden = false;
         }
      };
   }

   public static class BloodExplodeAbility extends Ability {
      public float amount = 1200.0F;
      public float spread = 2.0F;

      public void death(Unit unit) {
         Dunit.bloodBurst.at(unit.x, unit.y, unit.rotation);
         int tx = unit.tileX();
         int ty = unit.tileY();
         int rad = Math.max((int)(unit.hitSize / 8.0F * this.spread), 1);
         float total = 0.0F;

         for (int x = -rad; x <= rad; x++) {
            for (int y = -rad; y <= rad; y++) {
               float d = (float)Math.sqrt(x * x + y * y) / rad;
               if (d <= 1.0F) {
                  total += 1.0F - d;
               }
            }
         }

         if (!(total <= 0.0F)) {
            for (int x = -rad; x <= rad; x++) {
               for (int y = -rad; y <= rad; y++) {
                  float d = (float)Math.sqrt(x * x + y * y) / rad;
                  if (!(d > 1.0F)) {
                     Tile tile = Vars.world.tile(tx + x, ty + y);
                     if (tile != null) {
                        Puddles.deposit(tile, Liquid.blood, this.amount * (1.0F - d) / total);
                     }
                  }
               }
            }
         }
      }
   }

   public static class CentipedeType extends UnitType {
      public float bodyScale = 0.46F;
      public float trailStep = 2.0F;
      public int trailMax = 220;
      private final Color shell = Color.valueOf("4a1e22");
      private final Color shellDark = Color.valueOf("2a1014");
      private final Color plate = Color.valueOf("7a3438");
      private final Color legs = Color.valueOf("b07a4a");
      private final Color eye = Color.valueOf("ffd35e");
      private final LongMap<Trail> trails = new LongMap();

      public CentipedeType(String name) {
         super(name);
      }

      public void drawCrawl(Crawlc crawl) {
         Unit unit = (Unit)crawl;
         int n = Math.max(2, this.segments);
         float segLen = this.hitSize * this.bodyScale;
         float bodyLen = segLen * (n - 1);
         float time = crawl.crawlTime();
         Trail trail = (Trail)this.trails.get(unit.id);
         if (trail == null) {
            trail = new Trail(this.trailMax, this.trailStep, bodyLen, unit.x, unit.y, unit.rotation);
            this.trails.put(unit.id, trail);
         } else {
            trail.update(unit.x, unit.y, unit.rotation);
         }

         trail.add(unit.x, unit.y);
         float[] xs = new float[n];
         float[] ys = new float[n];
         float[] rots = new float[n];
         xs[0] = unit.x;
         ys[0] = unit.y;
         float acc = 0.0F;
         int b = 0;

         for (int i = 1; i < n; i++) {
            float target = i * segLen;

            while (b < trail.count - 1) {
               float d = Mathf.dst(trail.x(b), trail.y(b), trail.x(b + 1), trail.y(b + 1));
               if (acc + d >= target) {
                  break;
               }

               acc += d;
               b++;
            }

            if (b < trail.count - 1) {
               float x1 = trail.x(b);
               float y1 = trail.y(b);
               float x2 = trail.x(b + 1);
               float y2 = trail.y(b + 1);
               float d = Mathf.dst(x1, y1, x2, y2);
               float f = d > 1.0E-4F ? Mathf.clamp((target - acc) / d, 0.0F, 1.0F) : 0.0F;
               xs[i] = Mathf.lerp(x1, x2, f);
               ys[i] = Mathf.lerp(y1, y2, f);
            } else {
               xs[i] = unit.x - Angles.trnsx(unit.rotation, target);
               ys[i] = unit.y - Angles.trnsy(unit.rotation, target);
            }
         }

         float[] tx = (float[])xs.clone();
         float[] ty = (float[])ys.clone();

         for (int pass = 0; pass < 2; pass++) {
            for (int i = 1; i < n - 1; i++) {
               xs[i] = (tx[i - 1] + tx[i] * 2.0F + tx[i + 1]) * 0.25F;
               ys[i] = (ty[i - 1] + ty[i] * 2.0F + ty[i + 1]) * 0.25F;
            }

            System.arraycopy(xs, 0, tx, 0, n);
            System.arraycopy(ys, 0, ty, 0, n);
         }

         rots[0] = unit.rotation;

         for (int i = 1; i < n - 1; i++) {
            rots[i] = Angles.angle(xs[i + 1], ys[i + 1], xs[i - 1], ys[i - 1]);
         }

         rots[n - 1] = Angles.angle(xs[n - 1], ys[n - 1], xs[n - 2], ys[n - 2]);

         for (int i = 1; i < n; i++) {
            float t = (float)i / (n - 1);
            float sway = Mathf.sin(time + i * this.segmentPhase, this.segmentScl, this.segmentMag * 0.55F) * (0.15F + 0.55F * t);
            xs[i] += Angles.trnsx(rots[i] + 90.0F, sway);
            ys[i] += Angles.trnsy(rots[i] + 90.0F, sway);
         }

         float headR = this.hitSize * 0.52F;
         float tailR = this.hitSize * 0.24F;

         for (int i = 1; i < n; i++) {
            float t = (float)i / (n - 1);
            float r = Mathf.lerp(headR, tailR, t);
            float legLen = this.hitSize * (1.05F - 0.35F * t);
            float thick = Mathf.lerp(2.4F, 1.3F, t);

            for (int side = -1; side <= 1; side += 2) {
               float phase = time * 1.6F + i * 1.15F + (side > 0 ? 0.0F : (float) Math.PI);
               float a = rots[i] + side * 90.0F + Mathf.sin(phase) * 34.0F;
               float sx = xs[i] + Angles.trnsx(a, r * 0.55F);
               float sy = ys[i] + Angles.trnsy(a, r * 0.55F);
               float kx = sx + Angles.trnsx(a - side * 20.0F, legLen * 0.55F);
               float ky = sy + Angles.trnsy(a - side * 20.0F, legLen * 0.55F);
               float ex = kx + Angles.trnsx(a + side * 25.0F, legLen * 0.55F);
               float ey = ky + Angles.trnsy(a + side * 25.0F, legLen * 0.55F);
               Lines.stroke(thick, this.legs);
               Lines.line(sx, sy, kx, ky);
               Lines.line(kx, ky, ex, ey);
            }
         }

         for (int i = n - 1; i >= 0; i--) {
            float t = (float)i / (n - 1);
            float r = Mathf.lerp(headR, tailR, t);
            Draw.color(this.shellDark);
            Fill.circle(xs[i], ys[i], r + 1.6F);
            Draw.color(this.shell);
            Fill.circle(xs[i], ys[i], r);
            Draw.color(this.plate);
            Fill.circle(xs[i], ys[i], r * 0.5F);
         }

         float hr = headR;
         Lines.stroke(2.0F, this.legs);

         for (int side = -1; side <= 1; side += 2) {
            float base = rots[0] + side * 34.0F + Mathf.sin(time * 0.9F + side) * 7.0F;
            float ax = xs[0] + Angles.trnsx(base, hr * 0.5F);
            float ay = ys[0] + Angles.trnsy(base, hr * 0.5F);
            float mx = ax + Angles.trnsx(base - side * 12.0F, this.hitSize * 0.75F);
            float my = ay + Angles.trnsy(base - side * 12.0F, this.hitSize * 0.75F);
            float ex = mx + Angles.trnsx(base + side * 18.0F, this.hitSize * 0.6F);
            float ey = my + Angles.trnsy(base + side * 18.0F, this.hitSize * 0.6F);
            Lines.line(ax, ay, mx, my);
            Lines.line(mx, my, ex, ey);
         }

         float fx = Angles.trnsx(rots[0], hr * 0.5F);
         float fy = Angles.trnsy(rots[0], hr * 0.5F);
         float px = Angles.trnsx(rots[0] + 90.0F, hr * 0.4F);
         float py = Angles.trnsy(rots[0] + 90.0F, hr * 0.4F);
         Draw.color(this.eye);
         Fill.circle(xs[0] + fx + px, ys[0] + fy + py, hr * 0.2F);
         Fill.circle(xs[0] + fx - px, ys[0] + fy - py, hr * 0.2F);
         Draw.reset();
      }
   }

   static final class Trail {
      final float[] xs;
      final float[] ys;
      final float step;
      final float bodyLen;
      int count;
      int head;

      Trail(int max, float step, float bodyLen, float x, float y, float angle) {
         this.xs = new float[max];
         this.ys = new float[max];
         this.step = step;
         this.bodyLen = bodyLen;
         this.reset(x, y, angle);
      }

      float x(int back) {
         return this.xs[Math.floorMod(this.head - back, this.xs.length)];
      }

      float y(int back) {
         return this.ys[Math.floorMod(this.head - back, this.ys.length)];
      }

      void add(float x, float y) {
         if (this.count > 0) {
            float dx = x - this.x(0);
            float dy = y - this.y(0);
            if (dx * dx + dy * dy < this.step * this.step) {
               return;
            }
         }

         this.head = (this.head + 1) % this.xs.length;
         this.xs[this.head] = x;
         this.ys[this.head] = y;
         if (this.count < this.xs.length) {
            this.count++;
         }
      }

      void update(float x, float y, float angle) {
         if (this.count == 0) {
            this.reset(x, y, angle);
         } else {
            float dx = x - this.x(0);
            float dy = y - this.y(0);
            if (dx * dx + dy * dy > 25600.0F) {
               this.reset(x, y, angle);
            }
         }
      }

      void reset(float x, float y, float angle) {
         this.count = 0;
         this.head = 0;
         this.xs[0] = x;
         this.ys[0] = y;
         this.count = 1;

         for (float d = this.step; d <= this.bodyLen + this.step; d += this.step) {
            this.add(x - Angles.trnsx(angle, d), y - Angles.trnsy(angle, d));
         }
      }
   }
}
