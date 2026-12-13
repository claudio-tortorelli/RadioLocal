# RadioLocal

Una piccola radio desktop con estensioni intelligenti, gestita via audio stream locale.

**Lingua:** Italiano (predefinita per le impostazioni e le TTS)  
**Licenza:** Proprietaria (claudiosoft)

> **RadioLocal** è una piattaforma radiofonica desktop sviluppata in Java (JVM), capace di gestire librerie musicali locali, scaricamento automatico da YouTube e funzionalità avanzate come la sintesi vocale (TTS) e le notifiche intelligenti.

Questa documentazione si divide in due parti:
1.  **Guida Utente**: Come usare il software.
2.  **Guida Sviluppatore**: Implementazione tecnica delle classi principali (`PlaylistManager`, `RadioStationService`).

---

# 1) Documentazione Utente

## 1.1 Installazione e Configurazione

Per prima cosa è necessario avere installato il JDK in ambiente Linux o Windows. Il programma scarica automaticamente le dipendenze, ma richiede alcuni strumenti esterni per funzionare correttamente.

### Requisiti Hardware/Software
-   **Java Runtime** (JRE/JDK) configurato nel path di `java`.
-   **FFmpeg**: Deve essere presente a `/res/ffmpeg/bin/ffmpeg.exe` (Windows).
-   **yt-dlp**: Deve essere presente a `/res/yt-dlp.exe` per il download video.

### Configurazione
La configurazione avviene tramite il file `.txt`: `radiolocal_config.txt`. Si trova di default nella directory dell'applicazione o è leggibile dal menu trayer.
Ecco alcuni parametri chiave da configurare:
```properties
# Spostamento root musicale (path assoluto o relativo)
root = ./myMusic

# Abilita il TTS (Sintesi vocale)
enableSpeaker = true
speakerType = marytts # oppure 'espeak'

# API per Meteo e News
[weather]
apiKey = tua_key_openweathermap

[announcements]
news_api_key = tua_key_newsapi
```

## 1.2 Utilizzo Principale

### Libreria Locale
Il programma scansiona automaticamente una cartella indicata in `radiolocal_config.txt`. I brani presenti (MP3, OGG, WAV) vengono catalogati con il nome dell'Artista e dell'Album dedotti dai tag ID3 o dal path del file.

**Cosa fare:**
1.  Apri RadioLocal.
2.  Seleziona la cartella musicale principale tramite il menu System Tray (icona a sinistra).
3.  Il programma inizierà ad analizzare le tracce presenti.

### Riproduzione e Playlist
Il software riproduce le tracce in **shuffling continuo**. Quando si finisce una lista, ne genera una nuova casualmente.

**Azioni disponibili:**
-   **Tracce Successive**: Tasto "Next" o combinazione tasti globali (`ESC` + Frecce).
-   **Pausa/Ripresa**: Usa il pulsante di pause nel menu trayer o i tasti `ESC` + P.
-   **Volume**: Usa il volume presente nel tray (icona) o `ESC` + Freccia su/giù.

## 1.3 Caricamento YouTube e Conversione MP3

RadioLocal può scaricare brani da YouTube e convertirli in MP3 localmente.

### Scaricare Singola Traccia
1.  Apri il menu System Tray (icona radio).
2.  Seleziona voce **"Download youtube link"**.
3.  Incolla l'URL del video su YouTube nella finestra che appare.
4.  Il file MP3 verrà creato nella directory `./Downloads` e verrà aggiunto alla libreria locale automaticamente al successivo scansionamento.

### Scarico Massivo (HitParade Italia)
Se vuoi scaricare una lista completa di brani dell'anno corrente da HitParadeItalia:
1.  Avvia il programma dalla console come script Java.
2.  Usa l'esempio in `ItalianHitDownloader.java`.
3.  Il programma si scaricherà automaticamente le tracce e convertirle in MP3 (fino al limite di tempo/configurazione).

## 1.4 Annunci Intelligenti (TTS)

RadioLocal può annunciare automaticamente informazioni sulle tracce o news esterne utilizzando la sintesi vocale integrata.

### Funzionalità
-   **Annuncio Artistico**: Legge il nome dell'artista e l'introduzione dalla Wikipedia (se disponibile).
-   **Meteo**: Legge la temperatura in tempo reale nella località configurata.
-   **News**: Annuncia le prime notizie di oggi.

