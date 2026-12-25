package claudiosoft.radiolocal.utility;

/**
 * mp3 downloader from youtube
 *
 * It uses yt as external resource https://github.com/yt-dlp/yt-dlp/releases
 *
 * @author claudio.tortorelli
 */
import claudiosoft.radiolocal.scanner.TitleAnalyzer;
import claudiosoft.radiolocal.scanner.TrackName;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class YoutubeMp3Downloader {

    private final Path outDir;
    private final File ffmpeg;
    private final File yt;

    public YoutubeMp3Downloader(Path outDir) throws IOException {
        this.outDir = Files.createDirectories(outDir);
        this.ffmpeg = ExternalTools.ffmpeg();
        this.yt = ExternalTools.ytDlp();
        if (!this.yt.exists() || !this.ffmpeg.exists()) {
            throw new IOException("missing required dependencies!");
        }
    }

    /**
     * Scarica l'audio del video e lo converte in MP3 a 192 kbps usando yt-dlp.
     */
    public void downloadMp3(String videoUrl) throws IOException, InterruptedException {

        List<String> command = new ArrayList<>(List.of(
                yt.getCanonicalPath(),
                "--no-playlist",
                "-x",
                "--audio-format", "mp3",
                "--audio-quality", "192K",
                "--ffmpeg-location", ffmpeg.getCanonicalPath(),
                "-o", outDir.resolve("%(title)s.%(ext)s").toString()));
        command.addAll(YtDlpOutput.arguments());
        command.add(videoUrl);

        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exit = process.waitFor();
        if (exit != 0) {
            throw new IOException("yt-dlp è uscito con codice " + exit + ":\n" + output);
        }
        writeTags(output, videoUrl);
    }

    /**
     * Ricava artista e titolo dalle informazioni del video. Se l'artista non è
     * certo non viene scritto.
     */
    private void writeTags(String output, String videoUrl) throws IOException {
        String path = YtDlpOutput.value(output, "FILE");
        String videoTitle = YtDlpOutput.value(output, "TITLE");
        if (path == null || videoTitle == null) {
            throw new IOException("file scaricato ma senza informazioni per i tag");
        }
        String artist = YtDlpOutput.value(output, "ARTIST");
        String track = YtDlpOutput.value(output, "TRACK");
        String uploader = YtDlpOutput.value(output, "UPLOADER");
        // i canali "Nome - Topic" di YouTube hanno il nome dell'artista
        if (artist == null && uploader != null && uploader.endsWith(" - Topic")) {
            artist = uploader.substring(0, uploader.length() - " - Topic".length());
        }
        TrackName name = TitleAnalyzer.analyze(track != null ? track : videoTitle, artist, null);
        AudioTagger.write(new File(path), name.artist(), name.title(), name.featuring(), name.year(), videoUrl);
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
