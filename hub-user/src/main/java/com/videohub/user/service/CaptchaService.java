package com.videohub.user.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class CaptchaService {
    private static final String KEY_PREFIX = "videohub:captcha:";
    private static final Pattern CAPTCHA_ID = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 4;
    private static final int WIDTH = 160;
    private static final int HEIGHT = 54;

    private final SecureRandom random = new SecureRandom();
    private final StringRedisTemplate redis;
    private final Duration ttl;

    public CaptchaService(
            StringRedisTemplate redis,
            @Value("${videohub.captcha.ttl:3m}") Duration ttl) {
        this.redis = redis;
        this.ttl = ttl;
    }

    public Challenge create() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        String answer = code.toString();
        String image = render(answer);
        String captchaId = UUID.randomUUID().toString();
        redis.opsForValue().set(KEY_PREFIX + captchaId, answer, ttl);
        return new Challenge(captchaId, image);
    }

    public boolean consume(String captchaId, String submittedCode) {
        if (captchaId == null || !CAPTCHA_ID.matcher(captchaId).matches()) {
            return false;
        }
        // GETDEL makes the challenge single-use even when two requests arrive together.
        String answer = redis.opsForValue().getAndDelete(KEY_PREFIX + captchaId);
        if (answer == null || submittedCode == null) {
            return false;
        }
        String code = submittedCode.strip();
        return code.length() == CODE_LENGTH && answer.equals(code.toUpperCase(Locale.ROOT));
    }

    private String render(String answer) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(new Color(235, 244, 250));
            graphics.fillRect(0, 0, WIDTH, HEIGHT);

            graphics.setColor(new Color(153, 181, 202));
            for (int i = 0; i < 210; i++) {
                int size = 1 + random.nextInt(2);
                graphics.fillOval(random.nextInt(WIDTH), random.nextInt(HEIGHT), size, size);
            }

            graphics.setFont(new Font(Font.MONOSPACED, Font.BOLD, 34));
            AffineTransform baseline = graphics.getTransform();
            for (int i = 0; i < CODE_LENGTH; i++) {
                int x = 27 + i * 29 + random.nextInt(5) - 2;
                int y = 28 + random.nextInt(7) - 3;
                graphics.translate(x, y);
                graphics.rotate(random.nextDouble(-0.24, 0.24));
                graphics.shear(random.nextDouble(-0.18, 0.18), 0);
                graphics.setColor(new Color(21 + random.nextInt(38), 46 + random.nextInt(37), 74 + random.nextInt(49)));
                graphics.drawString(String.valueOf(answer.charAt(i)), -10, 12);
                graphics.setTransform(baseline);
            }

            graphics.setStroke(new BasicStroke(1.3f));
            graphics.setColor(new Color(73, 114, 149, 145));
            for (int i = 0; i < 4; i++) {
                graphics.draw(new QuadCurve2D.Double(0, random.nextInt(HEIGHT), 80, random.nextInt(HEIGHT),
                        WIDTH, random.nextInt(HEIGHT)));
            }
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream png = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", png);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not render CAPTCHA image", e);
        }
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray());
    }

    public record Challenge(String captchaId, String image) {
    }
}
