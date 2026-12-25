package claudiosoft.radiolocal.speaker;

import claudiosoft.radiolocal.TestSupport;
import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineTts;
import java.io.File;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PiperSpeakerTest {

    @BeforeAll
    static void setUp() throws Exception {
        TestSupport.initLogger();
    }

    @Test
    void synthesizesItalianWhenTheVoiceIsPresent() throws Exception {
        File folder = new File(PiperSpeaker.DEFAULT_MODEL);
        assumeTrue(folder.isDirectory(), "voce non presente");
        OfflineTts tts = PiperSpeaker.createTts(folder, 2);
        GeneratedAudio audio = tts.generate("Buongiorno.", 0, 1.0f);
        assertTrue(audio.getSamples().length > audio.getSampleRate() / 4);
        tts.release();
    }

    @Test
    void reportsAMissingVoice() {
        try {
            PiperSpeaker.createTts(new File("cartella-che-non-esiste"), 1);
            fail("voce inesistente accettata");
        } catch (IOException expected) {
            // corretto
        }
    }
}
