import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 发光点阵无穷图标的确定性栅格处理：只做缩放、居中与合成，不改变母版内容，不计入生成式编辑。
 *
 * 用法（仓库根目录）：java scripts/branding/GlowIcon.java
 * 输入：assets/branding/infinity-glow-master.png（带透明通道的母版）。
 * 输出：
 *   assets/branding/launcher-foreground/<密度>.png  自适应图标前景，108dp 画布，符号落在 66dp 安全圆内；
 *   assets/branding/infinity-glow-icon.png          512 × 512 展示图，深蓝圆角底，取中心 72dp 可见区；
 *   assets/branding/infinity-deck-macos.icns        macOS 多分辨率应用图标（遵循 Apple 824/1024 连续圆角网格，在 macOS 主机经 iconutil 打包）；
 *   native-ui/desktopApp/src/main/resources/icons/infinity-deck-512.png  桌面运行期窗口与 Dock 图标；
 *   assets/branding/build/glow-preview-circle.png    圆形遮罩预览，只用于人工检查，不入库。
 */
public final class GlowIcon {
    /** 统计符号范围时忽略的低透明度光晕。 */
    private static final int ALPHA_THRESHOLD = 40;
    /** 符号外接圆半径（dp），留出光晕余量，小于 33dp 安全圆半径。 */
    private static final double SYMBOL_RADIUS_DP = 31.0;
    private static final double CANVAS_DP = 108.0;
    private static final double VISIBLE_DP = 72.0;
    /** Apple macOS App Icon 网格比例：1024px 画布内居中 824px 连续圆角矩形主体（四周留白 100px，圆角 185px）。 */
    private static final double MACOS_BODY_RATIO = 824.0 / 1024.0;
    private static final double MACOS_CORNER_RADIUS_RATIO = 185.0 / 824.0;

