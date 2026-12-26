# RadioLocal — project.md

Ultimo aggiornamento: 26/12/2026 (branch `develop-webStream`, versione nel pom 1.4.0)

## Scopo

Radio desktop (Java 21 + Maven) che riproduce in shuffle una libreria musicale locale, con jingle, voce sintetica, meteo e notizie. Deve poter girare in autonomia da una chiavetta USB.

Evoluzione allo studio: trasmettere "on air" lo stesso audio a client web, in prospettiva come radio di quartiere senza scopo di lucro (intrattenimento e informazione).

## Requisiti iniziali

- Java 21 e Maven; il codice nuovo non usa lambda.
- Funzionamento su Windows e Linux.
- Nessun software da installare sul PC che esegue l'applicazione.
- Nessuna IA cloud per la voce.

## Requisiti per "On Air" (studio, non implementato)

- Opzionale: se disattivato l'applicazione resta com'è.
- Lo stream segue palinsesto e forzature locali. (Superato per il profilo on air autonomo: palinsesto e forzature arrivano da remoto.)
- Primo rilascio: sola pagina web (APK Android rimandato).
- I client ascoltano e accodano richieste; non selezionano cartelle, non forzano scansioni, meteo o news, non interrompono il flusso.
- Le richieste remote possono modificare anche l'ascolto locale.
- La dimensione della coda è gestita e comunicata a chi richiede, prima della richiesta.
- Palinsesto visibile ai client quando sarà abilitato.

Studio completo: https://claude.ai/artifact/LjyJxqT7Ncf2Geh12qyDEx

### Radio Saione Indipendente (nome della web radio)

- Stessa applicazione del desktop, con un profilo "on air" diverso.
- In onda in modo autonomo, senza regia continua.
- Da remoto, con account: trasmissioni forzate, programmazione a orari, annunci forzati.
- Nell'intrattenimento solo contenuti liberi.
- Associazione Saione Viva: non iscritta al RUNTS.
- Ipotesi tecnica: server Linux senza scheda audio; l'orologio detta il ritmo dello stream.
- Precedenza proposta: forzatura, programma a orario, richiesta, rotazione automatica.

### Punti aperti

