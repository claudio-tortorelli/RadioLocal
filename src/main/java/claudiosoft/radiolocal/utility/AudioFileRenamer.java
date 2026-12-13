package claudiosoft.radiolocal.utility;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Rinomina i file audio usando i metadati disponibili:
 * <Artista> - <Titolo> - <Album>
 *
 * Artista e album sono facoltativi. Se manca il titolo, il file non viene
 * rinominato. Non sovrascrive file già esistenti.
 */
public final class AudioFileRenamer {

    private AudioFileRenamer() {
        // Utility class
    }

    public static void main(String[] args) {

        args = new String[1];
        args[0] = "C:\\canc\\iPod";

        if (args.length != 1) {
            System.err.println("Uso: java AudioFileRenamer <cartella-applicazione>");
            System.exit(2);
        }

        Path root = Path.of(args[0]).toAbsolutePath().normalize();

        if (!Files.isDirectory(root)) {
            System.err.println("La cartella non esiste o non è una directory: " + root);
            System.exit(2);
        }

        try {
            int renamed = renameFiles(root);
            System.out.printf("Scansione completata. File rinominati: %d%n", renamed);
        } catch (IOException e) {
            System.err.println("Errore durante la scansione: " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * Scansiona ricorsivamente la cartella e rinomina i file audio supportati.
     *
     * @return numero di file rinominati
     */
    public static int renameFiles(Path root) throws IOException {
        int[] renamedCount = {0};

        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (isAudioFile(file)) {
                    try {
                        if (renameFile(file)) {
                            renamedCount[0]++;
                        }
                    } catch (Exception e) {
                        System.err.printf("Impossibile elaborare %s: %s%n",
                                file, e.getMessage());
                    }
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                System.err.printf("Impossibile accedere a %s: %s%n", file, exc.getMessage());
                return FileVisitResult.CONTINUE;
            }
        });

        return renamedCount[0];
    }

    private static boolean renameFile(Path file) throws Exception {
        AudioFile audioFile = AudioFileIO.read(file.toFile());
        Tag tag = audioFile.getTag();

        String title = tag == null ? null : readTag(tag, FieldKey.TITLE);
        String artist = tag == null ? null : readTag(tag, FieldKey.ARTIST);
        String album = tag == null ? null : readTag(tag, FieldKey.ALBUM);

        Map<String, String> windowsTags = isWindows()
                ? readWindowsTags(file)
                : Map.of();

        // Windows completa i campi mancanti nei tag audio.
        if (isMissing(title)) {
            title = windowsTags.get("title");
        }
        if (isMissing(artist)) {
            artist = windowsTags.get("artist");
        }
        if (isMissing(album)) {
            album = windowsTags.get("album");
        }

        // Il numero di traccia è l'ultimo fallback per il titolo.
        if (isMissing(title)) {
            title = windowsTags.get("track");
        }

        // Senza titolo né numero di traccia il file resta invariato.
        if (isMissing(title)) {
            return false;
        }

        List<String> parts = new ArrayList<>(3);
        if (!isMissing(artist)) {
            parts.add(artist);
        }
        parts.add(title);
        if (!isMissing(album)) {
            parts.add(album);
        }

        String newBaseName = parts.stream()
                .map(AudioFileRenamer::sanitizeNamePart)
                .filter(part -> !part.isBlank())
                .reduce((left, right) -> left + " - " + right)
                .orElse(null);

        if (newBaseName == null || newBaseName.isBlank()) {
            return false;
        }

        String extension = getExtension(file.getFileName().toString());
        Path target = file.resolveSibling(newBaseName + extension);

        if (target.equals(file)) {
            return false;
        }

        if (Files.exists(target)) {
            System.err.printf("Destinazione già esistente, salto: %s -> %s%n",
                    file.getFileName(), target.getFileName());
            return false;
        }

        try {
            Files.move(file, target);
            System.out.printf("Rinominato: %s -> %s%n",
                    file.getFileName(), target.getFileName());
            return true;
        } catch (FileAlreadyExistsException e) {
            System.err.printf("Destinazione già esistente, salto: %s%n", target);
            return false;
        }
    }

    private static String readTag(Tag tag, FieldKey key) {
        String value = tag.getFirst(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static boolean isAudioFile(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".mp3")
                || name.endsWith(".ogg")
                || name.endsWith(".wav");
    }

    private static String getExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(dot) : "";
    }

    /**
     * Rimuove i caratteri non validi sui filesystem più comuni e gli spazi
     * superflui. I trattini interni ai valori dei tag vengono mantenuti.
     */
    private static String sanitizeNamePart(String value) {
        String sanitized = value
                .replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ")
                .replaceAll("\\s+", " ")
                .trim()
                .replaceAll("[. ]+$", "");

        return sanitized;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "")
                .toLowerCase(Locale.ROOT)
                .contains("win");
    }