    public static void main(String[] args) throws Exception {
        File root = new File(args.length > 0 ? args[0] : ".");
        BufferedImage master = toPremultiplied(ImageIO.read(new File(root, "assets/branding/infinity-glow-master.png")));
        Fit fit = Fit.measure(master);

        Map<String, Double> densities = new LinkedHashMap<>();
        densities.put("mdpi", 1.0);
        densities.put("hdpi", 1.5);
        densities.put("xhdpi", 2.0);
        densities.put("xxhdpi", 3.0);
        densities.put("xxxhdpi", 4.0);
        File launcherDir = new File(root, "assets/branding/launcher-foreground");
        launcherDir.mkdirs();
        for (Map.Entry<String, Double> density : densities.entrySet()) {
            int size = (int) Math.round(CANVAS_DP * density.getValue());
            BufferedImage canvas = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
            drawSymbol(canvas, master, fit, size / CANVAS_DP, size / 2.0, size / 2.0);
            ImageIO.write(toStraight(canvas), "png", new File(launcherDir, density.getKey() + ".png"));
        }

        // 展示图：可见区 72dp 映射到 512px，背景沿用自适应图标的深蓝径向渐变。
        int display = 512;
        double pxPerDp = display / VISIBLE_DP;
        BufferedImage tile = new BufferedImage(display, display, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = quality(tile.createGraphics());
        double offset = (CANVAS_DP - VISIBLE_DP) / 2.0;
        RadialGradientPaint background = new RadialGradientPaint(
                new Point2D.Double((54.0 - offset) * pxPerDp, (46.0 - offset) * pxPerDp), (float) (76.0 * pxPerDp),
                new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(0x18204A), new Color(0x0B0F26), new Color(0x04050C)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE);
        g.setPaint(background);
        double corner = display * 0.45;
        g.fill(new RoundRectangle2D.Double(0, 0, display, display, corner, corner));
        g.setComposite(AlphaComposite.SrcAtop);
        g.dispose();
        drawSymbol(tile, master, fit, pxPerDp, display / 2.0, display / 2.0);
        ImageIO.write(toStraight(tile), "png", new File(root, "assets/branding/infinity-glow-icon.png"));

        // 圆形遮罩预览：模拟启动器的圆形裁切，检查安全区。
        BufferedImage preview = new BufferedImage(display, display, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D p = quality(preview.createGraphics());
        p.setPaint(background);
        p.fill(new java.awt.geom.Ellipse2D.Double(0, 0, display, display));
        p.dispose();
        drawSymbol(preview, master, fit, pxPerDp, display / 2.0, display / 2.0);
        File previewDir = new File(root, "assets/branding/build");
        previewDir.mkdirs();
        ImageIO.write(toStraight(preview), "png", new File(previewDir, "glow-preview-circle.png"));

        // macOS 原生应用图标集（10 档标准分辨率 + 桌面运行期 512px PNG + iconutil 生成 .icns）。
        generateMacOsIconAssets(root, master, fit);

        System.out.printf("符号中心 (%.1f, %.1f)，外接半径 %.1fpx，缩放到 %.1fdp%n", fit.centerX, fit.centerY, fit.radius, SYMBOL_RADIUS_DP);
    }

    private static void generateMacOsIconAssets(File root, BufferedImage master, Fit fit) throws Exception {
        File iconsetDir = new File(root, "assets/branding/build/infinity-deck-macos.iconset");
        iconsetDir.mkdirs();
        Map<String, Integer> slots = new LinkedHashMap<>();
        slots.put("icon_16x16.png", 16);
        slots.put("icon_16x16@2x.png", 32);
        slots.put("icon_32x32.png", 32);
        slots.put("icon_32x32@2x.png", 64);
        slots.put("icon_128x128.png", 128);
        slots.put("icon_128x128@2x.png", 256);
        slots.put("icon_256x256.png", 256);
        slots.put("icon_256x256@2x.png", 512);
        slots.put("icon_512x512.png", 512);
        slots.put("icon_512x512@2x.png", 1024);

        Map<Integer, BufferedImage> renderedBySize = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : slots.entrySet()) {
            int size = entry.getValue();
            BufferedImage rendered = renderedBySize.computeIfAbsent(size, s -> renderMacOsTile(s, master, fit));
            ImageIO.write(rendered, "png", new File(iconsetDir, entry.getKey()));
        }

        File desktopIconPng = new File(root, "native-ui/desktopApp/src/main/resources/icons/infinity-deck-512.png");
        desktopIconPng.getParentFile().mkdirs();
        ImageIO.write(renderedBySize.get(512), "png", desktopIconPng);

        File iconutil = new File("/usr/bin/iconutil");
        if (iconutil.isFile() && iconutil.canExecute()) {
            File icnsOut = new File(root, "assets/branding/infinity-deck-macos.icns");
            Process process = new ProcessBuilder(
                    iconutil.getAbsolutePath(),
                    "--convert", "icns",
                    "--output", icnsOut.getAbsolutePath(),
                    iconsetDir.getAbsolutePath()
            ).inheritIO().start();
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IllegalStateException("iconutil 生成 macOS .icns 失败，退出码=" + exitCode);
            }
            System.out.printf("已生成 macOS 图标：%s (%d 字节)%n", icnsOut.getPath(), icnsOut.length());
        }
    }