- Limiti della coda (proposta: 10 totali, 3 per ascoltatore, nessun doppione).
- Associazione individuata: Saione Viva (viva.saione.it). Difficilmente sostiene circa 1.400 €/anno di licenze (più server).
- Scenario proposto, da decidere: voce e musica libera (fuori dai repertori SIAE/SCF, da verificare), server circa 60–90 €/anno. In tal caso stream e ascolto locale devono usare solo brani ammessi, oppure avere palinsesti distinti.
- Quote/donazioni, richieste degli ascoltatori e provenienza dei file: da chiarire con SIAE e SCF.
- AGCOM (regole in consultazione), eventuale testata registrata, permessi sui feed di notizie.
- Cosa significa "trasmissione forzata": file caricato, diretta a voce o scelta di brani.
- Numero di account e ruoli.
- Dove gira il profilo on air (server a noleggio o PC dell'associazione).

## On Air: dove eravamo rimasti (26/12/2026)

Stato: studio sospeso, nessuna modifica al codice. Si riprende eventualmente su `develop-webStream`.

### Proposta per Radio Saione Indipendente

- RadioLocal su un piccolo server Linux senza schermo né scheda audio, con un profilo "on air"; il programma resta lo stesso del desktop.
- Sul server: solo catalogo libero, comandi da pagina web con account, funzionamento autonomo (rotazione, programmi a orario, annunci), downloader YouTube disattivato.
- Modifica necessaria: oggi è la scheda audio a dettare il ritmo della riproduzione; senza scheda serve un orologio nel codice (esempio Java `ClockedOutput` nello studio).
- Il PC desktop e la radio on air hanno palinsesti distinti.
- Catalogo libero: per ogni brano conservare autore, licenza e prova del permesso. "Creative Commons" da solo non basta.
- Nome: evitare la sigla RSI (richiama la Repubblica Sociale Italiana ed è usata dalla radiotelevisione svizzera).

### Costi indicativi (da verificare)

| Scenario | Licenze musicali | Server |
|---|---|---|
| Voce e musica fuori dai repertori SIAE/SCF | nessuna SIAE/SCF | circa 60–90 €/anno, dominio a parte |
| Prova di un evento o un trimestre con repertorio commerciale | da chiedere a SIAE e SCF | pochi mesi |
| Repertorio commerciale tutto l'anno (tariffa Terzo settore) | circa 1.390 € con IVA | circa 60–90 €/anno |

La tariffa Terzo settore presumibilmente non spetta oggi: Saione Viva non è iscritta al RUNTS.

### Domande in attesa di risposta

1. "Trasmissione forzata da remoto": caricare un audio registrato, parlare in diretta dal telefono o scegliere dei brani? La diretta è di gran lunga la più impegnativa.
2. Account: quante persone, e tutte con gli stessi poteri?
3. Server: a noleggio o PC dell'associazione?

## Changelog

Ricostruito dalla cronologia git e dalle richieste; il dettaglio è in `git log`.

| Data | Modifica |
|---|---|
| 31/10 – 24/12/2026 | Base: riproduzione, libreria, tray, hot key, annunci, jingle, download da YouTube, splash, script di rilascio |
| 25/12/2026 | Controllo generale, correzioni e ottimizzazioni (lavoro su thread separati, avvio, script, supporto Linux, README) |
| 26/12/2026 | Schemi di cartelle configurabili, pulizia titoli, tag automatici dai download |
| 26/12/2026 | Meteo con OpenWeatherMap |
| 26/12/2026 | Voce Piper (sherpa-onnx, voce Paola) |
| 26/12/2026 | Notizie da feed RSS/Atom con argomenti prioritari e stacco sonoro |
| 26/12/2026 | Studio di fattibilità "On Air" (nessuna modifica al codice) |
| 26/12/2026 | Nuovi requisiti: Radio Saione Indipendente, funzionamento autonomo, account remoto, contenuti liberi (solo studio) |

## Risultati ottenuti

- Meteo, voce Piper e notizie: verificati e approvati dall'utente sul PC.
- Voce Piper giudicata qualitativamente superiore a MaryTTS.
- Supporto Linux: ancora da verificare sul campo.
- On Air: fattibile sul codice attuale; prestazioni e ritardo dello stream non ancora misurati.

## Manuale utente

Il manuale completo (tutte le chiavi di configurazione) è in `README.md`.

1. **Avvio:** `start.bat` (Windows) o `sh start.sh` (Linux). Il primo avvio scarica il JRE in `jre/`.
2. **Configurazione:** `radiolocal_config.txt`; `[main] root` è la cartella della musica. Non va messo in git (contiene la chiave meteo).
3. **Comandi:** icona nella system tray, oppure tenendo premuto ESC: frecce (volume, brano), P pausa, I informazioni, W meteo, N notizie, H elenco tasti, Q esci.
4. **Libreria:** dopo aver aggiunto file o cambiato schemi usare "Forza scansione cartella corrente".
5. **Voce:** `speakerType` = `piper`, `marytts` o `espeak`; Piper richiede la voce in `tts/`.
6. **Notizie e meteo:** sezioni `[news]` e `[weather]`.

## Note per sviluppatori

- Build: `mvn clean package`; pacchetto: `release.bat`.
- JavaFX arriva da Maven per l'IDE ed è escluso dal JAR (lo fornisce il JRE Zulu FX).
- Librerie sherpa-onnx e CTUtils in `localDeps`.
- `service/RadioStationService`: ciclo di riproduzione, coda richieste, annunci.
- `player/PlaylistManager`, `player/JavaSoundAudioPlayer`: shuffle e audio.
- `scanner/`: libreria, schemi, titoli.
- `speaker/` e `speaker/announcement/`: voci, meteo, notizie, artista.
- On Air (ipotesi): copia del PCM in `JavaSoundAudioPlayer`, codifica MP3 con ffmpeg, server HTTP del JDK.
