package com.videohub.mediaworker.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Wraps ffprobe (real video dimension probing) and FFmpeg (HLS 480p/1080p transcoding with
 * per-attempt isolated directories, segment integrity verification, and timeout kill).
 */
@Service
public class FfmpegTranscodeEngine {
    private static final Logger LOGGER = LoggerFactory.getLogger(FfmpegTranscodeEngine.class);

    private final String ffmpegPath;
    private final String ffprobePath;
    private final long timeoutSeconds;
    private final ObjectMapper objectMapper;

    public FfmpegTranscodeEngine(
            @Value("${videohub.ffmpeg.path:ffmpeg}") String ffmpegPath,
            @Value("${videohub.ffprobe.path:ffprobe}") String ffprobePath,
            @Value("${videohub.ffmpeg.timeout-seconds:600}") long timeoutSeconds,
            ObjectMapper objectMapper) {
        this.ffmpegPath = ffmpegPath;
        this.ffprobePath = ffprobePath;
        this.timeoutSeconds = timeoutSeconds;
        this.objectMapper = objectMapper;
    }

    public record MediaProbeResult(int width, int height) {
    }

    public record VariantOutput(
            String quality,
            int width,
            int height,
            Path outputDir,
            Path playlistFile,
            int segmentCount
    ) {
    }

    public boolean isAvailable() {
        return isWorking(ffmpegPath) && isWorking(ffprobePath);
    }

