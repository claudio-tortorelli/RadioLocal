package claudiosoft.radiolocal.scanner;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ripulisce nomi file e titoli (tipicamente scaricati da YouTube) e separa
 * artista, titolo, ospiti e anno. Nel dubbio il testo viene conservato.
 */
public final class TitleAnalyzer {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern EXTENSION = Pattern.compile("\\.(wmv|avi|mp4|mp3|mpg|mpeg|flv|webm|m4a)$", FLAGS);
    private static final Pattern PREFIX = Pattern.compile("^(\\d{4} HITS ARCHIVE\\s*[:_]|45 giri\\s*[-–—])\\s*", FLAGS);
    // numero di traccia: "01 ", "01 - ", "1. ", "12) " (non "883 - " né "7 Years")
    private static final Pattern TRACK_NUMBER = Pattern.compile("^(0\\d\\s*[.)\\-]?|\\d{1,2}[.)])\\s+");
    private static final Pattern BRACKETS = Pattern.compile("\\(([^()\\[\\]]*)\\)|\\[([^()\\[\\]]*)\\]");
    private static final Pattern BRACKET_NOISE = Pattern.compile(
            "\\b(official|oficial|ufficiale|video|videoclip|audio|lyrics?|testo|visual|visuali[sz]er|hd|hq|4k|officiel|prod|full album|mono 45|45 single)\\b|#\\s?\\d", FLAGS);
    private static final Pattern PHRASE_NOISE = Pattern.compile(
            "\\b(official\\s+(music\\s+|lyric\\s+)?(video|audio|visuali[sz]er)(\\s*clip)?"
            + "|(official\\s+)?(music|lyric)\\s+video|video\\s*clip(\\s+(ufficiale|officiel|official))?"
            + "|video\\s+(ufficiale|oficial)|original\\s+video|clip\\s+officiel)\\b", FLAGS);
    private static final Pattern QUALITY = Pattern.compile("\\b(HD|HQ|4K)\\b");
    private static final Pattern NOISE_SEGMENT = Pattern.compile(
            "^(official|ufficiale|audio|video|testo|lyrics?|toppop|prod\\b.*)$", FLAGS);
    private static final Pattern SEPARATOR = Pattern.compile("\\s+[-–—]+\\s+|\\s+[|•]\\s*|\\s*[|•]\\s+|\\s+~\\s+");
    private static final Pattern WEAK_SEPARATOR = Pattern.compile("\\.{3,}|\\s{2,}");
    private static final Pattern FEATURING = Pattern.compile("(^|\\s+)(feat\\.?|ft\\.|ft|featuring|unc\\.)\\s+(.+)$", FLAGS);
    private static final Pattern YEAR = Pattern.compile("(19|20)\\d{2}");
    private static final Pattern COLLABORATION = Pattern.compile("\\s*(&|,|\\s+x\\s+|\\s+e\\s+|\\s+and\\s+|\\s+con\\s+)\\s*", FLAGS);

    // parole che uniscono più nomi di artisti
    private static final List<String> CONNECTORS = List.of("e", "and", "x", "con", "the", "i", "le", "gli");
    // "ufficiale" in coda e codici numerici lasciati da chi ha caricato il video
    private static final Pattern TRAILING_NOISE = Pattern.compile("(\\s+(official|ufficiale|lyrics)|\\s+\\d{6,})\\s*$", FLAGS);
    private static final Pattern COLON_PREFIX = Pattern.compile("^([^:]{1,60}):\\s+");

    private TitleAnalyzer() {
    }

