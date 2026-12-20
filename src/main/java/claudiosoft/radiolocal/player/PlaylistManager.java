package claudiosoft.radiolocal.player;

import claudiosoft.commons.BasicLogger;
import claudiosoft.radiolocal.RadioLocal;
import claudiosoft.radiolocal.model.Track;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Coda di brani in shuffle continuo.
 */
public class PlaylistManager {

    private static final BasicLogger LOG = RadioLocal.logger;

    private final List<Track> source;
    private List<Track> shuffled;
    private int index = -1;      // -1 → nessun brano ancora
    private Track lastTrack;

    public PlaylistManager(List<Track> source) {
        this.source = List.copyOf(source);
        reshuffle();
    }

    private void reshuffle() {
        shuffled = new ArrayList<>(source);
        Collections.shuffle(shuffled, RandomGenerator.getDefault());

        // Evita una ripetizione immediata al confine tra due cicli.
        if (shuffled.size() > 1
                && lastTrack != null
                && shuffled.get(0).equals(lastTrack)) {
            Collections.swap(shuffled, 0, 1);
        }

        index = -1;
        LOG.info("Playlist reshuffled (%d tracks)".formatted(shuffled.size()));
    }

    public synchronized Track next() {
        if (shuffled.isEmpty()) {
            return null;
        }

        if (index + 1 >= shuffled.size()) {
            reshuffle();
        }

        index++;
        lastTrack = shuffled.get(index);
        return lastTrack;
    }

    public synchronized Track previous() {
        if (shuffled.isEmpty()) {
            return null;
        }

        if (index <= 0) {
            reshuffle();
            index = shuffled.size() - 1;
        } else {
            index--;
        }

        lastTrack = shuffled.get(index);
        return lastTrack;
    }

    public synchronized Track current() {
        if (index < 0) {
            return null;
        }
        return shuffled.get(index);
    }
}
