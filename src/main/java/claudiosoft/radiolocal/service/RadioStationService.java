package claudiosoft.radiolocal.service;

import claudiosoft.commons.BasicLogger;
import claudiosoft.commons.CTException;
import claudiosoft.commons.Config;
import claudiosoft.radiolocal.RadioLocal;
import claudiosoft.radiolocal.jingle.JingleEngine;
import claudiosoft.radiolocal.model.Library;
import claudiosoft.radiolocal.model.Track;
import claudiosoft.radiolocal.player.AudioPlayer;
import claudiosoft.radiolocal.player.PlaylistManager;
import claudiosoft.radiolocal.scanner.LibraryScanner;
import claudiosoft.radiolocal.scanner.SchemaResolver;
import claudiosoft.radiolocal.speaker.SpeakerEngine;
import claudiosoft.radiolocal.speaker.SpeechBuilder;
import claudiosoft.radiolocal.speaker.announcement.*;
import claudiosoft.radiolocal.tray.TrayIconManager;
import java.awt.EventQueue;
import java.awt.TrayIcon;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Coordinatore di tutti i componenti (playback, hot‑key, speaker, UI e coda
 * richieste).
 */
public class RadioStationService {

    private static final BasicLogger LOG = RadioLocal.logger;

    private final Config config;
    private volatile PlaylistManager playlist;      // sostituita dal thread di scansione
    private final AudioPlayer player;
    private final SpeakerEngine speaker;
    private final TrayIconManager tray;
    private volatile LibraryScanner libraryScanner;
    private final BlockingQueue<Track> requestQueue = new LinkedBlockingQueue<>();
    private final AnnouncementEngine announcementEngine;
    private final JingleEngine jingleEngine;

    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    // annunci richiesti dall'utente: fuori dai thread di tasti e menu
    private final ExecutorService announcementExec = Executors.newSingleThreadExecutor();
    private final AtomicBoolean announcing = new AtomicBoolean(false);
    private final AudioPlayer speechPlayer;

    /* -------------------------------------------------------------
       Stato di pausa / forzatura brano
       ------------------------------------------------------------- */
    private final AtomicBoolean paused = new AtomicBoolean(false);
    private final AtomicReference<Track> forcedTrack = new AtomicReference<>(null);

    public RadioStationService(Config config, PlaylistManager pl, AudioPlayer plr, AudioPlayer speechPlayer, SpeakerEngine speaker, TrayIconManager tr, LibraryScanner libScanner, AnnouncementEngine engine, JingleEngine jingleEngine) throws CTException {
        this.config = config;
        this.playlist = pl;
        this.player = plr;
        this.speaker = speaker; // può essere null (senza funzionalità richiesta)
        this.tray = tr;
        this.libraryScanner = libScanner;
        this.announcementEngine = engine; // può essere null (senza funzionalità richiesta)
        this.speechPlayer = speechPlayer;
        this.player.setVolume(config.getInt("main", "startVolume", "50"));
        this.speechPlayer.setVolume(player.getVolume());
        this.jingleEngine = jingleEngine;
    }

    /* ------------------- Interfaccia per le richieste ------------------- */
    /**
     * Inserisce la traccia nella coda delle richieste.
     */
    public void addRequestedTrack(List<Track> tracks) {
        for (Track track : tracks) {
            addRequestedTrack(track, false);
        }
        LOG.info("Tracce richieste aggiunte in coda");
        try {
            showBalloon("Tracce richieste aggiunte in coda", "");
        } catch (CTException ex) {

        }
    }

    public void addRequestedTrack(Track track) {
        addRequestedTrack(track, true);
    }

    private void addRequestedTrack(Track track, boolean verbose) {
        if (track != null) {
            requestQueue.offer(track);
            LOG.info("Traccia richiesta aggiunta in coda: " + track);
            try {
                showBalloon(track, "Traccia richiesta aggiunta in coda: " + track.getTitle());
            } catch (CTException ex) {

            }
        }
    }

    /* ------------------- Avvio del servizio ------------------- */
    public void start() {
        exec.submit(this::playLoop);
    }

    private void playLoop() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    /* -------------------------------------------------
                     * 1) Brano forzato (hot‑key “prev”) → priorità più alta
                     * ------------------------------------------------- */
                    Track forced = forcedTrack.getAndSet(null);
                    Track track;
                    if (forced != null) {
                        track = forced;
                    } else {
                        /* -------------------------------------------------
                         * 2) Brano dalla coda di richieste (se presente)
                         * ------------------------------------------------- */
                        track = requestQueue.poll();
                        if (track == null) {
                            /* -------------------------------------------------
                             * 3) Normal playback (shuffle)
                             * ------------------------------------------------- */
                            track = playlist.next();
                        }
                    }

