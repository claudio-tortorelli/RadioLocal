package claudiosoft.radiolocal.scanner;

import claudiosoft.commons.BasicLogger;
import claudiosoft.radiolocal.RadioLocal;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sceglie lo schema da applicare a un file. Prima valgono i file
 * {@value #SCHEMA_FILE} presenti nelle cartelle (dalla più vicina al file fino
 * alla root), poi gli schemi generali. In ogni elenco vince il primo che
 * corrisponde.
 */
public final class SchemaResolver {

    public static final String SCHEMA_FILE = "radiolocal_schema.txt";

    public static final String DEFAULT_SCHEMAS = "Downloads/{titolo}"
            + " | {anno}/{artista}/{titolo}"
            + " | {lettera}/{artista}/{album}/{titolo}"
            + " | {lettera}/{artista}/{titolo}"
            + " | {anno}/{titolo}"
            + " | {artista}/{album}/{titolo}"
            + " | {artista}/{titolo}"
            + " | {titolo}";

    private static final BasicLogger LOG = RadioLocal.logger;

    private final Path root;
    private final List<PathSchema> general;
    private final Map<Path, List<PathSchema>> local = new HashMap<>();

    public SchemaResolver(Path root, List<PathSchema> general) {
        this.root = root;
        this.general = general;
    }

    /**
     * @param list schemi separati da '|', in ordine di importanza decrescente
     */
    public static List<PathSchema> parseList(String list) {
        List<PathSchema> schemas = new ArrayList<>();
        for (String item : list.split("\\|")) {
            addSchema(schemas, item);
        }
        return schemas;
    }

    private static void addSchema(List<PathSchema> schemas, String line) {
        String text = line.trim();
        if (text.isEmpty() || text.startsWith("#")) {
            return;
        }
        try {
            schemas.add(PathSchema.parse(text));
        } catch (IllegalArgumentException ex) {
            LOG.warn("Schema ignorato: " + ex.getMessage());
        }
    }

    /**
     * @return i campi ricavati dal percorso; mappa vuota se nessuno schema
     * corrisponde
     */
    public Map<String, String> resolve(Path file) {
        Path dir = file.getParent();
        while (dir != null && dir.startsWith(root)) {
            Map<String, String> fields = apply(localSchemas(dir), dir, file);
            if (fields != null) {
                return fields;
            }
            dir = dir.getParent();
        }
        Map<String, String> fields = apply(general, root, file);
        return fields == null ? new HashMap<>() : fields;
    }

    private Map<String, String> apply(List<PathSchema> schemas, Path base, Path file) {
        if (schemas.isEmpty()) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        for (Path part : base.relativize(file)) {
            parts.add(part.toString());
        }
        String name = parts.get(parts.size() - 1);
        int dot = name.lastIndexOf('.');
        parts.set(parts.size() - 1, dot > 0 ? name.substring(0, dot) : name);

        for (PathSchema schema : schemas) {
            Map<String, String> fields = schema.match(parts);
            if (fields != null) {
                return fields;
            }
        }
        return null;
    }

    private List<PathSchema> localSchemas(Path dir) {
        List<PathSchema> schemas = local.get(dir);
        if (schemas != null) {
            return schemas;
        }
        schemas = new ArrayList<>();
        Path file = dir.resolve(SCHEMA_FILE);
        if (Files.isRegularFile(file)) {
            try {
                // new String() tollera anche file salvati non in UTF-8
                String content = new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\uFEFF", "");
                for (String line : content.split("\\R")) {
                    addSchema(schemas, line);
                }
                LOG.info("Caricati %d schemi da %s".formatted(schemas.size(), file));
            } catch (IOException ex) {
                LOG.error("Impossibile leggere " + file, ex);
            }
        }
        local.put(dir, schemas);
        return schemas;
    }
}
