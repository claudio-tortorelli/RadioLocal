package claudiosoft.radiolocal.model;

import java.io.File;
import java.util.Objects;

public final class Track {

    private final File file;
    private final String title;
    private final String artist;
    private final String album;
    private final int durationSec;   // opzionale, 0 se ignoto
    private boolean isUnknown = false;
    private String featuring;        // artisti ospiti, può essere null
    private Integer year;            // può essere null

    public Track(File file, String title, String artist, String album, int durationSec) {
        this.file = Objects.requireNonNull(file);
        this.title = title != null ? title : file.getName();
        this.artist = artist != null ? artist : "Artista sconosciuto";
        this.album = album != null ? album : "Album sconosciuto";
        this.durationSec = durationSec;
    }

    public File getFile() {
        return file;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public String getFeaturing() {
        return featuring;
    }

    public void setFeaturing(String featuring) {
        this.featuring = featuring;
    }

    public Integer getYear() {
        return year;
    }

    public void setYear(Integer year) {
        this.year = year;
    }

    public String getAlbum() {
        return album;
    }

    public int getDurationSec() {
        return durationSec;
    }

    public String getDurationMMSS() {
        if (durationSec < 0) {
            throw new IllegalArgumentException("Il numero di secondi deve essere maggiore o uguale a 0");
        }

        int minutes = durationSec / 60;
        int seconds = durationSec % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    @Override
    public String toString() {
        return String.format("%s – %s (%s)", artist, title, album);
    }

    public boolean isUnknown() {
        return isUnknown;
    }

    public void setUnknown(boolean unknown) {
        this.isUnknown = unknown;
    }

}
