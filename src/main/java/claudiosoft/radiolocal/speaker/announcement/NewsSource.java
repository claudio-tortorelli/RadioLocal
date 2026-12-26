package claudiosoft.radiolocal.speaker.announcement;

import java.util.List;

/**
 * Una fonte di notizie.
 *
 * @param title frase che introduce le notizie di questa fonte
 * @param url feed RSS o Atom, oppure pagina di un sito che ne dichiara uno
 * @param keywords argomenti da leggere per primi, in ordine di importanza
 * @param maxItems quante notizie leggere al massimo ogni volta
 */
public record NewsSource(String title, String url, List<String> keywords, int maxItems) {

    /**
     * @param list valori separati da '|'
     */
    public static List<String> parseList(String list) {
        List<String> result = new java.util.ArrayList<>();
        for (String item : list.split("\\|")) {
            if (!item.isBlank()) {
                result.add(item.trim());
            }
        }
        return result;
    }
}
