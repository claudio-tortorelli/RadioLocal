package claudiosoft.radiolocal;

import claudiosoft.commons.BasicLogger;
import claudiosoft.commons.BasicLogger.LogLevel;
import claudiosoft.commons.CTException;
import claudiosoft.commons.Config;
import static claudiosoft.radiolocal.RadioConst.SPLASH_FOLDER;
import claudiosoft.radiolocal.hotkey.GlobalHotkeyManager;
import claudiosoft.radiolocal.jingle.JingleEngine;
import claudiosoft.radiolocal.model.Library;
import claudiosoft.radiolocal.model.Track;
import claudiosoft.radiolocal.player.AudioPlayer;
import claudiosoft.radiolocal.player.JavaSoundAudioPlayer;
import claudiosoft.radiolocal.player.PlaylistManager;
import claudiosoft.radiolocal.scanner.LibraryScanner;
import claudiosoft.radiolocal.scanner.SchemaResolver;
import claudiosoft.radiolocal.service.RadioStationService;
import claudiosoft.radiolocal.speaker.EspeakSpeaker;
import claudiosoft.radiolocal.speaker.MarySpeaker;
import claudiosoft.radiolocal.speaker.PiperSpeaker;
import claudiosoft.radiolocal.speaker.SpeakerEngine;
import claudiosoft.radiolocal.speaker.announcement.AnnouncementEngine;
import claudiosoft.radiolocal.speaker.announcement.AnnouncementProvider;
import claudiosoft.radiolocal.speaker.announcement.ArtistInfoProvider;
import claudiosoft.radiolocal.speaker.announcement.NewsProvider;
import claudiosoft.radiolocal.speaker.announcement.NewsSource;
import claudiosoft.radiolocal.speaker.announcement.WeatherProvider;
import claudiosoft.radiolocal.tray.TrayIconManager;
import claudiosoft.radiolocal.ui.FolderPopup;
import claudiosoft.radiolocal.ui.HelpDialog;
import claudiosoft.radiolocal.ui.LinkInputDialog;
import claudiosoft.radiolocal.ui.SplashScreen;
import claudiosoft.radiolocal.ui.TrackSearchDialog;
import claudiosoft.radiolocal.utility.ExternalTools;
import claudiosoft.radiolocal.utility.YoutubeMp3Downloader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import marytts.exceptions.MaryConfigurationException;

/**
 *
 * @author claudio.tortorelli
 */
public class RadioLocal {

    // --- Componenti Statiche Globali ---
    public static BasicLogger logger;
    private static Config config;
    private static Library library;
    private static PlaylistManager playlist;
    private static TrayIconManager trayManager;
    private static AudioPlayer player;
    private static SpeakerEngine speaker;
    private static AnnouncementEngine announcementEngine;
    private static RadioStationService service;

    private static boolean libraryScanned = false;

    private static TrackSearchDialog trackSearchDlg;
    private static LinkInputDialog ytDownloadDlg;
    private static HelpDialog helpDlg;

    private static final ScheduledExecutorService logScheduler = Executors.newSingleThreadScheduledExecutor();

    // lavori lunghi fuori dai thread grafici; le scansioni restano una alla volta
    private static final ExecutorService libraryExecutor = Executors.newSingleThreadExecutor();
    private static final ExecutorService downloadExecutor = Executors.newSingleThreadExecutor();

