package claudiosoft.radiolocal.speaker;

import claudiosoft.commons.BasicLogger;
import claudiosoft.commons.CTException;
import claudiosoft.commons.Config;
import claudiosoft.radiolocal.RadioLocal;
import claudiosoft.radiolocal.model.Track;
import claudiosoft.radiolocal.player.AudioPlayer;
import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/**
 * Voce Piper eseguita dentro l'applicazione tramite sherpa-onnx. Non richiede
 * programmi installati: la libreria nativa è nel JAR e il modello è in una
 * cartella accanto all'applicazione.
 *
 * <p>
 * Sezione <b>[piper]</b> della configurazione: <b>model</b> (cartella della
 * voce), <b>speed</b> (1.0 = normale), <b>threads</b>.</p>
 */
public class PiperSpeaker implements SpeakerEngine {

    public static final String DEFAULT_MODEL = "./tts/vits-piper-it_IT-paola-medium";

    private static final BasicLogger LOG = RadioLocal.logger;

    private final AudioPlayer player;
    private final OfflineTts tts;
    private final float speed;
    private final Path tmpDir;

    public PiperSpeaker(AudioPlayer player, Config cfg) throws IOException, CTException {
        this.player = player;
        // percorso relativo di proposito: funziona con qualsiasi lettera di unità
        File folder = new File(cfg.get("piper", "model", DEFAULT_MODEL));
        this.speed = parseSpeed(cfg.get("piper", "speed", "1.0"));
        int threads = cfg.getInt("piper", "threads", "2");
        this.tts = createTts(folder, threads);
        this.tmpDir = Files.createTempDirectory("piper-tts");
        LOG.info("PiperSpeaker: voce caricata da " + folder.getPath());
    }

    /**
     * La libreria nativa chiude il processo se mancano dei file: vanno
     * controllati prima.
     */
    static OfflineTts createTts(File folder, int threads) throws IOException {
        File[] models = folder.listFiles();
        File model = null;
        if (models != null) {
            for (File file : models) {
                if (file.getName().endsWith(".onnx")) {
                    model = file;
                }
            }
        }
        File tokens = new File(folder, "tokens.txt");
        File data = new File(folder, "espeak-ng-data");
        if (model == null || !tokens.isFile() || !new File(data, "phontab").isFile()) {
            throw new IOException("Voce Piper incompleta o assente in " + folder.getPath()
                    + " (servono un file .onnx, tokens.txt e la cartella espeak-ng-data)");
        }

        OfflineTtsVitsModelConfig vits = new OfflineTtsVitsModelConfig.Builder()
                .setModel(model.getPath())
                .setTokens(tokens.getPath())
                .setDataDir(data.getPath())
                .build();
        OfflineTtsModelConfig modelConfig = new OfflineTtsModelConfig.Builder()
                .setVits(vits)
                .setNumThreads(Math.max(1, threads))
                .setDebug(false)
                .build();
        return new OfflineTts(new OfflineTtsConfig.Builder().setModel(modelConfig).build());
    }

    private static float parseSpeed(String value) {
        try {
            float speed = Float.parseFloat(value.trim());
            if (speed >= 0.5f && speed <= 2.0f) {
                return speed;
            }
        } catch (NumberFormatException ex) {
            // segnalato sotto
        }
        LOG.warn("Valore [piper] speed non valido (ammesso 0.5 - 2.0): " + value);
        return 1.0f;
    }

    /**
     * Bloccante, come gli altri motori: ritorna a lettura finita.
     */
    @Override
    public Future<?> speak(final String text) {
        FutureTask<Void> task = new FutureTask<Void>(new Callable<Void>() {
            @Override
            public Void call() throws Exception {
                synthesizeAndPlay(text);
                return null;
            }
        });
        task.run();
        return task;
    }

    private void synthesizeAndPlay(String text) throws InterruptedException {
        try {
            GeneratedAudio audio = tts.generate(text, 0, speed);
            Path wav = Files.createTempFile(tmpDir, "piper-", ".wav");
            writeWav(wav.toFile(), audio.getSamples(), audio.getSampleRate());
            wav.toFile().deleteOnExit();
            player.play(new Track(wav.toFile(), "Speech", "System", "TTS", -1));
            while (player.isPlaying()) {
                Thread.sleep(100);
            }
            Files.deleteIfExists(wav);
        } catch (IOException | RuntimeException ex) {
            LOG.error("Errore nella sintesi vocale Piper", ex);
        }
    }

    /**
     * Scritto in Java: la scrittura della libreria nativa può fallire con
     * percorsi contenenti caratteri accentati.
     */
    static void writeWav(File file, float[] samples, int sampleRate) throws IOException {
        byte[] pcm = new byte[samples.length * 2];
        for (int i = 0; i < samples.length; i++) {
            int value = Math.round(Math.max(-1f, Math.min(1f, samples[i])) * 32767);
            pcm[2 * i] = (byte) value;
            pcm[2 * i + 1] = (byte) (value >> 8);
        }
        AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
        try (AudioInputStream stream = new AudioInputStream(new ByteArrayInputStream(pcm), format, samples.length)) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, file);
        }
    }

    @Override
    public void stop() {
        player.stop();
    }
}
