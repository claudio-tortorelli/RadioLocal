package claudiosoft.radiolocal.scanner;

/**
 * Risultato dell'analisi di un nome file o di un titolo. artist, featuring e
 * year possono essere null se non ricavabili.
 */
public record TrackName(String artist, String title, String featuring, Integer year) {
}