    /**
     * @param raw nome file senza estensione, oppure titolo preso dai tag
     * @param artistHint artista già noto (cartella o tag), può essere null
     * @param folderYear anno indicato dallo schema delle cartelle, può essere null
     */
    public static TrackName analyze(String raw, String artistHint, Integer folderYear) {
        List<String> guests = new ArrayList<>();
        Integer year = folderYear;

        String artist = null;
        if (artistHint != null && !artistHint.isBlank()) {
            artist = normalize(artistHint).replaceAll("\\s*\\[.*$", "");
            artist = tidy(extractGuest(artist, guests));
            if (artist.isEmpty()) {
                artist = null;
            }
        }

        String text = normalize(raw);
        if (text.indexOf(' ') < 0) {
            text = text.replace('_', ' ');
        }
        text = EXTENSION.matcher(text).replaceFirst("");
        text = PREFIX.matcher(text).replaceFirst("");
        text = TRACK_NUMBER.matcher(text).replaceFirst("");

        // parentesi: rumore, anno e ospiti vengono tolti, il resto resta
        Matcher brackets = BRACKETS.matcher(text);
        StringBuilder kept = new StringBuilder();
        while (brackets.find()) {
            String inside = (brackets.group(1) != null ? brackets.group(1) : brackets.group(2)).trim();
            String replacement = brackets.group();
            Matcher feat = FEATURING.matcher(inside);
            if (YEAR.matcher(inside).matches()) {
                if (year == null) {
                    year = Integer.valueOf(inside);
                }
                replacement = " ";
            } else if (feat.lookingAt()) {
                guests.add(feat.group(3));
                replacement = " ";
            } else if (inside.isEmpty() || BRACKET_NOISE.matcher(inside).find() || isCredit(inside, artist)) {
                replacement = " ";
            }
            brackets.appendReplacement(kept, Matcher.quoteReplacement(replacement));
        }
        brackets.appendTail(kept);
        text = kept.toString();

        text = PHRASE_NOISE.matcher(text).replaceAll(" ");
        text = QUALITY.matcher(text).replaceAll(" ").trim();
        text = TRAILING_NOISE.matcher(text).replaceFirst("");

        Matcher colon = COLON_PREFIX.matcher(text);
        if (artist != null && colon.find() && mentions(colon.group(1), artist)) {
            text = colon.group(1) + " - " + text.substring(colon.end());
        }

        if (folderYear != null) {
            String y = folderYear.toString();
            if (text.startsWith(y + " ") && SEPARATOR.matcher(text).find()) {
                text = text.substring(y.length()).trim();
            }
            if (text.endsWith(" " + y)) {
                text = tidy(text.substring(0, text.length() - y.length()));
            }
        }

        List<String> segments = split(text, SEPARATOR, guests);
        if (segments.size() == 1 && artist != null) {
            // separatori deboli: valgono solo se isolano esattamente l'artista
            List<String> weak = split(segments.get(0), WEAK_SEPARATOR, guests);
            for (String part : weak) {
                if (fold(part).equals(fold(artist))) {
                    segments = weak;
                    break;
                }
            }
        }

        String title;
        if (segments.isEmpty()) {
            title = tidy(text);
        } else if (segments.size() == 1) {
            title = segments.get(0);
        } else if (artist == null) {
            artist = segments.get(0);
            title = segments.get(1);
        } else {
            // il nome del file può elencare anche gli ospiti già noti dalla cartella
            String known = guests.isEmpty() ? artist : artist + " & " + String.join(" & ", guests);
            title = pickTitle(segments, artist, known);
        }

        title = tidy(title.replaceAll("\\s{2,}", " "));
        title = fixUpperCase(title);
        if (title.isEmpty()) {
            title = tidy(normalize(raw));
        }
        String featuring = guests.isEmpty() ? null : String.join(", ", guests);
        return new TrackName(artist, title, featuring, year);
    }

    /**
     * Chiave di confronto: senza accenti, maiuscole, articoli e punteggiatura.
     */
    static String fold(String value) {
        return String.join("", words(value));
    }

    private static List<String> words(String value) {
        String s = Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        List<String> result = new ArrayList<>();
        for (String word : s.split("[^\\p{L}\\p{N}]+")) {
            if (!word.isEmpty()) {
                result.add(word);
            }
        }
        if (result.size() > 1 && (result.get(0).equals("i") || result.get(0).equals("gli")
                || result.get(0).equals("le") || result.get(0).equals("the"))) {
            result.remove(0);
        }
        return result;
    }

    private static String pickTitle(List<String> segments, String artist, String known) {
        int artistIndex = -1;
        for (int i = 0; i < segments.size() && artistIndex < 0; i++) {
            if (fold(segments.get(i)).equals(fold(artist))) {
                artistIndex = i;
            }
        }
        List<Integer> matches = new ArrayList<>();
        if (artistIndex >= 0) {
            matches.add(artistIndex);
        } else {
            for (int i = 0; i < segments.size(); i++) {
                if (mentions(segments.get(i), known) || startsList(segments.get(i), artist)) {
                    matches.add(i);
                }
            }
        }
        if (matches.isEmpty() || matches.size() == segments.size()) {
            return String.join(" - ", segments);
        }
        int first = matches.get(0);
        if (first == segments.size() - 1) {
            return segments.get(first - 1);
        }
        for (int i = first + 1; i < segments.size(); i++) {
            if (!matches.contains(i)) {
                return segments.get(i);
            }
        }
        for (int i = 0; i < segments.size(); i++) {
            if (!matches.contains(i)) {
                return segments.get(i);
            }
        }
        return String.join(" - ", segments);
    }

