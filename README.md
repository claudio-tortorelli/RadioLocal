# RadioLocal

Una piccola radio desktop con estensioni intelligenti, gestita via audio stream locale.

**Lingua:** Italiano (predefinita per le impostazioni e le TTS)  
**Licenza:** Proprietaria (claudiosoft)

---

## 1. Descrizione del Progetto

**RadioLocal** è un'applicazione desktop Java costruita per replicare l'esperienza di una radio locale. Le sue funzioni principali includono:

*   **Streaming Audio:** Gestione nativa di flussi MP3 e OGG tramite `com.googlecode.soundlibs`.
*   **Sintesi Vocale (TTS):** Due implementazioni disponibili:
    *   **MaryTTS:** Utilizza il motore del progetto DFKI (in-process per l'audio).
    *   **eSpeak:** Opzione alternativa per la sintesi vocale (nativo).
*   **Comunicazione:** La radio non è solo musica. È progettata per annunciare:
    *   Le nuove tracce (nome e album).
    *   Curiosità sull'artista (API Wikipedia).
    *   La situazione meteo (OpenWeather API).
    *   Le notizie di tendenza (News API).
*   **Gestione Richieste:** L'utente può scegliere il proprio brano tramite una finestra dialoguale o tramite hot-key.
*   **Controllo Global:** Tasti di sistema (via `JNativeHook`) per pause, volume, skip e richiesta.
*   **Tray Icon:** Icona in taskbar con notifiche (balloons) per gli annunci.

---

## 2. Architettura e Dipendenze

### Struttura del Progetto (Maven)
Il progetto utilizza Maven e Java 17. La struttura principale segue uno standard `claudiosoft`.

### Dipendenze Principali

*   **Audio (Playback e Decodifica):**
    *   `mp3spi` / `jlayer` / `vorbisspi`: Decodifica MP3/Ogg.
    *   `jaudiotagger`: Lettura metadati ID3/OGG dai file locali.
    *   `sqlite-jdbc`: Persistenza dei dati.
*   **TTS (Sintesi Vocale):**
    *   `marytts-runtime` / `marytts-lang-it`: TTS locale di alta qualità.
    *   `voice-cmu-slt-hsmm` / `voice-istc-lucia-hsmm` (Dipendenze Mary).
    *   `jna`: Utilizzata indirettamente per eSpeak (o nativo su Linux).
*   **UI e Interfacce:**
    *   `swing`: Per finestre e dialoghi.
    *   `jnativehook`: Per hot-key globali (tasti ESC combinati).
    *   `tray`: Icona di sistema.
*   **Utility e Logging:**
    *   `slf4j` / `logback`: Logging (file locale).
    *   `jackson-databind`: Parsing API JSON.
    *   `commons-io`: File I/O.
    *   `ctutils` (Dipendenza interna): Utilità generiche (Config, Logger, Exception).

---

## 3. Componenti Chiave e Logica

### `RadioLocal` (Main)
Punto di ingresso.
*   Carica la configurazione (`radiolocal.cfg`).
*   Avvia lo scanner della libreria (`LibraryScanner`).
*   Imposta il logger.
*   Avvia il servizio principale (`RadioStationService`) in modo asincrono (thread dedicato).
*   Registra un `shutdown-hook` per pulire risorse.

### `RadioStationService` (Core)
È il motore del sistema.
*   **Gestione Coda:** Tiene traccia delle richieste (`BlockingQueue`).
*   **Ciclo di Gioco (PlayLoop):**
    1.  **Forza (Esc+Left):** Predisponga la traccia per il prossimo brano.
    2.  **Richiesta:** Prende la prossima traccia dalla coda.
    3.  **Shuffle:** Prende un brano casuale dalla libreria.
*   **Speaker:** Costruisce il testo da dire e invia il `Future` al `MarySpeaker`/`EspeakSpeaker`.
*   **Hotkey Wrapper:** Delega le interazioni (volume, pausa) a `GlobalHotkeyManager`.
*   **Tray Icon:** Aggiorna lo status e le notifiche.

### `AnnouncementEngine` + Provider
Il cervello dei messaggi vocali.
*   **Logic:** Decide se fare un annuncio (probabilistico) e seleziona il provider (Meteo, Artist, News).
*   **Provider:**
    *   `ArtistInfoProvider`: Chiama Wikipedia API.
    *   `WeatherProvider`: Chiama OpenWeather API.
    *   `NewsProvider`: Chiama NewsAPI.

### `JavaSoundAudioPlayer`
Gestisce il playback MP3/OGG e le voci TTS.
*   Supporta pause, volume, stop.
*   Converte il TTS in WAV tramite MaryTTS.
*   Utilizza `SourceDataLine` per la gestione del mixer.

### `GlobalHotkeyManager`
Usa `JNativeHook` per intercettare tasti globali.
*   Gestisce combinazioni tipo `ESC + UP` (Volume up) o `ESC + H` (Help).
*   Supporta anche `Ctrl + Shift` se configurato.

---

## 4. Configurazione e Setup

La configurazione avviene tramite il file `radiolocal.cfg`.

### Esempio di `radiolocal.cfg`

```properties
# -------------------------------------------------
#  Main
# -------------------------------------------------
[main]
root = E:\Music
 
startVolume = 50
volumeStep = 5

enableSpeaker = true
speakerType = marytts
enableHotKeys = true
showBalloon = true

# -------------------------------------------------
#  Logger
# -------------------------------------------------
[logger]
file = radiolocal.log
level = NORMAL

# -------------------------------------------------
#  TTS –  eSpeak (locale, binario “light”)
# -------------------------------------------------
[espeak]
# Percorso assoluto o relativo dell’eseguibile espeak (se non è nel PATH)
path = "C:\Program Files\eSpeak NG\espeak-ng.exe"

# Voce da usare (it, en-us, …). Il formato è quello di eSpeak:
#   <lang>+<variant>   (es. it+f2 = voce femminile italiana)
voice = it+f2

# Velocità parole (default 130; valori 80‑450)
speed = 130

# -------------------------------------------------
#  TTS –  MaryTTS (server locale HTTP)
# -------------------------------------------------
[marytts]
# URL del server MaryTTS (di default è il server che parte con “java -jar marytts-5.2.jar”)
url = http://localhost:59125/process

# Voce da usare (es. it_IT+marc oppure en_US+alan)
voice = istc-lucia-hsmm

# Tipo di output (WAVE_FILE è quello più semplice da riprodurre)
output = audio/WAVE_FILE


# -----------------------------------------------------------------
#  Global announcements
# -----------------------------------------------------------------
global_min_interval = 600

# -----------------------------------------------------------------
#  Meteo (OpenWeatherMap)
# -----------------------------------------------------------------
[weather]
enabled = false
location = Arezzo,IT          
apiKey = ************
interval = 3600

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

```

### Avvio
```bash
mvn clean package
java -jar target/RadioLocal-1.0.0-SNAPSHOT.jar
```

---

# RadioLocal: Developer Documentation

## Project Overview
**RadioLocal** is a desktop application (Java 21) that functions as a local radio player and voice assistant. It manages a local music library, playback via system audio, and text-to-speech (TTS) announcements (weather, news, artist info). Key features include YouTube downloading and integration with external tools for track extraction.

## Technology Stack
-   **Language:** Java 21
-   **GUI:** Swing (`java.awt`, `javax.swing`)
-   **Audio Playback:** Java Sound API (`javax.sound.sampled`)
-   **Data Storage:** SQLite (via JDBC)
-   **System Trays & Hotkeys:** JNativeHook (`com.github.kwhat.jnativehook`)
-   **Metadata Parsing:** JAudioTagger (`org.jaudiotagger`)
-   **TTS Engines:** `MaryTTS` / `eSpeak-ng`
-   **Web/Download Tools:** `yt-dlp`, OpenWeatherMap, NewsAPI

---

## Project Structure & Dependencies

### Core Modules
1.  **`RadioLocal.java`**: Application Entry Point. Initializes config, logger, scanner, and the service manager.
2.  **`model` Package** (`Artist`, `Album`, `Track`, `Library`): Data structures for the music catalog. Immutable entities where possible.
3.  **`scanner` Package** (`LibraryScanner`): Scans directories for audio files, reads ID3 tags, infers metadata from file paths, and persists to SQLite.
4.  **`player` Package** (`AudioPlayer`, `JavaSoundAudioPlayer`): Handles playback logic, shuffling (shuffled via `PlaylistManager`), volume control.
5.  **`service` Package** (`RadioStationService`): Business logic coordinator. Manages the queue of tracks, handles hotkey requests, and triggers TTS announcements.
6.  **`speaker` Package** (`EspeakSpeaker`, `MarySpeaker`, `AnnouncementEngine`): Handles Text-to-Speech synthesis (external binaries/JAR) and schedules weather/news/artist announcements.
7.  **`ui` & `tray` Packages**: `TrayIconManager` (UI container), `FolderPopup`, `LinkInputDialog`.

### External Dependencies
The project requires external executables or jars to be present in specific locations:
1.  `./res/ffmpeg/bin/ffmpeg.exe` (or Linux equivalent).
2.  `./res/yt-dlp.exe` (Binary executable for yt-dlp).
3.  Optional: `espeak-ng.exe` or local MaryTTS JAR support.

---

## Core Components Architecture

### 1. Initialization Flow (`RadioLocal.main`)
The application follows a strict initialization sequence to prevent race conditions:
1.  **Configuration:** Checks for `radiolocal_config.txt`. Creates default if missing.
2.  **Logger:** Setup via `BasicLogger`.
3.  **Library Scan:** Uses `LibraryScanner` to scan the defined root path and build an in-memory `Library` object persisted to SQLite (using relative paths).
4.  **UI & Audio:** Initializes `TrayIconManager`, `JavaSoundAudioPlayer`, and TTS engines.
5.  **Services:** Starts `RadioStationService`.
6.  **Hotkeys:** Registers JNativeHook listeners if enabled.
7.  **Blocking Main Thread:** Uses `Thread.currentThread().join()` to prevent thread termination while UI threads are waiting (e.g., Swing Events).

### 2. Data Flow: Library & Playback
-   **Scan:** `LibraryScanner` reads files recursively using `Files.walkFileTree`. It attempts JAudioTagger first; if tags are missing, it parses the directory path structure to infer Artist/Album metadata.
-   **Persistence:** Data is stored in SQLite with relative paths (`root.relativize(path)`). This allows the user to change the "Root" folder later without corrupting data or re-scanning everything.
-   **Play:** `RadioStationService` coordinates the stream.
    -   Prioritizes "Forced Tracks" (from hotkeys).
    -   Uses a `BlockingQueue` (`LinkedBlockingQueue`) for explicit track requests (UI clicks).
    -   Falls back to `PlaylistManager.next()` if no other queue exists.

### 3. TTS & Announcements
-   **Engine Selection:** Configurable via `Config`. Options: `marytts` or `espeak`.
-   **Providers**: `AnnouncementEngine` selects which text to speak (Weather, News, Artist) based on weighted probability.
-   **Triggering:**
    -   **Automatic:** When a track plays (`maybeGenerate`).
    -   **Forced:** Via Tray Menu items ("Forza Meteo", "Forza Info Artista").

### 4. Hotkeys (JNativeHook)
-   Implements `com.github.kwhat.jnativehook.GlobalScreen` for low-level key interception.
-   **Prefix Logic:** Uses ESC as a prefix to avoid conflict with system shortcuts (e.g., Ctrl+Alt+Del).
-   **Keys:** `UP/DOWN/RIGHT/LEFT/P/I/H/Q/W/A/N`.

---

## Configuration Guide

The configuration is stored in `radiolocal_config.txt`. The format is key-value based.

### Example: Default Config Structure
```ini
[main]
root = ./audioRoot
enableSpeaker = false
speakerType = marytts  # options: marytts, espeak
enableHotKeys = true
showBalloon = true

[logger]
level = NORMAL

# TTS configuration sections...
```

### Key Configuration Keys
-   `main.root`: Path to your music folder (relative to application start dir).
-   `main.startVolume`: Initial audio volume (0-100).
-   `speakerType`: Choose TTS engine (`marytts` requires local jar/server, `espeak` requires exe).

---

## Usage & Running

### Prerequisites
Ensure the following exist in your project directory or specified paths:
1.  **ffmpeg**: `./res/ffmpeg/bin/ffmpeg.exe`
2.  **yt-dlp**: `./res/yt-dlp.exe`
3.  **(Optional) MaryTTS JAR**: Used if `speakerType` is `marytts`.

### Running the Application
1.  Execute `RadioLocal.java`:
    ```bash
    javac -cp <your-cp> RadioLocal.java ...
    java -cp <your-cp> RadioLocal
    ```
2.  The app will launch, display a system tray icon, and block main threads (prevents crash exit).
3.  **Hotkeys** become active immediately upon startup.

### Updating the Library
-   Click **"Seleziona cartella"** in the tray menu to change the `root` path. The library will be re-scanned if it detects a config change or missing DB file.

---

## API Reference (Selected Methods)

### `RadioStationService`
-   `void addRequestedTrack(Track track)`: Adds an explicit request (UI click).
-   `void nextTrack()`: Jumps to the next track in queue, ignoring current position.
-   `void previousTrack()`: Jumps back one step and sets as "Forced".
-   `void setLibraryRoot(Path rootPath)`: Reloads scanner and DB.

### `JavaSoundAudioPlayer`
-   `void play(Track track)`: Starts playback using `SourceDataLine`.
-   `int getVolume()`: Returns volume 0-100 (mapped to FloatGain).
-   `void setVolume(int percent)`: Applies gain if line is active.

### `LibraryScanner`
-   `Library scan(boolean forced)`: Rebuilds DB or loads from it.
-   Handles metadata inference via path structure: `Letter/Artist/Album/File.mp3`.
