package claudiosoft.radiolocal.utility;

import java.io.File;
import java.io.IOException;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import org.jaudiotagger.tag.TagOptionSingleton;
import org.jaudiotagger.tag.reference.ID3V2Version;

/**
 * Scrive i tag principali in un file audio. I valori null o vuoti vengono
 * ignorati.
 */
public final class AudioTagger {

    private AudioTagger() {
    }

    public static void write(File file, String artist, String title, String featuring, Integer year, String url)
            throws IOException {
        // ID3 2.3 è la versione che Esplora file di Windows sa leggere
        TagOptionSingleton.getInstance().setID3V2Version(ID3V2Version.ID3_V23);
        try {
            AudioFile audio = AudioFileIO.read(file);
            Tag tag = audio.getTagOrCreateAndSetDefault();
            String fullArtist = artist;
            if (artist != null && !artist.isBlank() && featuring != null && !featuring.isBlank()) {
                fullArtist = artist + " feat. " + featuring;
            }
            set(tag, FieldKey.ARTIST, fullArtist);
            set(tag, FieldKey.TITLE, title);
            set(tag, FieldKey.YEAR, year == null ? null : year.toString());
            set(tag, FieldKey.COMMENT, url);
            audio.commit();
        } catch (Exception ex) {
            // jaudiotagger dichiara molte eccezioni controllate diverse
            throw new IOException("impossibile scrivere i tag in " + file, ex);
        }
    }

    private static void set(Tag tag, FieldKey key, String value) throws Exception {
        if (value != null && !value.isBlank()) {
            tag.setField(key, value);
        }
    }
}
