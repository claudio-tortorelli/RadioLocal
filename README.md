# RadioLocal

Radio desktop che riproduce in shuffle una libreria musicale locale. Si controlla dall'icona nella system tray e con hot key globali. Funziona su Windows; il supporto Linux (x86_64) è in fase di verifica.

**Licenza:** vedi il file `LICENSE`.

## Avvio

| Sistema | Comando |
|---|---|
| Windows | `start.bat` |
| Linux | `sh start.sh` |

Gli script cercano `dist/RadioLocal.jar` e, al primo avvio, scaricano in `jre/` un JRE Azul Zulu 21 **con JavaFX**. Il JAR non contiene JavaFX: se lo avvii a mano, usa un Java che lo includa.

Se la cartella musicale non è leggibile, l'app mostra un avviso e apre il file di configurazione.

### Note per Linux

- La system tray non è disponibile su tutti gli ambienti desktop (per esempio GNOME senza estensioni). Senza tray non ci sono menu né notifiche.
- Le hot key globali richiedono una sessione X11.
- `yt-dlp` e `ffmpeg` vengono cercati in `res/` e poi nel `PATH`.
- Per la voce eSpeak installa `espeak-ng` e imposta `path = espeak-ng`.
- Una configurazione copiata da Windows va adattata (`root`, percorso di eSpeak).

## Menu della tray

Volume +/-, brano successivo e precedente, pausa, richiesta di brani, download di un link YouTube (solo se `yt-dlp` e `ffmpeg` sono presenti), selezione di una sottocartella della root, nuova scansione, informazioni sul brano, configurazione, help, esci.

La cartella scelta dal menu vale fino alla chiusura: al riavvio si riparte da `root`.

## Hot key (tenendo premuto ESC)

| Tasto | Azione |
|---|---|
| Freccia su / giù | Volume |
| Freccia destra / sinistra | Brano successivo / precedente |
| P | Pausa / riprendi |
| I | Informazioni sul brano |
| H | Elenco delle hot key nel log |
| Q | Esci |

## Libreria

- Formati: MP3, OGG, FLAC, WAV.
- La libreria è salvata in `library.db` dentro la cartella root. I file aggiunti o rimossi, e le modifiche agli schemi, hanno effetto solo dopo "Forza scansione cartella corrente".
- I download da YouTube finiscono in `<root>/Downloads`, con i tag già scritti.

### Come vengono ricavati i dati

1. Titolo, artista e album vengono letti dai tag.
2. Ciò che manca si ricava dal percorso, secondo gli schemi.
3. Il titolo viene ripulito: "Official Video", "HD" e simili, numero di traccia, artista ripetuto, ospiti ("feat.", salvati a parte).

### Schemi delle cartelle

Ogni parte dello schema è una cartella, l'ultima è il nome del file senza estensione. Campi: `{anno}`, `{lettera}`, `{artista}`, `{album}`, `{titolo}`, `{traccia}`, `{ignora}`. Il resto del testo deve corrispondere alla lettera. Vince il primo schema che corrisponde.

Senza configurazione valgono, in ordine:

```
Downloads/{titolo}
{anno}/{artista}/{titolo}
{lettera}/{artista}/{album}/{titolo}
{lettera}/{artista}/{titolo}
{anno}/{titolo}
{artista}/{album}/{titolo}
{artista}/{titolo}
{titolo}
```

Si possono cambiare in due modi:

- **Per tutta la libreria**, in `radiolocal_config.txt`: `[library]`, `schemas = ...`, separati da `|`. L'elenco sostituisce quello predefinito.
- **Per una cartella e le sue sottocartelle**, con un file `radiolocal_schema.txt` in quella cartella: uno schema per riga, `#` per i commenti. I percorsi partono dalla cartella che contiene il file. Se nessuno corrisponde, si passa ai file delle cartelle superiori e poi agli schemi generali.

Esempio di `radiolocal_schema.txt`:

```
# compilation: nessuna cartella per artista
{album}/{traccia} - {artista} - {titolo}
```

## Configurazione

`radiolocal_config.txt`, nella cartella dell'applicazione, viene creato al primo avvio.