                    if (track == null) {
                        try {
                            showBalloon("Attenzione!", "Nessuna traccia audio presente nella cartella predefinita");
                        } catch (CTException ex) {
                            LOG.error(ex.getMessage(), ex);
                        }
                        return;
                    }

                    /* -------------------------------------------------
                     * Aggiornamento UI della System‑Tray
                     * ------------------------------------------------- */
                    updateTray("In riproduzione: " + track.getArtist() + " – " + track.getTitle());
                    try {
                        showBalloon(track);
                    } catch (CTException ex) {
                        LOG.error(ex.getMessage(), ex);
                    }

                    LOG.info("-- RIPRODOTTO: %s | %s (%s)".formatted(track.getArtist(), track.getTitle(), track.getAlbum()));
                    try {
                        LOG.info("   durata: %s | %s".formatted(track.getDurationMMSS(), track.getFile().getCanonicalPath()));
                    } catch (IOException ex) {

                    }

                    if (announcementEngine != null && speaker != null) {
                        Optional<Announcement> announcement = announcementEngine.maybeGenerate(track);
                        if (announcement.isPresent()) {
                            LOG.info("Generato annuncio automatico: " + announcement.get().text());
                            broadcast(announcement.get());
                        }
                    }

                    if (speaker != null && config.get("main", "enableSpeaker", "true").equalsIgnoreCase("true")) {
                        say(SpeechBuilder.fromTrack(track));
                        Thread.sleep(200);
                    }

                    waitAnnouncement();
                    player.play(track);