    public MediaProbeResult probe(Path inputFile) throws IOException, InterruptedException {
        List<String> cmd = List.of(
                ffprobePath,
                "-v", "error",
                "-select_streams", "v:0",
                "-show_entries", "stream=width,height",
                "-of", "json",
                inputFile.toAbsolutePath().toString()
        );
        Process process = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String output = readAll(process.getInputStream());
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("ffprobe timed out for " + inputFile.getFileName());
        }
        if (process.exitValue() != 0) {
            throw new IOException("ffprobe failed with code " + process.exitValue() + ": " + output);
        }
        JsonNode root = objectMapper.readTree(output);
        JsonNode streams = root.path("streams");
        if (!streams.isArray() || streams.isEmpty()) {
            throw new IOException("No video stream found by ffprobe");
        }
        int width = streams.get(0).path("width").asInt(0);
        int height = streams.get(0).path("height").asInt(0);
        if (width <= 0 || height <= 0) {
            throw new IOException("Invalid video dimensions from ffprobe: " + width + "x" + height);
        }
        return new MediaProbeResult(width, height);
    }

    public List<VariantOutput> transcodeToHls(Path sourceFile, Path attemptRootDir, MediaProbeResult probe)
            throws IOException, InterruptedException {
        List<VariantOutput> variants = new ArrayList<>();

        // Always generate 480p SD variant
        Path dir480 = attemptRootDir.resolve("480p");
        Files.createDirectories(dir480);
        int h480 = Math.min(480, makeEven(probe.height()));
        int w480 = computeScaledWidth(probe.width(), probe.height(), h480);
        runFfmpegHls(sourceFile, dir480, h480, "1000k", "2000k", "25", "96k");
        int segs480 = verifyPlaylistAndSegments(dir480);
        variants.add(new VariantOutput("480p", w480, h480, dir480, dir480.resolve("index.m3u8"), segs480));

        // Generate 1080p HD variant (capped to 1080p; if source is smaller, encodes at source height without upscaling)
        Path dir1080 = attemptRootDir.resolve("1080p");
        Files.createDirectories(dir1080);
        int h1080 = Math.min(1080, makeEven(probe.height()));
        int w1080 = computeScaledWidth(probe.width(), probe.height(), h1080);
        runFfmpegHls(sourceFile, dir1080, h1080, "3800k", "7600k", "20", "192k");
        int segs1080 = verifyPlaylistAndSegments(dir1080);
        variants.add(new VariantOutput("1080p", w1080, h1080, dir1080, dir1080.resolve("index.m3u8"), segs1080));

        // Write master.m3u8 after all variants and segments are verified
        Path masterFile = attemptRootDir.resolve("master.m3u8");
        Files.writeString(masterFile, buildMasterPlaylist(variants), StandardCharsets.UTF_8);
        return variants;
    }

    public int verifyPlaylistAndSegments(Path variantDir) throws IOException {
        Path playlist = variantDir.resolve("index.m3u8");
        if (!Files.isRegularFile(playlist) || Files.size(playlist) == 0) {
            throw new IOException("Missing or empty playlist: " + playlist);
        }
        List<String> lines = Files.readAllLines(playlist, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !lines.get(0).startsWith("#EXTM3U")) {
            throw new IOException("Invalid HLS playlist header in " + playlist);
        }
        int segmentCount = 0;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            Path seg = variantDir.resolve(trimmed).normalize();
            if (!seg.startsWith(variantDir) || !Files.isRegularFile(seg) || Files.size(seg) == 0) {
                throw new IOException("Missing or empty HLS segment referenced in playlist: " + trimmed);
            }
            segmentCount++;
        }
        if (segmentCount == 0) {
            throw new IOException("Playlist contains zero TS segments: " + playlist);
        }
        return segmentCount;
    }

    private void runFfmpegHls(
            Path input,
            Path outputDir,
            int targetHeight,
            String maxBitrate,
            String bufSize,
            String crf,
            String audioBitrate) throws IOException, InterruptedException {
        Path playlist = outputDir.resolve("index.m3u8");
        Path segmentPattern = outputDir.resolve("seg_%03d.ts");

        List<String> cmd = List.of(
                ffmpegPath,
                "-y",
                "-v", "error",
                "-i", input.toAbsolutePath().toString(),
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-vf", "scale=-2:" + targetHeight,
                "-c:v", "libx264",
                "-preset", "veryfast",
                "-crf", crf,
                "-maxrate", maxBitrate,
                "-bufsize", bufSize,
                "-pix_fmt", "yuv420p",
                "-g", "48",
                "-keyint_min", "48",
                "-sc_threshold", "0",
                "-c:a", "aac",
                "-b:a", audioBitrate,
                "-ac", "2",
                "-ar", "44100",
                "-f", "hls",
                "-hls_time", "6",
                "-hls_playlist_type", "vod",
                "-hls_flags", "independent_segments",
                "-hls_segment_filename", segmentPattern.toAbsolutePath().toString(),
                playlist.toAbsolutePath().toString()
        );

        Process process = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String output = readAll(process.getInputStream());
        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            process.waitFor(5, TimeUnit.SECONDS);
            throw new IOException("FFmpeg timed out after " + timeoutSeconds + "s for " + targetHeight + "p");
        }
        if (process.exitValue() != 0) {
            throw new IOException("FFmpeg exited with code " + process.exitValue() + ": " + output);
        }
    }

    private static String buildMasterPlaylist(List<VariantOutput> variants) {
        StringBuilder sb = new StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n");
        for (VariantOutput v : variants) {
            int bandwidth = "1080p".equals(v.quality()) ? 4500000 : 1200000;
            sb.append("#EXT-X-STREAM-INF:BANDWIDTH=").append(bandwidth)
                    .append(",RESOLUTION=").append(v.width()).append("x").append(v.height())
                    .append(",NAME=\"").append(v.quality().toUpperCase()).append("\"\n")
                    .append(v.quality()).append("/index.m3u8\n");
        }
        return sb.toString();
    }

    private static int makeEven(int val) {
        return Math.max(2, (val / 2) * 2);
    }

    private static int computeScaledWidth(int srcW, int srcH, int targetH) {
        int raw = (int) Math.round((double) srcW * targetH / srcH);
        return makeEven(raw);
    }

    private static boolean isWorking(String executable) {
        try {
            Process p = new ProcessBuilder(executable, "-version").redirectErrorStream(true).start();
            try (InputStream in = p.getInputStream()) {
                in.readAllBytes();
            }
            return p.waitFor(5, TimeUnit.SECONDS) && p.exitValue() == 0;
        } catch (Exception e) {
            LOGGER.debug("Executable {} check failed: {}", executable, e.getMessage());
            return false;
        }
    }

    private static String readAll(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}
