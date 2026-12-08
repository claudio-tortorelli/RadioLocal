# 📡 RadioLocal: Descrizione Generale

**RadioLocal** è un'applicazione desktop a scopo "sistema-tray" (tray icon), progettata per funzionare in background. Non richiede una finestra visibile sullo schermo durante l'uso; invece, interagisce tramite un'icona situata nella barra del sistema (solitamente vicino all'orologio).

L'applicazione funge da centro di riproduzione per la tua musica e fornisce servizi aggiuntivi come le notizie meteorologiche e informazioni sulla band attraverso sintesi vocale (TTS). È strutturata in modo modulare, con un'architettura orientata a dipendenze che gestisce la libreria audio, gli annunci e i controlli globali tramite HotKey.

### Caratteristiche Principali
1.  **Riproduzione Audio:** Legge file musicali da una cartella specifica (configurabile). Supporta il player di Java Sound.
2.  **Sistema Tray Icon:** Gestione completamente visuale tramite un menu contestuale cliccando sull'icona nella barra delle applicazioni.
3.  **Servizi di Annunci (TTS):** È possibile configurare l'app per parlare automaticamente:
    *   Meteo (OpenWeatherMap).
    *   Info Artisti.
    *   Notizie (API News).
    *   Supporto motore TTS: eSpeak o MaryTTS (selezionabile in configurazione).
4.  **Controlli:** Volume (+/-), Next/Previous, Pause/Play.
5.  **Accessibilità & Privacy:** Usa HotKey globali per il controllo rapido ed è progettata per non consumare risorse inutilmente se disabilitato.

---

# 🖥️ Istruzioni per l'Utente Finale

## 1. Avvio dell'applicazione
1.  Assicurati di aver installato Java (JRE/JDK) e i librerie dipendenzie necessarie nell'ambiente in cui hai compilato il programma.
2.  Avvia il sistema eseguendo `RadioLocal` dal file principale o dalla cartella dei progetti.
3.  L'applicazione avvierà automaticamente il processo di scansione della libreria e creerà un file di configurazione default (se non esiste) nella cartella di installazione.

## 2. Utilizzo in background
Non vedrai finestre a schermo durante l'uso standard. RadioLocal si attiva come **Sistema Tray** (l'icona che compare vicino all'orologio del PC). Per controllare la radio, devi:
*   Trovare l'icona `RadioLocal` nella barra delle applicazioni (spesso nascosta in un angolo se non la vedi subito, clicca sulla freccetta per espanderla).

## 3. Gestione dei controlli principali
Clicca con il tasto destro o su di essa per aprire il **Menu Contestuale**. Le voci disponibili sono:

*   **Volume + / Volume -:** Aumentano e diminuiscono il volume dell'audio in tempo reale.
*   **Brano Successivo / Brano Precedente:** Avanza o indietreggia nel brano corrente.
*   **Pausa / Riprendi:** Sospende la riproduzione.
*   **Seleziona cartella:** Ti permette di navigare e impostare il percorso della nuova cartella dove si trovano i file da riprodurre.
*   **Informazioni sul brano:** Mostra dettagli sul brano corrente (es. titolo, artista).
*   **Configurazione:** Apre il file di configurazione (`RadioLocal_config.txt`) direttamente nel tuo editor per modificare le impostazioni avanzate senza usare un programma esterno.
*   **Esci:** Chiude definitivamente l'applicazione (o interrompe il thread principale).

## 4. Attivazione delle funzioni "Voice Assistant"
Per sentire voci invece di messaggi a schermo, dovrai abilitare la sintesi vocale e configurarla:

1.  Vai nel menu **"Configurazione"** della barra di sistema.
2.  Apri il file `.txt` che si apre o apri manualmente il file `RadioLocal_config.txt`.
3.  Cerca le sezioni pertinenti (ad esempio `[marytts]` o `[espeak]`).
4.  Imposta:
    *   **Voice:** Scegliere la voce desiderata per gli annunci.
    *   **Enable TTS:** Assicurati che il pulsante sia attivo nella sezione principale (`enableSpeaker = true`).
    *   **Weather:** Inserire le chiavi API se vuoi ricevere aggiornamenti meteo via voce.

## 5. Utilizzo dei HotKey (Tasti Globali)
Il codice `setupHotKeys()` indica che è possibile configurare scorciatoie da tastiera per il controllo rapido della radio. Dopo aver compilato e avviato il programma:
*   Consulta le impostazioni nella sezione `[main]` del file di configurazione.
*   Cerca l'opzione `enableHotKeys = true`.
*   Se attive, utilizza i tasti assegnati (di default spesso associati a scorciatoie comuni) per controllare volume o brano senza usare il mouse.

---

### ✅ Checklist Utente
- [ ] **Libreria:** Assicurarsi che la cartella "root" contenga i file `.mp3` o simili da riprodurre.
- [ ] **TTS:** Se si usa, assicurarsi di avere i driver di eSpeak/Mary installati se non già presenti nel PATH.
- [ ] **Server Web:** Per le funzionalità API (Meteo/News), assicurarsi di possedere una valida Chiave API (API Key) inserita nella configurazione.

L'applicazione funziona in background finché l'utente non la chiude o disattiva i servizi tramite le voci del menu.