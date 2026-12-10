package claudiosoft.radiolocal.ui;

/**
 *
 * @author claudio.tortorelli
 */
import java.io.File;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

public final class SplashScreen {

    private SplashScreen() {
    }

    /**
     * @param imageFolder cartella contenente le immagini JPG
     * @param producer produttore del software
     * @param title titolo del software
     * @param version versione del software
     * @param duration durata totale dello splash in secondi (>= 1)
     * @param splashName
     */
    public static Stage show(
            Path imageFolder,
            String producer,
            String title,
            String version,
            double duration,
            String splashName
    ) throws IOException {
        if (duration < 1) {
            throw new IllegalArgumentException("La durata deve essere almeno 1 secondo.");
        }

        Path path = imageFolder.toAbsolutePath().normalize();

        List<Path> images;
        try (Stream<Path> files = Files.list(path)) {
            images = files
                    .filter(Files::isRegularFile)
                    .filter(SplashScreen::isJpg)
                    .toList();
        }

        if (images.isEmpty()) {
            throw new IllegalArgumentException("Nessuna immagine JPG trovata in: " + imageFolder);
        }

        Path selected = images.get(ThreadLocalRandom.current().nextInt(images.size()));
        if (!splashName.equalsIgnoreCase("all")) {
            File splashFile = new File(imageFolder.toAbsolutePath().toString() + "/" + splashName);
            if (splashFile.exists()) {
                selected = splashFile.toPath();
            }
        }

        Image image = new Image(selected.toUri().toString());
        ImageView imageView = new ImageView(image);
        imageView.setPreserveRatio(true);
        imageView.setFitWidth(700);
        imageView.setFitHeight(400);
        imageView.setSmooth(true);

        Text overlay = new Text(producer + "\n" + title + "\n" + version);
        overlay.setFill(Color.WHITE);
        overlay.setFont(Font.font("System", FontWeight.BOLD, 22));
        overlay.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        overlay.setVisible(false);
        overlay.setStyle("-fx-effect: dropshadow(gaussian, black, 5, 0.8, 1, 1);");

        StackPane root = new StackPane(imageView, overlay);
        StackPane.setAlignment(overlay, Pos.BOTTOM_CENTER);
        StackPane.setMargin(overlay, new javafx.geometry.Insets(0, 0, 24, 0));

        Stage stage = new Stage(StageStyle.UNDECORATED);
        stage.setScene(new Scene(root));
        stage.setResizable(false);

        Timeline timeline = new Timeline(
                new KeyFrame(Duration.seconds(1), e -> overlay.setVisible(true)),
                new KeyFrame(Duration.seconds(duration), e -> stage.close())
        );

        stage.setOnShown(e -> timeline.playFromStart());
        stage.setOnHidden(e -> timeline.stop());

        stage.show();
        return stage;
    }

    private static boolean isJpg(Path path) {
        String name = path.getFileName().toString().toLowerCase();
        return name.endsWith(".jpg") || name.endsWith(".jpeg");
    }
}