### Come Attivarli
Devi abilitare le provider nel menu System Tray o tramite config:
```properties
[weather]
enabled = true
interval = 1 # Ogni 60 secondi (default)

[artist]
enabled = true
interval = 60 # Ogni 60 secondi

[news]
enabled = true
interval = 60
```

> **Nota**: Attivare il TTS richiede una voce configurata (es. MaryTTS o eSpeak). Se disabilitato, le funzionalità non si attivano.

## 1.5 Comandi Globali (Hotkeys)

Per un'esperienza più fluida su Windows/Linux/Mac, usa i tasti globali:
-   `ESC` + Freccia Su: Volume +
-   `ESC` + Freccia Giù: Volume -
-   `ESC` + Frecce Destra/ sinistra: Brano Successivo/Precedente
-   `ESC` + I: Info Artista Forzata
-   `ESC` + P: Pause/Ripresa
-   `ESC` + Q: Uscita (Chiusura App)
-   `ESC` + H: Mostra Help

---

# 2) Documentazione per lo Sviluppatore

Questa sezione è rivolta agli sviluppatori che vogliono comprendere l'architettura interna o estendere le funzionalità.

## 2.1 Architettura
Il sistema è modularizzato in classi responsabili di compiti specifici, orchestrato principalmente da `RadioStationService`.

-   **Core**: Gestisce lo stato globale e la riproduzione sequenziale (shuffling).
-   **I/O & Servizi**: Gestione librerie locali (`LibraryScanner`), API Web (`ArtistInfoProvider`, `WeatherProvider`).
-   **Input/Output**: Player Audio, TTS Engine, Hotkeys Globali.

## 2.2 File di Configurazione

Il file di configurazione è leggibile dal formato a sezioni `[]`.

### Esempio Struttura
```ini
[main]
root = ./audioLibreria
startVolume = 50
enableSpeaker = true
splash = none

[speaker.marytts]
voice = it_IT+marc
output = audio/WAVE_FILE

[jingle]
enabled = true
folder = ./jingles
frequency = 1
```

## 2.3 Classi Chiave (API Principale)

### `PlaylistManager`
Classa centrale per la gestione della coda tracce. Gestisce il *shuffle continuo* e le trasizioni tra brani.

**Esempio Uso:**
```java
// Crea una nuova playlist da un elenco di Track
PlaylistManager pm = new PlaylistManager(allTracks);

// Recupera traccia attuale o successiva (triggera reshuffle se finito)
Track nextTrack = pm.next(); 
// O la precedente
Track prevTrack = pm.previous();

// Controlla quale brano è in riproduzione
Track current = pm.current(); 
```

**Logica di `reshuffle()`**:
-   Se l'indice corrente raggiunge il numero totale, riduce la lista alla sua dimensione originale e rimescola casualmente (`Collections.shuffle`).
-   Questo assicura che ogni canzone abbia una certa probabilità di apparire a caso nell'elenco.

### `RadioStationService`
È il "cervello" del sistema. Gestisce il ciclo di riproduzione principale, processando le richieste (user o forzate) e sincronizzando player e announcements.

**Metodi Esponibili:**
```java
// Inserisce una traccia nella coda delle richieste da parte dell'utente
public void addRequestedTrack(Track track);

// Avvia il servizio (lancia il thread principale playLoop())
public void start();

// Controlli volume e stato player pubblico
public void increaseVolume() throws CTException;
public void decreaseVolume() throws CTException;
public Track getCurrentTrack();
public boolean isPlaying();

// Gestione Comandi Globali / Hotkeys
public void nextTrack();       // Skip immediato
public void previousTrack();   // Forzazione precedente -> priority
public void togglePause();     // Pause/Ripresa
public void handleEsc();       // ESC+Q (Exit)
```

**Logica Interna (`playLoop`):**
Il ciclo principale segue una priorizzazione precisa:
1.  **Tracce Forzate**: Se un hotkey come `ESC` + Left viene premuto, la traccia diventa prioritaria e il sistema le dà priorità immediata sopra la coda.
2.  **Richieste Utilizzatore**: Controlla `requestQueue`.
3.  **Auto-Play**: Se non ci sono richieste, prende dal `PlaylistManager.next()`.

Gestisce anche la sequenza logica:
1.  Annuncio (se TTS abilitato e random).
2.  SpeechBuilder (intro del brano).
3.  Riproduzione Track (`JavaSoundAudioPlayer`).
4.  Finale Jingle (se presente).