    private static boolean isMissing(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Recupera titolo, artista e album tramite le colonne esposte da Windows
     * Shell. I valori sono restituiti codificati in Base64, una proprietà per
     * riga.
     */
    private static Map<String, String> readWindowsTags(Path file) {
        Map<String, String> result = new HashMap<>();

        String script = """
        $ErrorActionPreference = 'Stop'
        $path = $env:AUDIO_FILE
        $shell = New-Object -ComObject Shell.Application
        $dir = Split-Path -LiteralPath $path
        $name = Split-Path -Leaf $path
        $folder = $shell.Namespace($dir)
        if ($null -eq $folder) { exit 0 }
        $item = $folder.ParseName($name)
        if ($null -eq $item) { exit 0 }

        $wanted = @{
          title  = @('Title', 'Titel', 'Titolo')
          track  = @('Track number', 'Track Number', 'Media #',
                     'Numero traccia', 'N. traccia', 'Numero brano',
                     'Traccia')
          artist = @('Contributing artists', 'Artists', 'Interpreti',
                     'Artisti partecipanti', 'Artisti')
          album  = @('Album')
        }

        foreach ($key in @('title', 'track', 'artist', 'album')) {
          $value = ''
          for ($i = 0; $i -lt 400; $i++) {
            $header = $folder.GetDetailsOf($null, $i)
            if ($wanted[$key] -contains $header) {
              $value = $folder.GetDetailsOf($item, $i)
              break
            }
          }
          $bytes = [System.Text.Encoding]::UTF8.GetBytes($value)
          $encoded = [Convert]::ToBase64String($bytes)
          [Console]::Out.WriteLine($key + '=' + $encoded)
        }
        """;

        try {
            String encodedCommand = Base64.getEncoder().encodeToString(
                    script.getBytes(StandardCharsets.UTF_16LE));

            ProcessBuilder builder = new ProcessBuilder(
                    "powershell.exe",
                    "-NoProfile",
                    "-NonInteractive",
                    "-EncodedCommand",
                    encodedCommand);

            builder.environment().put("AUDIO_FILE", file.toAbsolutePath().toString());
            builder.redirectErrorStream(true);

            Process process = builder.start();
            String output;

            try (var reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(
                            process.getInputStream(), StandardCharsets.UTF_8))) {
                output = reader.lines()
                        .reduce("", (a, b) -> a + b + "\n");
            }

            if (process.waitFor() != 0) {
                return result;
            }

            for (String line : output.split("\\R")) {
                int separator = line.indexOf('=');
                if (separator <= 0) {
                    continue;
                }

                String key = line.substring(0, separator).trim();
                String encodedValue = line.substring(separator + 1).trim();

                try {
                    String value = new String(
                            Base64.getDecoder().decode(encodedValue),
                            StandardCharsets.UTF_8).trim();

                    if (!value.isBlank()) {
                        result.put(key, value);
                    }
                } catch (IllegalArgumentException ignored) {
                    // Riga non valida: si ignora il campo.
                }
            }
        } catch (IOException e) {
            System.err.printf("Lettura proprietà Windows fallita per %s: %s%n",
                    file, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.printf("Lettura proprietà Windows interrotta per %s%n", file);
        }

        return result;
    }

}
