package org.agmas.morpheus.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * 圆舞曲状态条。两种视角：
 *  - 莫菲丝自己：银灰条按剩余时间缩。
 *  - 其余非杀手阵营：银灰满条，条内叠一个靛蓝 ∞。
 * 颜色全程固定 0xFFC8CCD6，不沿用疯魔那套六档变色。
 * ∞ 不是字体字符，是自采样矩形拼的闭合曲线（StatusBarHUD 只有 fill，没有画弧接口）。
 */
@Environment(EnvType.CLIENT)
public final class WaltzHud {

    private static final int BAR_W = 220;
    private static final int BAR_H = 12;
    private static final int BASE_Y = 20;
    private static final int BORDER = 0xFF3A3B3E;
    private static final int BACKGROUND = 0xFF1A1A2E;
    private static final int BAR_COLOR = 0xFFC8CCD6;
    private static final int ARC_COLOR = 0xFF7C97DA;
    private static final int ARC_TRACK = 0xFF34385A;
    /** 亮弧占全长 95%，缺口 5%（主人定的）。 */
    private static final float ARC_FRAC = 0.95F;
    private static final long CYCLE_MS = 1500L;
    private static final int SAMPLES = 300;

    private static boolean dancing = false;
    /** 舞曲结束的墙钟时刻（毫秒）。负值表满条加 ∞。 */
    private static long endTimeMs = 0L;
    private static long totalMs = 1L;

    private WaltzHud() {
    }

    /** 圆舞曲 HUD 是否在显示。音乐那条条件音复用这个标志，不再单独推一份状态。 */
    public static boolean isDancing() {
        return dancing;
    }

    /**
     * 改对表之后不再本地自减：每帧拿 endTimeMs 跟当前墙钟比，
     * 所以掉 tick 也不影响数字，服务端也就不需要低频校正包了。
     */
    public static void apply(boolean on, long endMs, long totalMsIn) {
        dancing = on;
        endTimeMs = endMs;
        totalMs = totalMsIn <= 0L ? 1L : totalMsIn;
    }

    public static void render(GuiGraphics gfx, DeltaTracker tracker) {
        if (!dancing) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }
        int screenW = mc.getWindow().getGuiScaledWidth();
        int x = (screenW - BAR_W) / 2;
        int y = BASE_Y;

        gfx.fill(x - 1, y - 1, x + BAR_W + 1, y + BAR_H + 1, BORDER);
        gfx.fill(x, y, x + BAR_W, y + BAR_H, BACKGROUND);

        if (endTimeMs < 0L) {
            // 满条 + ∞
            gfx.fill(x, y, x + BAR_W, y + BAR_H, BAR_COLOR);
            drawInfinity(gfx, x + BAR_W / 2, y + BAR_H / 2);
            return;
        }

        long leftMs = endTimeMs - System.currentTimeMillis();
        float ratio = Math.max(0.0F, Math.min(1.0F, leftMs / (float) totalMs));
        int w = Math.round(BAR_W * ratio);
        if (w > 0) {
            gfx.fill(x, y, x + w, y + BAR_H, BAR_COLOR);
            // 百分比放在条头右侧：条越短离得越远，不会盖住进度
            String pct = Math.round(ratio * 100.0F) + "%";
            gfx.drawString(mc.font, pct, x + BAR_W - mc.font.width(pct), y - 10,
                    BAR_COLOR, false);
        }
    }

    /** 95% 亮弧绕闭合曲线跑，缺口 5%，一圈 1.5 秒。 */
    private static void drawInfinity(GuiGraphics gfx, int cx, int cy) {
        // 实测画出来宽 26、高 10，条高 12 塞得下。
        // 宽 = iw（cos 峰值乘 iw*0.5 再乘 2），高只有 ih/2（sin*cos 峰值是 0.5），所以 ih 要给两倍。
        float iw = 26.0F;
        float ih = 20.0F;
        double phase = ((System.currentTimeMillis() % CYCLE_MS) / (double) CYCLE_MS) * Math.PI * 2.0;
        double gapStart = phase;

        for (int i = 0; i < SAMPLES; i++) {
            double t = (i / (double) SAMPLES) * Math.PI * 2.0;
            float px = cx + (float) (Math.cos(t) * iw * 0.5F);
            float py = cy + (float) (Math.sin(t) * Math.cos(t) * ih * 0.5F);
            double d = (t - gapStart);
            while (d < 0) {
                d += Math.PI * 2.0;
            }
            boolean lit = d <= ARC_FRAC * Math.PI * 2.0;
            int col = lit ? ARC_COLOR : ARC_TRACK;
            gfx.fill(Math.round(px), Math.round(py), Math.round(px) + 1, Math.round(py) + 1, col);
        }
    }
}
