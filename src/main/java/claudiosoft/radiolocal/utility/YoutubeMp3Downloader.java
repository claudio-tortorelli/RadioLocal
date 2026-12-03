package claudiosoft.radiolocal.utility;

/**
 * mp3 downloader from youtube
 *
 * It uses yt as external resource https://github.com/yt-dlp/yt-dlp/releases
 *
 * @author claudio.tortorelli
 */
import java.io.File;
import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public final class YoutubeMp3Downloader {

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private final Path outDir;
    private final File ffmpeg;
    private final File yt;

    public YoutubeMp3Downloader(Path outDir) throws IOException {
        this.outDir = Files.createDirectories(outDir);
        this.ffmpeg = new File("./resource/ffmpeg/bin/ffmpeg.exe");
        this.yt = new File("./resource/yt-dlp.exe");
        if (!this.yt.exists() || !this.ffmpeg.exists()) {
            throw new IOException("missing required dependencies!");
        }
    }

    /**
     * Scarica l'audio del video e lo converte in MP3 a 192 kbps usando yt-dlp.
     */
    public void downloadMp3(String videoUrl) throws IOException, InterruptedException {

        ProcessBuilder pb = new ProcessBuilder(
                yt.getCanonicalPath(),
                "--no-playlist",
                "-x",
                "--audio-format", "mp3",
                "--audio-quality", "192K",
                "--ffmpeg-location", ffmpeg.getCanonicalPath(),
                "-o", outDir.resolve("%(title)s.%(ext)s").toString(),
                videoUrl
        ).redirectErrorStream(true);

        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exit = process.waitFor();
        if (exit != 0) {
            throw new IOException("yt-dlp è uscito con codice " + exit + ":\n" + output);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Uso: java YoutubeMp3Downloader.java <url_pagina>");
            System.exit(1);
        }

        YoutubeMp3Downloader downloader = new YoutubeMp3Downloader(Path.of("downloads"));
        downloader.downloadMp3("your link");
    }
}