| Sezione | Chiavi |
|---|---|
| `[main]` | `root`, `startVolume`, `volumeStep`, `enableSpeaker`, `speakerType` (`marytts` o `espeak`), `enableHotKeys`, `showBalloon`, `splash` (`all`, `none` o il nome di un'immagine), `radioName` |
| `[library]` | `schemas` |
| `[logger]` | `level`, `enableDiskPing`, `diskPingSeconds` |
| `[espeak]` | `path`, `voice`, `speed` |
| `[marytts]` | `voice` |
| `[jingle]` | `enabled`, `folder`, `random`, `frequency` (ogni quanti brani) |
| `[weather]` | `enabled`, `apiKey` (OpenWeatherMap), `location`, `interval` (secondi di validità dei dati, minimo 600), `every` (minuti tra gli annunci) |
| `[artist]` | `enabled` |
| `[news]` | `enabled`, `every`, `max_items`, `max_age_hours`, `exclude`, `jingle`, `sourceN_url`, `sourceN_title`, `sourceN_keywords`, `sourceN_max` |
| `[announcements]` | `global_min_interval`, `artist_ttl` (tempi in secondi) |

Gli annunci richiedono `enableSpeaker = true`.

Il file generato al primo avvio contiene già la sezione `[announcements]`; nelle configurazioni create in precedenza va aggiunta a mano:

```ini
[announcements]
global_min_interval = 600
```

## Meteo

Con `[weather] enabled = true` e una chiave [OpenWeatherMap](https://openweathermap.org) la radio legge le condizioni attuali, la previsione per le prossime 12 ore e quella per domani.

- **Programmato:** ogni `every` minuti (predefinito 60), tra un brano e l'altro. Con `every = 0` viene invece estratto a caso.
- **Su richiesta:** `ESC + W` oppure "Meteo adesso" nel menu. Il brano si ferma, viene letto il meteo e poi riprende.

La voce viene attivata anche con `enableSpeaker = false`; in quel caso i brani non vengono presentati.

## Notizie

Con `[news] enabled = true` la radio legge i titoli da feed RSS o Atom, senza chiavi API.

```
[news]
enabled = true
every = 60
max_items = 3
max_age_hours = 24
exclude = oroscopo
source1_title = Notizie dall'Italia
source1_url = https://news.google.com/rss?hl=it&gl=IT&ceid=IT:it
source2_title = Notizie da Arezzo
source2_url = https://arezzotv.it/index.php?option=com_yutub&view=rss
source2_keywords = Arezzo | Saione
```

- Fino a 20 fonti (`source1` ... `source20`). `sourceN_url` può essere anche la pagina di un sito che dichiara un feed.
- `sourceN_keywords` indica gli argomenti prioritari, in ordine di importanza. Vengono lette prima le notizie che li contengono, poi le altre dalla più recente, fino a `max_items`. Non escludono nulla.
- `jingle` è lo stacco suonato prima e dopo le notizie (predefinito `./sounds/news.wav`, vuoto per disattivarlo).
- Le notizie vanno in onda ogni `every` minuti (0 = a caso), oppure con `ESC + N` o "Notizie adesso" nel menu. Quelle già lette non vengono ripetute fino al riavvio.
- Per cercare un argomento su Google News: `https://news.google.com/rss/search?q=Saione&hl=it&gl=IT&ceid=IT:it`.
- Prima di diffondere le notizie in pubblico controllare le condizioni d'uso di ogni fonte.

## Voce Piper

Con `speakerType = piper` la voce è generata da [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) con la voce italiana Paola: una rete neurale eseguita in locale, su CPU, senza rete e senza programmi installati.

La voce (circa 80 MB, non in git) va in `tts/vits-piper-it_IT-paola-medium`, scaricata da [tts-models](https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-it_IT-paola-medium.tar.bz2) ed estratta in `tts/`. `release.bat` la include nel pacchetto. Le librerie (Windows e Linux x64) sono in `localDeps` e finiscono nel JAR.

Il codice di eSpeak NG usato per la pronuncia è GPL-3.0: tenerne conto, insieme alla licenza della voce, se si distribuisce il pacchetto.

## Uso da chiavetta USB

1. Creare il pacchetto con `release.bat` ed estrarlo sulla chiavetta.
2. Copiare in `res` `yt-dlp.exe` e `ffmpeg` (servono solo per i download).
3. Avviare `start.bat` una volta con la connessione, per scaricare il JRE in `jre`; in alternativa copiare la cartella `jre` già scaricata.
4. Mettere la musica in `audioRoot`. In `radiolocal_config.txt` usare percorsi relativi (`root = ./audioRoot`), perché la lettera dell'unità cambia da un PC all'altro.

Per la voce usare `piper` o `marytts`, non `espeak`, che richiede un programma installato.

## Sviluppo

Java 21 e Maven.

```
mvn clean package
```

Il comando esegue i test e produce il JAR in `target/`.

L'esecuzione dall'IDE usa JavaFX preso da Maven. Il JAR prodotto invece non lo include (è escluso dallo shade plugin): per eseguirlo con `java -jar` serve un Java con JavaFX. Su Windows `release.bat` crea poi gli archivi di distribuzione in `release/`.

Componenti principali: `RadioStationService` (ciclo di riproduzione), `LibraryScanner` (libreria e database), `JavaSoundAudioPlayer`, `AnnouncementEngine`, `SpeakerEngine`.

`ItalianHitDownloader` e `AudioFileRenamer` sono strumenti separati, da eseguire a parte. Attenzione: `AudioFileRenamer` lavora sempre su una cartella scritta nel codice.
