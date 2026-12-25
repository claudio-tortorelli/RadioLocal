package claudiosoft.radiolocal.utility;

import java.util.ArrayList;
import java.util.List;

/**
 * Informazioni che yt-dlp stampa a fine download, su righe riconoscibili.
 */
final class YtDlpOutput {

    private static final String PREFIX = "RL_";

    private YtDlpOutput() {
    }

    /**
     * Argomenti da aggiungere al comando yt-dlp.
     */
    static List<String> arguments() {
        List<String> args = new ArrayList<>();
        args.add("--encoding");
        args.add("utf-8");
        args.add("--no-quiet");
        for (String[] field : new String[][]{{"FILE", "filepath"}, {"TITLE", "title"}, {"TRACK", "track"},
        {"ARTIST", "artist"}, {"UPLOADER", "uploader"}}) {
            args.add("--print");
            args.add("after_move:" + PREFIX + field[0] + "=%(" + field[1] + ")s");
        }
        return args;
    }

    /**
     * @return il valore del campo, oppure null se assente ("NA")
     */
    static String value(String output, String field) {
        String start = PREFIX + field + "=";
        for (String line : output.split("\\R")) {
            if (line.startsWith(start)) {
                String value = line.substring(start.length()).trim();
                return value.isEmpty() || value.equals("NA") ? null : value;
            }
        }
        return null;
    }
}
