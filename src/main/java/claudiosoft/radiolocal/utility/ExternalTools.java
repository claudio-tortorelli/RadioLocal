package claudiosoft.radiolocal.utility;

import java.io.File;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Individua gli eseguibili esterni (yt-dlp, ffmpeg) in base al sistema
 * operativo. Su Windows si usano quelli in ./res; altrove, se non sono in ./res,
 * vengono cercati nel PATH.
 */
public final class ExternalTools {

    private static final boolean WINDOWS = System.getProperty("os.name", "")
            .toLowerCase(Locale.ROOT)
            .startsWith("windows");

    private ExternalTools() {
    }

    public static boolean isWindows() {
        return WINDOWS;
    }

    public static File ytDlp() {
        return find("./res", "yt-dlp");
    }

    public static File ffmpeg() {
        return find("./res/ffmpeg/bin", "ffmpeg");
    }

    /**
     * @return l'eseguibile trovato, oppure il percorso atteso (inesistente)
     */
    static File find(String folder, String name) {
        File bundled = new File(folder, WINDOWS ? name + ".exe" : name);
        if (bundled.isFile() || WINDOWS) {
            return bundled;
        }
        String path = System.getenv("PATH");
        if (path != null) {
            for (String dir : path.split(Pattern.quote(File.pathSeparator))) {
                File candidate = new File(dir, name);
                if (candidate.isFile() && candidate.canExecute()) {
                    return candidate;
                }
            }
        }
        return bundled;
    }
}