    public static void main(String[] args) {
        try {
            System.setProperty("java.awt.headless", "false");

            // Inizializzazione di tutti i componenti
            init();

            // Avvio del servizio radio
            service.start();

            // Configurazione Menu System Tray
            addSystemTrayMenu();

            // Gestione HotKeys
            setupHotKeys();

            // Blocca il thread principale per mantenere l'app attiva
            Thread.currentThread().join();

        } catch (CTException | IOException | SQLException | MaryConfigurationException e) {
            // Se il logger è già attivo, lo usiamo, altrimenti usiamo l'err standard
            if (logger != null) {
                logger.error("Errore fatale durante l'avvio dell'applicazione", e);
            } else {
                e.printStackTrace();
            }
            System.exit(1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            Platform.exit();
        }
    }

    /**
     * Metodo di inizializzazione che istanzia tutte le dipendenze del progetto.
     *
     * TODO, parte dell'inizializzazione potrebbe essere spostata nel
     * costruttore del servizio
     */
    private static void init() throws CTException, IOException, SQLException, MaryConfigurationException {
        // 1. Configurazione e Logger
        File configFile = new File(RadioConst.CONFIG_FILE);
        if (!configFile.exists()) {
            writeDefaultConfig();
        }

        config = new Config(configFile, false);

        new File("./log").mkdirs();
        File logFile = new File(RadioConst.LOG_FILE);
        LogLevel logLevel = LogLevel.valueOf(config.get("logger", "level", "NORMAL"));
        logger = BasicLogger.get(logLevel, "RadioLocal", logFile);

        logger.info("======================================================");
        logger.info(String.format("RadioLocal - ver. %s - build %s", Version.getVersion(), Version.getBuild()));
        logger.info("======================================================");

        // splash screen
        String splashName = config.get("main", "splash", "all");
        String radioName = config.get("main", "radioName", "RadioLocal");
        startJavaFx(splashName, radioName);

        // 2. Libreria e Playlist
        LibraryScanner scanner = null;
        while (!libraryScanned) {
            Path rootPath = new File(config.get("main", "root")).toPath();
            scanner = new LibraryScanner(rootPath,
                    SchemaResolver.parseList(config.get("library", "schemas", SchemaResolver.DEFAULT_SCHEMAS)));
            try {
                library = scanner.scan();
                libraryScanned = true;
            } catch (Exception ex) {
                Object[] buttons = {"OK"};
                JOptionPane.showOptionDialog(
                        null,
                        "Nessun audio è presente nella attuale cartella audio root. Aggiorna la configurazione con il path di un'altra cartella o inserisci nella root i tuoi mp3",
                        "Avviso",
                        JOptionPane.DEFAULT_OPTION,
                        JOptionPane.WARNING_MESSAGE,
                        null,
                        buttons,
                        buttons[0]
                );

                try {
                    openConfigFile();
                } catch (IOException ex1) {

                }
                System.exit(0);
            }
        }
        playlist = new PlaylistManager(library.getAllTracks());

        // 3. UI e Audio
        trayManager = new TrayIconManager();
        player = new JavaSoundAudioPlayer();

        // 4. Speaker TTS (MaryTTS, eSpeak o Piper). Serve per presentare i brani
        // (enableSpeaker) e per il meteo, che usano un player separato
        boolean enableSpeaker = config.get("main", "enableSpeaker", "true").equalsIgnoreCase("true");
        boolean enableWeather = config.get("weather", "enabled", "true").equalsIgnoreCase("true");
        boolean enableNews = isNewsEnabled();
        AudioPlayer speechPlayer = new JavaSoundAudioPlayer();
        if (enableSpeaker || enableWeather || enableNews) {
            String speakerType = config.get("main", "speakerType", "marytts");
            try {
                if (speakerType.equalsIgnoreCase("marytts")) {
                    speaker = new MarySpeaker(speechPlayer, config);
                } else if (speakerType.equalsIgnoreCase("espeak")) {
                    speaker = new EspeakSpeaker(speechPlayer, config);
                } else if (speakerType.equalsIgnoreCase("piper")) {
                    speaker = new PiperSpeaker(speechPlayer, config);
                } else {
                    logger.warn("speakerType sconosciuto: " + speakerType);
                }
            } catch (Exception | LinkageError ex) {
                // la radio funziona anche senza voce
                logger.error("Sintesi vocale non disponibile: " + ex);
            }
        }

        // 5. Motore Annunci
        List<AnnouncementProvider> providers = new ArrayList<>();

        if (enableWeather) {
            providers.add(new WeatherProvider(
                    config.get("weather", "apiKey", ""),
                    config.get("weather", "location", "Roma,IT"),
                    config.getLong("weather", "interval", "3600")
            ));
        }

        if (config.get("artist", "enabled", "true").equalsIgnoreCase("true")) {
            providers.add(new ArtistInfoProvider(
                    config.getLong("announcements", "artist_ttl", "3600")
            ));
        }

        if (enableNews) {
            providers.add(new NewsProvider(
                    newsSources(),
                    NewsSource.parseList(config.get("news", "exclude", "")),
                    config.getLong("news", "max_age_hours", "24"),
                    newsJingle()
            ));
        }

        long globalMinInterval = config.getLong("announcements", "global_min_interval", "600");
        long weatherEveryMin = enableWeather ? config.getLong("weather", "every", "60") : 0;
        long newsEveryMin = enableNews ? config.getLong("news", "every", "60") : 0;
        announcementEngine = new AnnouncementEngine(providers, globalMinInterval, weatherEveryMin * 60, newsEveryMin * 60);

        JingleEngine jingleEngine = new JingleEngine(config);

        // 6. Servizio Radio (Il coordinatore)
        service = new RadioStationService(config, playlist, player, speechPlayer, speaker, trayManager, scanner, announcementEngine, jingleEngine);

        boolean enableDiskPing = config.get("logger", "enableDiskPing", "false").equalsIgnoreCase("true");
        if (enableDiskPing) {

            int sec = config.getInt("logger", "diskPingSeconds", "60");
            logScheduler.scheduleAtFixedRate(RadioLocal::diskPing, 10, sec, TimeUnit.SECONDS);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("Arresto dello scheduler per il disk ping");
                logScheduler.shutdownNow();
            }));
        }
    }

    /**
     * JavaFX va sempre inizializzato: serve ai dialoghi anche quando lo splash
     * screen e' disattivato.
     */
    private static void startJavaFx(final String splashName, final String radioName) {
        try {
            Platform.startup(new Runnable() {
                @Override
                public void run() {
                    Platform.setImplicitExit(false);
                    if (splashName.equalsIgnoreCase("none")) {
                        return;
                    }
                    try {
                        SplashScreen.show(
                                Path.of(SPLASH_FOLDER),
                                "ClaudioSoft",
                                radioName,
                                Version.getVersion(),
                                4.0,
                                splashName
                        );
                    } catch (Exception e) {
                        logger.error("Impossibile mostrare lo splash screen", e);
                    }
                }
            });
        } catch (Exception ex) {
            logger.error(ex.getMessage(), ex);
        }
    }

    /**
     * Apre il file di configurazione nell'editor di sistema. Su Linux l'azione
     * "edit" spesso non e' disponibile: si ripiega su "open" o su xdg-open.
     */
    private static void openConfigFile() throws IOException {
        File file = new File(RadioConst.CONFIG_FILE);
        if (java.awt.Desktop.isDesktopSupported()) {
            java.awt.Desktop desktop = java.awt.Desktop.getDesktop();
            if (desktop.isSupported(java.awt.Desktop.Action.EDIT)) {
                desktop.edit(file);
                return;
            }
            if (desktop.isSupported(java.awt.Desktop.Action.OPEN)) {
                desktop.open(file);
                return;
            }
        }
        new ProcessBuilder("xdg-open", file.getAbsolutePath()).start();
    }

    private static void diskPing() {
        if (player.isPlaying()) {
            logger.info(".");
        }
    }

    /**
     * Configura le HotKeys globali e il relativo shutdown hook.
     */
    private static void setupHotKeys() throws CTException {
        boolean enableHotKeys = config.get("main", "enableHotKeys", "true").equalsIgnoreCase("true");
        if (enableHotKeys) {
            final GlobalHotkeyManager hotkeyManager = new GlobalHotkeyManager(service, config);

            Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                @Override
                public void run() {
                    logger.info("Chiusura dell'applicazione, rimozione hot key e shutdown servizio");
                    hotkeyManager.shutdown();
                }
            }));
        }
    }

    /**
     * Aggiunge le voci di menu alla System Tray utilizzando classi anonime (no
     * lambda).
     */
    public static void addSystemTrayMenu() {
        // Volume +
        trayManager.addMenuItem("Volume +", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                try {
                    service.increaseVolume();
                } catch (CTException ex) {
                    logger.error("Errore volume+", ex);
                }
            }
        });

        // Volume -
        trayManager.addMenuItem("Volume -", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                try {
                    service.decreaseVolume();
                } catch (CTException ex) {
                    logger.error("Errore volume-", ex);
                }
            }
        });

        trayManager.addMenuItem("_________________________", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
            }
        });

        // Playback
        trayManager.addMenuItem("Brano Successivo", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                service.nextTrack();
            }
        });

        trayManager.addMenuItem("Brano Precedente", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                service.previousTrack();
            }
        });

        trayManager.addMenuItem("Pausa / Riprendi", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                service.togglePause();
            }
        });

        trayManager.addMenuItem("_________________________", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
            }
        });

        trayManager.addMenuItem("Richiesta", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        showSearchDialog();
                    }
                });
            }
        });

        if (ExternalTools.ytDlp().isFile() && ExternalTools.ffmpeg().isFile()) {

            trayManager.addMenuItem("_________________________", new java.awt.event.ActionListener() {
                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                }
            });

            trayManager.addMenuItem("Download youtube link", new java.awt.event.ActionListener() {
                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    Platform.runLater(new Runnable() {
                        @Override
                        public void run() {
                            askAndDownload();
                        }
                    });
                }
            });
        }

        trayManager.addMenuItem("_________________________", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
            }
        });

        trayManager.addMenuItem("Seleziona cartella", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Platform.runLater(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Optional<Path> path = FolderPopup.showDialog(null, Path.of(config.get("main", "root")));
                            if (path.isPresent()) {
                                changeLibraryRoot(path.get());
                            }
                        } catch (CTException ex) {
                            logger.error(ex.getMessage(), ex);
                        }
                    }
                });
            }
        });

        trayManager.addMenuItem("Forza scansione cartella corrente", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                rescanLibrary();
            }
        });

        trayManager.addMenuItem("_________________________", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
            }
        });

