package claudiosoft.radiolocal.scanner;

import claudiosoft.radiolocal.TestSupport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.fail;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PathSchemaTest {

    @TempDir
    Path root;

    @BeforeAll
    static void setUp() throws Exception {
        TestSupport.initLogger();
    }

    private Map<String, String> resolve(String path) {
        SchemaResolver resolver = new SchemaResolver(root, SchemaResolver.parseList(SchemaResolver.DEFAULT_SCHEMAS));
        return resolver.resolve(root.resolve(path));
    }

    @Test
    void defaultsCoverBothLibraryLayouts() {
        assertEquals("1958", resolve("1958/Paul Anka/Diana.mp3").get("anno"));
        assertEquals("Paul Anka", resolve("1958/Paul Anka/Diana.mp3").get("artista"));
        assertEquals("Queen", resolve("Q/Queen/Innuendo/Bijou.mp3").get("artista"));
        assertEquals("Innuendo", resolve("Q/Queen/Innuendo/Bijou.mp3").get("album"));
        assertNull(resolve("Q/Queen/Bijou.mp3").get("album"));
        assertNull(resolve("1964/America.mp3").get("artista"));
        assertNull(resolve("Downloads/x.mp3").get("artista"));
    }

    @Test
    void schemaFileAppliesFromItsFolderDown() throws Exception {
        Files.createDirectories(root.resolve("Compilation"));
        Files.writeString(root.resolve("Compilation").resolve(SchemaResolver.SCHEMA_FILE),
                "# commento\n{album}/{traccia} - {artista} - {titolo}\n");
        Map<String, String> fields = resolve("Compilation/Estate/03 - Alfa - Vai.mp3");
        assertEquals("Estate", fields.get("album"));
        assertEquals("Alfa", fields.get("artista"));
        assertEquals("Vai", fields.get("titolo"));
    }

    @Test
    void invalidSchemasAreRejected() {
        try {
            PathSchema.parse("{artista}/{boh}");
            fail("schema accettato");
        } catch (IllegalArgumentException expected) {
            // corretto
        }
        assertEquals(1, SchemaResolver.parseList("{artista} | {titolo}").size());
        List<PathSchema> none = SchemaResolver.parseList("");
        assertEquals(0, none.size());
    }
}