    /**
     * Vero se il segmento è un modo di scrivere l'artista: una parte dei suoi
     * nomi, oppure uno dei collaboratori con al più due parole in più.
     */
    private static boolean mentions(String segment, String artist) {
        List<String> segmentWords = significant(words(segment));
        if (segmentWords.isEmpty()) {
            return false;
        }
        if (String.join("", segmentWords).length() >= 3 && containsAll(significant(words(artist)), segmentWords)) {
            return true;
        }
        for (String name : COLLABORATION.split(artist)) {
            List<String> nameWords = significant(words(name));
            if (!nameWords.isEmpty() && String.join("", nameWords).length() >= 2
                    && containsAll(segmentWords, nameWords)
                    && segmentWords.size() <= nameWords.size() + 2) {
                return true;
            }
        }
        return false;
    }

    /**
     * Vero per un elenco di nomi che inizia con l'artista, come
     * "Eurythmics, Annie Lennox, Dave Stewart".
     */
    private static boolean startsList(String segment, String artist) {
        int comma = segment.indexOf(',');
        return comma > 0 && fold(segment.substring(0, comma)).equals(fold(artist));
    }

    private static List<String> significant(List<String> words) {
        List<String> result = new ArrayList<>(words);
        result.removeAll(CONNECTORS);
        return result;
    }

    private static boolean containsAll(List<String> words, List<String> searched) {
        for (String word : searched) {
            boolean found = false;
            for (int i = 0; i < words.size() && !found; i++) {
                found = similar(words.get(i), word);
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    /**
     * Uguali, o con un solo refuso se abbastanza lunghe.
     */
    private static boolean similar(String a, String b) {
        if (a.equals(b)) {
            return true;
        }
        if (a.length() < 6 || b.length() < 6 || Math.abs(a.length() - b.length()) > 1) {
            return false;
        }
        int start = 0;
        while (start < a.length() && start < b.length() && a.charAt(start) == b.charAt(start)) {
            start++;
        }
        int endA = a.length();
        int endB = b.length();
        while (endA > start && endB > start && a.charAt(endA - 1) == b.charAt(endB - 1)) {
            endA--;
            endB--;
        }
        return endA - start <= 1 && endB - start <= 1;
    }

    /**
     * Parentesi del tipo "(Claudio Villa - Cetra 1958)": crediti, non titolo.
     */
    private static boolean isCredit(String inside, String artist) {
        return artist != null && YEAR.matcher(inside).find()
                && containsAll(words(inside), significant(words(artist)));
    }

    private static List<String> split(String text, Pattern separator, List<String> guests) {
        List<String> segments = new ArrayList<>();
        for (String part : separator.split(text)) {
            String segment = tidy(extractGuest(tidy(part), guests));
            if (!segment.isEmpty() && !NOISE_SEGMENT.matcher(segment).matches()) {
                segments.add(segment);
            }
        }
        return segments;
    }

    private static String extractGuest(String text, List<String> guests) {
        Matcher feat = FEATURING.matcher(text);
        if (!feat.find()) {
            return text;
        }
        String guest = tidy(feat.group(3));
        if (!guest.isEmpty() && !containsFolded(guests, guest)) {
            guests.add(guest);
        }
        return text.substring(0, feat.start());
    }

    private static boolean containsFolded(List<String> values, String value) {
        for (String existing : values) {
            if (fold(existing).equals(fold(value))) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String value) {
        // NFKC riporta a forma normale i caratteri "a tutta larghezza" (： ｜ ＂)
        // yt-dlp sostituisce "/" nei nomi file con un carattere simile
        return Normalizer.normalize(value, Normalizer.Form.NFKC).replace('\u29F8', '/').trim();
    }

    /**
     * Toglie separatori, virgolette e parentesi spaiate ai bordi.
     */
    static String tidy(String value) {
        String s = value.trim();
        s = s.replaceAll("^[\\s\\-–—_|,;:~•·.]+", "").replaceAll("[\\s\\-–—_|,;:~•·]+$", "");
        if (s.length() > 1 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1).trim();
        }
        if (s.indexOf('(') < 0) {
            s = s.replace(")", "");
        }
        if (s.indexOf(')') < 0) {
            s = s.replace("(", "");
        }
        if (s.indexOf('[') < 0) {
            s = s.replace("]", "");
        }
        if (s.indexOf(']') < 0) {
            s = s.replace("[", "");
        }
        return s.trim();
    }

    private static String fixUpperCase(String title) {
        boolean shouting = title.indexOf(' ') > 0 || title.length() > 3;
        for (int i = 0; i < title.length() && shouting; i++) {
            shouting = !Character.isLowerCase(title.charAt(i));
        }
        if (!shouting || title.indexOf('.') >= 0 || !title.matches(".*\\p{Lu}{2}.*")) {
            return title;
        }
        String lower = title.toLowerCase(Locale.ITALIAN);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