## 2.4 Gestione Input e Player

### `JavaSoundAudioPlayer`
Utilizza l'API Java Sound (`javax.sound.sampled`) per gestire flussi audio MP3/OGG/WAV.
-   Supporta gestione del volume (`setVolume`, `getVolume`) tramite il mixer di sistema.
-   Gestisce pause e riprese in modo thread-safe.

### `SpeakerEngine` (TTS)
Interfaccia astratta (`Interface SpeakerEngine`). Implementata via `MarySpeaker` o `EspeakSpeaker`.

**Esempio Creazione:**
```java
// Inizializza con AudioPlayer e Config
SpeakerEngine speaker = new MarySpeaker(player, config);

// Esegui sintesi vocale (sincrono rispetto al thread)
Future<?> result = speaker.speak("Benvenuti in RadioLocal.");
result.get(); // Blocchi finché l'audio non è finito (o asincrono se implementazione diversa)
```

## 2.5 Announcements & Web Services

RadioLocal utilizza un'architettura `AnnouncementProvider` astratto per estensibilità.

**Interface:**
```java
public interface AnnouncementProvider {
    Optional<String> getAnnouncement(Track currentTrack);
}
```

### Implementazioni Disponibili
1.  **ArtistInfoProvider**: Chiama l'API di Wikipedia per introdurre l'artista. (TTL cache).
2.  **WeatherProvider**: Chiama OpenWeatherMap API.
3.  **NewsProvider**: Chiama NewsAPI.org.

**Uso nel servizio:**
```java
// Forza un annuncio (es. dalla console)
Optional<String> text = announcementEngine.forceAnnouncement(ArtistInfoProvider.class, currentTrack);
if (text.isPresent()) {
    speaker.speak(text.get());
}
```

## 2.6 System Tray & Hotkeys

### `GlobalHotkeyManager`
Gestisce i tasti globali tramite JNativeHook (`com.github.kwhat.jnativehook`).
-   Supporto per combinazione prefissata `ESC + Tasto`.
-   Gestione dello stato `escPressed` (volatile boolean) per gestire sequenze multiple.

**Esempio Configurazione:**
```java
// Registrazione hook
GlobalHotkeyManager key = new GlobalHotkeyManager(service, config);

// Eventuale rimozione hook all exit
Runtime.getRuntime().addShutdownHook(new Thread(() -> {
    key.shutdown();
}));
```

### `SplashScreen` & UI
-   Usa JavaFX (`Stage`, `Timeline`) per un'animazione iniziale.
-   Supporto immagini dinamiche da cartella `/splash`.
-   Timeout configurabile (default 4s).

## 2.7 Gestione Libreria Locale

**`LibraryScanner`**: Scansiona percorsi di directory, legge tag ID3 (`org.jaudiotagger`) e inferisce path se metadati mancanti.
```java
// Carica/scansiona libreria in memoria
Library scanner = new LibraryScanner(rootPath);
Library lib = scanner.scan(); // Se null DB esistente

// Persistenza SQLite (località)
scanner.persistLibrary(lib); 
```

## 2.8 Download YouTube (`YoutubeMp3Downloader`)

Utilizza `yt-dlp` locale per scaricare MP3.
**Requisiti:**
-   File binario `ffmpeg.exe` e `yt-dlp.exe` nel `./res/`.
-   Gestione errori process builder e controllo exit code.

## 2.9 Tipi di Errore Comuni
-   **CTException**: Generalmente da `commons.CTException`, usata per gestire config file e logica base.
-   **IOException**: I/O del sistema di file o database.
-   **InterruptedException**: Se il programma è interrotto dall'utente (ESCR+Q).

---

### Nota Avanzata: Personalizzazione TTS

Per cambiare la voce di sintesi vocale:
1.  Apri `radioLocal_config.txt`.
2.  Trova la sezione `[marytts]` o `[espeak]`.
3.  Modifica `voice = <nome_voce>`.

### Tipi di Dati Importanti
-   **Track**: Rappresenta un singolo brano con file, titolo, artista, album e durata.
-   **Library**: Struttura a mappa (Artist -> Album -> Track) ottimizzata per ricerca rapida.
-   **Config**: Usa `commons.Config` per gestire le proprietà applicative.