// Annunci Forzati
        if (isWeatherEnabled()) {
            trayManager.addMenuItem("Meteo adesso", new java.awt.event.ActionListener() {
                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    service.forceWeather();
                }
            });
        }
//
//        trayManager.addMenuItem("Forza Info Artista", new java.awt.event.ActionListener() {
//            @Override
//            public void actionPerformed(java.awt.event.ActionEvent e) {
//                service.forceArtistInfo();
//            }
//        });
//
        if (isNewsEnabled()) {
            trayManager.addMenuItem("Notizie adesso", new java.awt.event.ActionListener() {
                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    service.forceNews();
                }
            });
        }
        trayManager.addMenuItem("Informazioni sul brano", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                service.info();
            }
        });

        trayManager.addMenuItem("_________________________", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
            }
        });

        trayManager.addMenuItem("Configurazione", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                try {
                    openConfigFile();
                } catch (IOException ex) {
                    logger.error("unable to open configuration file");
                }
            }
        });

        trayManager.addMenuItem("Help", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                logger.info("Visualizza l'help");

                if (helpDlg != null) {
                    return;
                }
                Platform.runLater(() -> {
                    File helpFile = new File("./res/help.md");
                    if (!helpFile.exists()) {
                        logger.error("no help file");
                        return;
                    }
                    String helpContent;
                    try {
                        helpContent = Files.readString(helpFile.toPath());
                        helpDlg = new HelpDialog(null, helpContent);
                        helpDlg.showAndWait();
                    } catch (IOException ex) {
                        logger.error(ex.getMessage(), ex);
                    } finally {
                        helpDlg = null;
                    }
                });
            }
        });

        trayManager.addMenuItem("_________________________", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
            }
        });

        // Esci
        trayManager.addMenuItem("Esci", new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                logger.info("Richiesta di chiusura dalla TrayIcon");
                System.exit(0);
            }
        });
    }

    private static boolean isWeatherEnabled() {
        try {
            return config.get("weather", "enabled", "true").equalsIgnoreCase("true");
        } catch (CTException ex) {
            logger.error(ex.getMessage(), ex);
            return false;
        }
    }

    private static boolean isNewsEnabled() {
        try {
            return config.get("news", "enabled", "false").equalsIgnoreCase("true");
        } catch (CTException ex) {
            logger.error(ex.getMessage(), ex);
            return false;
        }
    }

    /**
     * Stacco delle notizie; null se disattivato con "jingle =".
     */
    private static File newsJingle() throws CTException {
        String path = config.get("news", "jingle", "./sounds/news.wav").trim();
        if (path.isEmpty()) {
            return null;
        }
        File file = new File(path);
        if (!file.isFile()) {
            logger.warn("Jingle delle notizie non trovato: " + path);
        }
        return file;
    }

    /**
     * Le fonti della sezione [news]: source1_url, source2_url, ...
     */
    private static List<NewsSource> newsSources() throws CTException {
        int defaultMax = config.getInt("news", "max_items", "3");
        List<NewsSource> sources = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            String key = "source" + i;
            String url = config.get("news", key + "_url", "").trim();
            if (url.isEmpty()) {
                continue;
            }
            sources.add(new NewsSource(
                    config.get("news", key + "_title", ""),
                    url,
                    NewsSource.parseList(config.get("news", key + "_keywords", "")),
                    config.getInt("news", key + "_max", String.valueOf(defaultMax))));
        }
        if (sources.isEmpty()) {
            logger.warn("Notizie attive ma nessuna fonte: aggiungere source1_url nella sezione [news]");
        }
        return sources;
    }

    private static void changeLibraryRoot(final Path root) {
        libraryExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    service.setLibraryRoot(root);
                } catch (Exception ex) {
                    logger.error("Errore nel cambio della cartella", ex);
                }
            }
        });
    }

    private static void rescanLibrary() {
        libraryExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    service.rebuildCurrentLibrary();
                } catch (Exception ex) {
                    logger.error("Errore nella scansione della libreria", ex);
                }
            }
        });
    }

    /**
     * Chiede il link sul thread JavaFX e avvia il download in background.
     */
    private static void askAndDownload() {
        if (ytDownloadDlg != null) {
            return;
        }
        String link;
        try {
            ytDownloadDlg = new LinkInputDialog();
            link = ytDownloadDlg.showDialog(null, "Inserisci link youtube", "Incolla link (Ctrl+V):");
        } finally {
            ytDownloadDlg = null;
        }
        if (!link.isEmpty()) {
            downloadLink(link);
        }
    }

    private static void downloadLink(final String link) {
        downloadExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String downloadFolder = "Downloads";
                    try {
                        downloadFolder = "%s/Downloads".formatted(config.get("main", "root"));
                    } catch (CTException ex) {
                        logger.error(ex.getMessage(), ex);
                    }
                    new File(downloadFolder).mkdir();
                    logger.info("starting download " + link);
                    YoutubeMp3Downloader downloader = new YoutubeMp3Downloader(Path.of(downloadFolder));
                    downloader.downloadMp3(link);
                    logger.info("download finished");
                    showInfoMessage("Download terminato");
                } catch (IOException ex) {
                    logger.error(ex.getMessage(), ex);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        });
    }

    private static void showInfoMessage(final String message) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                JOptionPane.showMessageDialog(null, message, "RadioLocal", JOptionPane.INFORMATION_MESSAGE);
            }
        });
    }

    private static void showSearchDialog() {
        Platform.runLater(() -> {

        if (trackSearchDlg != null) {
            return;
        }
        trackSearchDlg = new TrackSearchDialog(library.getAllTracks());
        trackSearchDlg.showAndWait().ifPresent(RadioLocal::onTrackSelected);
        trackSearchDlg = null;
        });
    }

    private static void onTrackSelected(List<Track> track) {
        service.addRequestedTrack(track);
    }

    /**
     * write the basic config file
     */
    private static void writeDefaultConfig() throws FileNotFoundException {
        String basicConf = """
                        ##### File di configurazione di RadioLocal - 1.2.1

                        # -------------------------------------------------
                        #  Main
                        # -------------------------------------------------
                        [main]
                        root = ./audioRoot
                        startVolume = 50
                        volumeStep = 5
                        enableSpeaker = false
                        # marytts, espeak oppure piper (voce più naturale)
                        speakerType = marytts
                        enableHotKeys = true
                        showBalloon = true
                        splash = all
                        radioName = RadioLocal
 
                        # -------------------------------------------------
                        #  Libreria: schemi delle cartelle, separati da |
                        #  in ordine di importanza. Campi: {anno} {lettera}
                        #  {artista} {album} {titolo} {traccia} {ignora}
                        # -------------------------------------------------
                        [library]
                        # schemas = {lettera}/{artista}/{album}/{titolo} | {lettera}/{artista}/{titolo}

                        # -------------------------------------------------
                        #  Logger
                        # -------------------------------------------------
                        [logger]
                        level = NORMAL
                        enableDiskPing = false
                        diskPingSeconds = 60

                        # -------------------------------------------------
                        #  TTS –  eSpeak
                        # -------------------------------------------------
                        [espeak]
                        # Percorso assoluto o relativo dell’eseguibile espeak (se non è nel PATH)
                        path = %s

                        # Voce da usare (it, en-us, …). Il formato è quello di eSpeak:
                        #   <lang>+<variant>   (es. it+f2 = voce femminile italiana)
                        voice = it+f2

                        # Velocità parole (default 130; valori 80-450)
                        speed = 130

                        # -------------------------------------------------
                        #  TTS - Piper (speakerType = piper)
                        # -------------------------------------------------
                        [piper]
                        # cartella della voce, relativa a quella dell'applicazione
                        model = ./tts/vits-piper-it_IT-paola-medium
                        # velocità: 1.0 normale, ammesso da 0.5 a 2.0
                        speed = 1.0
                        threads = 2

                        #  TTS –  MaryTTS
                        # -------------------------------------------------
                        [marytts]
                        # URL del server MaryTTS (di default è il server che parte con “java -jar marytts-5.2.jar”)
                        url = http://localhost:59125/process

                        # Voce da usare (es. it_IT+marc oppure en_US+alan)
                        voice = istc-lucia-hsmm

                        # Tipo di output (WAVE_FILE è quello più semplice da riprodurre)
                        output = audio/WAVE_FILE

                        # -----------------------------------------------------------------
                        #  Jingle
                        # -----------------------------------------------------------------
                        [jingle]
                        enabled = true
                        folder = ./jingle
                        random = true
                        frequency = 2

                        # -----------------------------------------------------------------
                        #  Global announcements
                        # -----------------------------------------------------------------
                        [announcements]
                        global_min_interval = 600

                        # -----------------------------------------------------------------
                        #  Meteo (OpenWeatherMap)
                        # -----------------------------------------------------------------
                        [weather]
                        enabled = false
                        location = Arezzo,IT
                        # chiave gratuita da https://openweathermap.org
                        apiKey =
                        # secondi per cui riusare i dati scaricati (minimo 600)
                        interval = 600
                        # annuncio ogni N minuti; 0 = a caso tra i brani
                        every = 60

                        # -----------------------------------------------------------------
                        #  Artist info
                        # -----------------------------------------------------------------
                        [artist]
                        enabled = false

                        # -----------------------------------------------------------------
                        #  News
                        # -----------------------------------------------------------------
                        [news]
                        enabled = false
                        # annuncio ogni N minuti; 0 = a caso tra i brani
                        every = 60
                        # notizie lette per ogni fonte
                        max_items = 3
                        # ignora le notizie più vecchie
                        max_age_hours = 24
                        # parole da escludere, separate da |
                        exclude = oroscopo
                        # stacco prima e dopo le notizie (vuoto = nessuno)
                        jingle = ./sounds/news.wav
                        # fonti: feed RSS/Atom (o pagina di un sito che ne ha uno).
                        # _keywords (facoltative, separate da |): argomenti da leggere per primi
                        source1_title = Notizie dall'Italia
                        source1_url = https://news.google.com/rss?hl=it&gl=IT&ceid=IT:it
                        source2_title = Notizie da Arezzo
                        source2_url = https://arezzotv.it/index.php?option=com_yutub&view=rss
                        source2_keywords = Arezzo | Saione
                        """;
        String espeakPath = ExternalTools.isWindows()
                ? "\"C:/Program Files/eSpeak NG/espeak-ng.exe\""
                : "espeak-ng";
        try (PrintWriter out = new PrintWriter(RadioConst.CONFIG_FILE)) {
            out.println(basicConf.formatted(espeakPath));
        }
    }
}
