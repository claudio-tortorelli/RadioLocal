package claudiosoft.radiolocal.jingle;

import claudiosoft.commons.BasicLogger;
import claudiosoft.commons.CTException;
import claudiosoft.commons.Config;
import claudiosoft.radiolocal.RadioLocal;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 *
 * @author claudio.tortorelli
 */
public class JingleEngine {

    private static final BasicLogger LOG = RadioLocal.logger;

    private int trackCount;
    private int jingleCount;
    private int frequency;
    private boolean random;
    private boolean enabled;

    private List<File> jingleTracks;

    public JingleEngine(Config config) throws CTException, IOException {
        enabled = config.get("jingle", "enabled", "false").equalsIgnoreCase("true");
        trackCount = 0;
        jingleCount = 0;
        frequency = config.getInt("jingle", "frequency", "1");
        random = config.get("jingle", "random", "true").equalsIgnoreCase("true");
        jingleTracks = new ArrayList<>();

        String jFolder = config.get("jingle", "folder", "./jingle");
        File folder = new File(jFolder);
        if (folder.isDirectory()) {
            claudiosoft.utils.BasicUtils.listFilesForFolder(folder, jingleTracks);
        }
        if (jingleTracks.isEmpty()) {
            LOG.info("Nessun jingle trovato nella cartella %s".formatted(jFolder));
            enabled = false;
        } else {
            LOG.info("Caricati %d jingle nella cartella %s".formatted(jingleTracks.size(), jFolder));
        }
    }
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public String getJingle() throws IOException {
        if (!isEnabled()) {
            return "";
        }
        trackCount++;

        String selectedJingle = "";
        if (trackCount % frequency == 0) {
            int maxJingle = jingleTracks.size();
            if (random) {
                selectedJingle = jingleTracks.get(new Random().nextInt(maxJingle)).getCanonicalPath();
            } else {
                selectedJingle = jingleTracks.get(jingleCount).getCanonicalPath();
                jingleCount++;
                if (jingleCount >= maxJingle) {
                    jingleCount = 0;
                }
            }
            trackCount = 0;
        }
        if (LOG.isDebug() && !selectedJingle.isEmpty()) {
            LOG.debug("riproduco il jingle %s".formatted(selectedJingle));
        }

        return selectedJingle;
    }

}
