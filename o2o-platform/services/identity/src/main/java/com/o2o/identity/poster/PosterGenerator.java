package com.o2o.identity.poster;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 服务端海报合成：Java2D 绘制底图 + ZXing 生成可扫描二维码，落盘返回可访问 URL。
 * 生产环境将 o2o.poster.base-url 指向 CDN，并替换为对象存储上传即可。
 */
@Component
public class PosterGenerator {

    private static final int WIDTH = 600;
    private static final int HEIGHT = 900;

    private final Path baseDir;
    private final String baseUrl;

    public PosterGenerator(@Value("${o2o.poster.dir:./data/posters}") String dir,
                           @Value("${o2o.poster.base-url:http://localhost:8081/posters}") String baseUrl) {
        this.baseDir = Paths.get(dir).toAbsolutePath().normalize();
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public Path baseDir() {
        return baseDir;
    }

    public String generate(String scene, String productId, String qrScene) throws IOException {
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        Path dayDir = baseDir.resolve(day);
        Files.createDirectories(dayDir);

        String filename = scene.toLowerCase(Locale.ROOT) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 10) + ".png";
        Path target = dayDir.resolve(filename);

        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, new Color(18, 185, 129), 0, HEIGHT, new Color(10, 119, 82)));
            g.fillRect(0, 0, WIDTH, HEIGHT);

            // 顶部标题卡片
            g.setColor(Color.WHITE);
            g.fillRoundRect(40, 70, WIDTH - 80, 250, 24, 24);
            drawCentered(g, title(scene), WIDTH / 2, 150, new Color(14, 125, 87), font(Font.BOLD, 34));
            drawCentered(g, subtitle(scene), WIDTH / 2, 200, new Color(91, 103, 117), font(Font.PLAIN, 18));
            String badge = (productId == null || productId.isBlank())
                    ? "同城闪送 · 30 分钟达" : "商品编号：" + productId;
            drawCentered(g, badge, WIDTH / 2, 260, new Color(14, 159, 110), font(Font.BOLD, 16));

            // 二维码卡片
            g.setColor(Color.WHITE);
            g.fillRoundRect(110, 360, 380, 380, 24, 24);
            g.drawImage(createQr(qrScene, 260), 170, 400, null);
            drawCentered(g, "微信扫码 · 首次绑定终身有效", WIDTH / 2, 700,
                    new Color(91, 103, 117), font(Font.PLAIN, 16));

            // 底部推广码
            drawCentered(g, qrScene, WIDTH / 2, 810, new Color(255, 255, 255), font(Font.BOLD, 17));
            drawCentered(g, "同城闪送 O2O · 分享海报", WIDTH / 2, 850,
                    new Color(220, 252, 231), font(Font.PLAIN, 14));
        } finally {
            g.dispose();
        }

        ImageIO.write(image, "png", target.toFile());
        return baseUrl + "/" + day + "/" + filename;
    }

    private BufferedImage createQr(String content, int size) throws IOException {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size);
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0x0F172A : 0xFFFFFF);
                }
            }
            return image;
        } catch (WriterException e) {
            throw new IOException("generate qrcode failed", e);
        }
    }

    private void drawCentered(Graphics2D g, String text, int cx, int y, Color color, Font f) {
        g.setColor(color);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, y);
    }

    private String title(String scene) {
        return switch (scene) {
            case "HOME" -> "同城闪送 · 极速到家";
            case "PRODUCT" -> "好物推荐 · 即刻送达";
            case "GIFT" -> "心意礼赠 · 一键送达";
            default -> "同城闪送";
        };
    }

    private String subtitle(String scene) {
        return switch (scene) {
            case "HOME" -> "扫码进入，领取新人专属礼遇";
            case "PRODUCT" -> "精选好物，最快 30 分钟到家";
            case "GIFT" -> "选一份心意，替你即刻送达";
            default -> "扫码进入同城闪送";
        };
    }

    private Font font(int style, int size) {
        List<String> available = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String name : new String[]{"Microsoft YaHei", "SimHei", "PingFang SC", "SansSerif"}) {
            if (available.contains(name)) {
                return new Font(name, style, size);
            }
        }
        return new Font(Font.SANS_SERIF, style, size);
    }
}
