package claudiosoft.radiolocal.utility;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AudioTaggerTest {

    @TempDir
    Path folder;

    @Test
    void writesArtistAndTitle() throws Exception {
        Path file = folder.resolve("a.wav");
        AudioFormat format = new AudioFormat(8000, 16, 1, true, false);
        try (AudioInputStream audio = new AudioInputStream(new ByteArrayInputStream(new byte[16000]), format, 8000)) {
            AudioSystem.write(audio, AudioFileFormat.Type.WAVE, file.toFile());
        }
        AudioTagger.write(file.toFile(), "Nek", "Sei solo tu", "Laura Pausini", 2015, null);
        Tag tag = AudioFileIO.read(file.toFile()).getTag();
        assertEquals("Nek feat. Laura Pausini", tag.getFirst(FieldKey.ARTIST));
        assertEquals("Sei solo tu", tag.getFirst(FieldKey.TITLE));
    }

    @Test
    void readsMarkedLinesFromYtDlp() {
        String output = "[info] x\nRL_FILE=C:\\a b\\c.mp3\r\nRL_ARTIST=NA\n";
        assertEquals("C:\\a b\\c.mp3", YtDlpOutput.value(output, "FILE"));
        assertEquals(null, YtDlpOutput.value(output, "ARTIST"));
    }
}
