package claudiosoft.radiolocal.scanner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Uno schema di percorso, per esempio
 * {@code {lettera}/{artista}/{album}/{titolo}}. Ogni parte corrisponde a una
 * cartella, l'ultima al nome del file senza estensione. Il testo fuori dalle
 * graffe deve comparire così com'è.
 */
public final class PathSchema {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}]*)\\}");

    private final String text;
    private final List<Pattern> patterns = new ArrayList<>();
    private final List<List<String>> names = new ArrayList<>();

    private PathSchema(String text) {
        this.text = text;
    }

    /**
     * @throws IllegalArgumentException se lo schema non è valido
     */
    public static PathSchema parse(String text) {
        PathSchema schema = new PathSchema(text.trim());
        for (String part : schema.text.split("/")) {
            schema.addPart(part);
        }
        if (schema.patterns.isEmpty() || !schema.names.get(schema.names.size() - 1).contains("titolo")) {
            throw new IllegalArgumentException("l'ultima parte deve contenere {titolo}: " + text);
        }
        return schema;
    }

    private void addPart(String part) {
        if (part.isEmpty()) {
            throw new IllegalArgumentException("parte vuota nello schema: " + text);
        }
        StringBuilder regex = new StringBuilder();
        List<String> found = new ArrayList<>();
        Matcher m = PLACEHOLDER.matcher(part);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) {
                regex.append(Pattern.quote(part.substring(last, m.start())));
            }
            String name = m.group(1).toLowerCase(Locale.ROOT);
            found.add(name);
            regex.append('(').append(expressionFor(name)).append(')');
            last = m.end();
        }
        if (last < part.length()) {
            regex.append(Pattern.quote(part.substring(last)));
        }
        patterns.add(Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
        names.add(found);
    }

    private String expressionFor(String name) {
        return switch (name) {
            case "anno" ->
                "(?:19|20)\\d{2}";
            case "lettera" ->
                "0-9|\\p{L}-\\p{L}|.";
            case "traccia" ->
                "\\d{1,3}";
            case "artista", "album", "titolo", "ignora" ->
                ".+?";
            default ->
                throw new IllegalArgumentException("campo sconosciuto {" + name + "} in " + text);
        };
    }

    /**
     * @param parts cartelle e nome file (senza estensione)
     * @return i campi estratti, oppure null se lo schema non corrisponde
     */
    public Map<String, String> match(List<String> parts) {
        if (parts.size() != patterns.size()) {
            return null;
        }
        Map<String, String> fields = new HashMap<>();
        for (int i = 0; i < parts.size(); i++) {
            Matcher m = patterns.get(i).matcher(parts.get(i));
            if (!m.matches()) {
                return null;
            }
            for (int g = 0; g < names.get(i).size(); g++) {
                fields.put(names.get(i).get(g), m.group(g + 1));
            }
        }
        return fields;
    }

    @Override
    public String toString() {
        return text;
    }
}