    /** 按 Apple macOS App Icon 网格绘制单档分辨率 PNG（1024px 画布内 824px 连续超椭圆主体、柔和底影与深空微光内描边）。 */
    private static BufferedImage renderMacOsTile(int size, BufferedImage master, Fit fit) {
        double body = size * MACOS_BODY_RATIO;
        double margin = (size - body) / 2.0;
        double cx = size / 2.0;
        double cy = size / 2.0;
        double scaleUnit = size / 1024.0;

        BufferedImage canvas = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = quality(canvas.createGraphics());

        // 1. 柔和 Dock / Launchpad 阴影（留在 100/1024 外边距内不裁切）。
        if (size >= 32) {
            int shadowLayers = Math.min(18, Math.max(6, (int) Math.round(18 * scaleUnit)));
            double maxSpread = 24.0 * scaleUnit;
            double dyOffset = 14.0 * scaleUnit;
            for (int i = shadowLayers; i >= 1; i--) {
                double t = (double) i / shadowLayers;
                double spread = maxSpread * t;
                double alpha = (0.30 / shadowLayers) * Math.pow(1.0 - t * 0.72, 1.4);
                Shape shadowShape = createAppleSquircle(
                        cx,
                        cy + dyOffset * (0.35 + 0.65 * t),
                        body + spread * 1.35,
                        body + spread * 1.35
                );
                g.setColor(new Color(0f, 0f, 0f, (float) Math.min(1.0, alpha)));
                g.fill(shadowShape);
            }
        }

        // 2. 连续超椭圆主体与深蓝径向夜空底色。
        Shape squircle = createAppleSquircle(cx, cy, body, body);
        double pxPerDp = body / VISIBLE_DP;
        double visibleOffset = (CANVAS_DP - VISIBLE_DP) / 2.0;
        RadialGradientPaint background = new RadialGradientPaint(
                new Point2D.Double(margin + (54.0 - visibleOffset) * pxPerDp, margin + (46.0 - visibleOffset) * pxPerDp),
                (float) (76.0 * pxPerDp),
                new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(0x18204A), new Color(0x0B0F26), new Color(0x04050C)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE
        );

        BufferedImage maskedBody = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D bg = quality(maskedBody.createGraphics());
        bg.setPaint(background);
        bg.fill(squircle);
        bg.setComposite(AlphaComposite.SrcAtop);
        bg.dispose();

        // 3. 发光点阵无穷前景（沿用预乘逐级缩小，再以 SrcAtop 裁入超椭圆确保无溢边）。
        BufferedImage symbolLayer = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        drawSymbol(symbolLayer, master, fit, pxPerDp, cx, cy);
        Graphics2D comp = quality(maskedBody.createGraphics());
        comp.setComposite(AlphaComposite.SrcAtop);
        comp.drawImage(symbolLayer, 0, 0, null);

        // 4. 极细内高光轮廓（防止深蓝夜空图标在暗色 Dock / 壁纸上融边）。
        if (size >= 32) {
            float rimWidth = (float) Math.max(1.0, 2.2 * scaleUnit);
            Shape innerRim = createAppleSquircle(cx, cy, body - rimWidth, body - rimWidth);
            comp.setPaint(new GradientPaint(
                    (float) cx, (float) margin, new Color(210, 232, 255, 58),
                    (float) cx, (float) (margin + body), new Color(130, 170, 255, 24)
            ));
            comp.setStroke(new BasicStroke(rimWidth));
            comp.draw(innerRim);
        }
        comp.dispose();

        g.drawImage(maskedBody, 0, 0, null);
        g.dispose();
        return toStraight(canvas);
    }

