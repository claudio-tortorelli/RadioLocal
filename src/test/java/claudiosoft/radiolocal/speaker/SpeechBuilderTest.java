package claudiosoft.radiolocal.speaker;

import claudiosoft.radiolocal.model.Track;
import java.io.File;
import static org.junit.jupiter.api.Assertions.assertFalse;
import org.junit.jupiter.api.Test;

class SpeechBuilderTest {

    @Test
    void unknownTrackAlwaysGetsASentence() {
        Track track = new Track(new File("x.wav"), "x", "y", "z", 0);
        track.setUnknown(true);
        for (int i = 0; i < 1000; i++) {
            assertFalse(SpeechBuilder.fromTrack(track).isEmpty());
        }
    }
}