                    /* -------------------------------------------------
                     * Attesa fine traccia o pausa utente
                     * ------------------------------------------------- */
                    while (player.isPlaying() || paused.get() || announcing.get()) {
                        Thread.sleep(200);
                    }
                    try {
                        String jingleTrack = jingleEngine.getJingle();
                        if (!jingleTrack.isEmpty()) {
                            waitAnnouncement();
                            player.play(new File(jingleTrack));
                            while (player.isPlaying() || paused.get() || announcing.get()) {
                                Thread.sleep(200);
                            }
                            Thread.sleep(200);
                        }
                    } catch (IOException ex) {
                        LOG.error(ex.getMessage(), ex);
                    }
                } catch (CTException ex) {
                    LOG.error(ex.getMessage(), ex);
                } catch (RuntimeException ex) {
                    // un errore su un brano non deve chiudere la radio
                    LOG.error("Errore nel ciclo di riproduzione, passo al brano successivo", ex);
                    Thread.sleep(1000);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            shutdown();
        }
    }

    /* ------------------- Voce ------------------- */
    // una frase alla volta; speak() ritorna a lettura finita
    private synchronized void say(String text) {
        speaker.speak(text);
    }

    // annuncio completo, con l'eventuale stacco prima e dopo
    private synchronized void broadcast(Announcement announcement) throws InterruptedException {
        playJingle(announcement.jingle());
        say(announcement.text());
        playJingle(announcement.jingle());
    }

    private void playJingle(File jingle) throws InterruptedException {
        if (jingle == null) {
            return;
        }
        speechPlayer.play(jingle);
        while (speechPlayer.isPlaying()) {
            Thread.sleep(50);
        }
    }

    private void waitAnnouncement() throws InterruptedException {
        while (announcing.get()) {
            Thread.sleep(100);
        }
    }

    /* ------------------- UI Tray ------------------- */
    private void showBalloon(String title, String message) throws CTException {
        EventQueue.invokeLater(() -> tray.displayMessage(title, message, TrayIcon.MessageType.INFO));
    }

    private void showBalloon(Track track) throws CTException {
        showBalloon(track, null);
    }

    private void showBalloon(Track track, String message) throws CTException {
        boolean show = config.get("main", "showBalloon", "true").equalsIgnoreCase("true");
        if (!show) {
            return;
        }
        if (tray != null) {
            final String title = track.getTitle();
            final String msg;
            if (message != null && !message.isEmpty()) {
                msg = message;
            } else {
                msg = "Artist: " + track.getArtist();
            }
            
            EventQueue.invokeLater(() -> tray.displayMessage(title, msg, TrayIcon.MessageType.INFO));
        }
    }

    private void updateTray(String txt) {
        if (tray != null) {
            EventQueue.invokeLater(() -> tray.setTooltip(txt));
        }
    }

    /* ------------------- Controlli hot‑key ------------------- */
    public void increaseVolume() throws CTException {
        int vol = Math.min(100, player.getVolume() + config.getInt("main", "volumeStep", "5"));
        player.setVolume(vol);
        speechPlayer.setVolume(vol);
        LOG.info("volume is %d".formatted(vol));
    }

    public void decreaseVolume() throws CTException {
        int vol = Math.max(0, player.getVolume() - config.getInt("main", "volumeStep", "5"));
        player.setVolume(vol);
        speechPlayer.setVolume(vol);
        LOG.info("volume is %d".formatted(vol));
    }

    public void nextTrack() {
        player.stop();                // skip immediato
        LOG.info("next track");
    }

    public void previousTrack() {
        Track prev = playlist.previous();
        if (prev == null) {
            LOG.info("previous track is not present");
            return;
        }
        forcedTrack.set(prev);
        player.stop();
        LOG.info("previous track");
    }

    public void togglePause() {
        boolean wasPaused = paused.getAndSet(!paused.get());
        if (announcing.get()) {
            // il brano è già fermo: la pausa vale alla fine dell'annuncio
            LOG.info(wasPaused ? "play dopo l'annuncio" : "pause");
            return;
        }
        if (wasPaused) {
            player.resume();
            LOG.info("play (ripresa)");
        } else {
            player.pause();
            LOG.info("pause");
        }
    }

    public void handleEsc() {
        LOG.info("ESC + Q -> chiusura");
        shutdown();
    }

    public void info() {
        try {
            showBalloon(player.getCurrentTrack());
        } catch (CTException ex) {
            LOG.error(ex.getMessage(), ex);
        }
    }

    public void forceWeather() {
        triggerForcedAnnouncement(WeatherProvider.class);
    }

    public void forceArtistInfo() {
        triggerForcedAnnouncement(ArtistInfoProvider.class);
    }

    public void forceNews() {
        triggerForcedAnnouncement(NewsProvider.class);
    }

    private void triggerForcedAnnouncement(final Class<? extends AnnouncementProvider> providerClass) {
        if (announcementEngine == null || speaker == null) {
            LOG.warn("Annuncio non disponibile: sintesi vocale non attiva");
            return;
        }
        announcementExec.submit(new Runnable() {
            @Override
            public void run() {
                announceNow(providerClass);
            }
        });
    }

    /**
     * Legge subito un annuncio: ferma il brano, parla, poi lo riprende.
     */
    private void announceNow(Class<? extends AnnouncementProvider> providerClass) {
        try {
            Optional<Announcement> announcement = announcementEngine.forceAnnouncement(providerClass, playlist.current());
            if (!announcement.isPresent()) {
                showBalloon("Annuncio non disponibile", "Nessuna novità, oppure fonte non raggiungibile (dettagli nel log)");
                return;
            }
            LOG.info("Annuncio richiesto: " + announcement.get().text());
            announcing.set(true);
            try {
                player.pause();
                broadcast(announcement.get());
            } finally {
                if (!paused.get()) {
                    player.resume();
                }
                announcing.set(false);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (CTException | RuntimeException ex) {
            LOG.error("Errore durante l'annuncio", ex);
        }
    }

    public void showWindow() {
        if (tray != null) {
            updateTray("Radio‑Station è attiva");
        }
    }

    public void shutdown() {
        LOG.info("Arresto della RadioStation");
        try {
            player.stop();
            speechPlayer.stop();
        } catch (Exception ignored) {
        }
        announcementExec.shutdownNow();
        exec.shutdownNow();
        System.exit(0);
    }

    public void setLibraryRoot(Path rootPath) throws IOException, SQLException, CTException {
        libraryScanner = new LibraryScanner(rootPath,
                SchemaResolver.parseList(config.get("library", "schemas", SchemaResolver.DEFAULT_SCHEMAS)));
        Library lib = libraryScanner.scan(true); // this will rebuild local library, TODO should be optional
        playlist = new PlaylistManager(lib.getAllTracks());

        LOG.info("Selezionata la cartella %s".formatted(rootPath.toFile().getCanonicalPath()));

        String message = "Verranno riprodotti i brani all'interno della cartella %s".formatted(rootPath.toFile().getCanonicalPath());
        showBalloon("Selezione cartella", message);
    }

    public void rebuildCurrentLibrary() throws IOException, SQLException, CTException {
        Library lib = libraryScanner.scan(true); // this will rebuild local library, TODO should be optional
        playlist = new PlaylistManager(lib.getAllTracks());

        LOG.info("Rigenerata la libreria della cartella %s".formatted(libraryScanner.getRoot().toFile().getCanonicalPath()));

        showBalloon("Rigenerazione forzata", "Rigenerata la libreria della cartella corrente");
    }
}