    /**
     * 构造 Apple macOS App Icon 规范的连续圆角矩形（平直四边 + 三段对称三次贝塞尔 G² 连续圆角）。
     * 系数对应 Apple 官方 Sketch/Figma 连续曲率模板（角起始距离 1.528665 * r），避免超椭圆边缘外鼓。
     */
    private static Shape createAppleSquircle(double cx, double cy, double width, double height) {
        double left = cx - width / 2.0;
        double top = cy - height / 2.0;
        double right = cx + width / 2.0;
        double bottom = cy + height / 2.0;
        double r = Math.min(width, height) * MACOS_CORNER_RADIUS_RATIO;
        double p = Math.min(Math.min(width, height) / 2.0, 1.52866483 * r);
        double c1 = 1.08849323 * r;
        double c2 = 0.86840689 * r;
        double e1a = 0.63149399 * r;
        double e1b = 0.07491176 * r;
        double m1 = 0.37282392 * r;
        double m2 = 0.16905899 * r;

        Path2D.Double path = new Path2D.Double();
        // 顶边（左 → 右）
        path.moveTo(left + p, top);
        path.lineTo(right - p, top);
        // 右上连续圆角
        path.curveTo(right - c1, top, right - c2, top, right - e1a, top + e1b);
        path.curveTo(right - m1, top + m2, right - m2, top + m1, right - e1b, top + e1a);
        path.curveTo(right, top + c2, right, top + c1, right, top + p);
        // 右边（上 → 下）
        path.lineTo(right, bottom - p);
        // 右下连续圆角
        path.curveTo(right, bottom - c1, right, bottom - c2, right - e1b, bottom - e1a);
        path.curveTo(right - m2, bottom - m1, right - m1, bottom - m2, right - e1a, bottom - e1b);
        path.curveTo(right - c2, bottom, right - c1, bottom, right - p, bottom);
        // 底边（右 → 左）
        path.lineTo(left + p, bottom);
        // 左下连续圆角
        path.curveTo(left + c1, bottom, left + c2, bottom, left + e1a, bottom - e1b);
        path.curveTo(left + m1, bottom - m2, left + m2, bottom - m1, left + e1b, bottom - e1a);
        path.curveTo(left, bottom - c2, left, bottom - c1, left, bottom - p);
        // 左边（下 → 上）
        path.lineTo(left, top + p);
        // 左上连续圆角
        path.curveTo(left, top + c1, left, top + c2, left + e1b, top + e1a);
        path.curveTo(left + m2, top + m1, left + m1, top + m2, left + e1a, top + e1b);
        path.curveTo(left + c2, top, left + c1, top, left + p, top);
        path.closePath();
        return path;
    }

    /** 母版中符号的中心与外接半径（按透明度阈值统计，单位为母版像素）。 */
    private record Fit(double centerX, double centerY, double radius) {
        static Fit measure(BufferedImage image) {
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = -1, maxY = -1;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if ((image.getRGB(x, y) >>> 24) >= ALPHA_THRESHOLD) {
                        minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                        minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                    }
                }
            }
            if (maxX < 0) throw new IllegalStateException("母版没有可见像素");
            double cx = (minX + maxX + 1) / 2.0, cy = (minY + maxY + 1) / 2.0;
            double radius = 0;
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    if ((image.getRGB(x, y) >>> 24) >= ALPHA_THRESHOLD) {
                        radius = Math.max(radius, Math.hypot(x + 0.5 - cx, y + 0.5 - cy));
                    }
                }
            }
            return new Fit(cx, cy, radius);
        }
    }

    /** 把符号缩放到 [pxPerDp] 对应的尺寸，中心放在 (targetX, targetY)。逐级减半缩小以保留点阵细节。 */
    private static void drawSymbol(BufferedImage canvas, BufferedImage master, Fit fit, double pxPerDp, double targetX, double targetY) {
        double scale = SYMBOL_RADIUS_DP * pxPerDp / fit.radius;
        BufferedImage source = master;
        double remaining = scale;
        while (remaining < 0.5) {
            int w = Math.max(1, source.getWidth() / 2), h = Math.max(1, source.getHeight() / 2);
            BufferedImage half = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = quality(half.createGraphics());
            g.drawImage(source, 0, 0, w, h, null);
            g.dispose();
            remaining *= (double) source.getWidth() / w;
            source = half;
        }
        double sourceScale = (double) source.getWidth() / master.getWidth();
        double finalScale = scale / sourceScale;
        double w = source.getWidth() * finalScale, h = source.getHeight() * finalScale;
        double x = targetX - fit.centerX * scale, y = targetY - fit.centerY * scale;
        Graphics2D g = quality(canvas.createGraphics());
        g.drawImage(source, (int) Math.round(x), (int) Math.round(y), (int) Math.round(w), (int) Math.round(h), null);
        g.dispose();
    }

    private static Graphics2D quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
        return g;
    }

    private static BufferedImage toPremultiplied(BufferedImage image) {
        BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = out.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return out;
    }

    private static BufferedImage toStraight(BufferedImage image) {
        BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return out;
    }
}
