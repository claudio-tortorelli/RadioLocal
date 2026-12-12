package claudiosoft.radiolocal.ui;

import javafx.application.Application;
import javafx.scene.web.WebView;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.layout.VBox;

import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

public class HelpDialog extends Dialog<Void> {

    public HelpDialog(Window owner, String markdownText) {
        setTitle("Help");

        if (owner != null) {
            initOwner(owner);
        }
        initModality(Modality.APPLICATION_MODAL);

        WebView webView = new WebView();
        webView.getEngine().loadContent(convertMarkdownToHtml(markdownText));

        VBox content = new VBox(webView);
        VBox.setVgrow(webView, javafx.scene.layout.Priority.ALWAYS);

        getDialogPane().setContent(content);
        getDialogPane().getButtonTypes().add(
                new ButtonType("Chiudi", ButtonBar.ButtonData.OK_DONE)
        );
        getDialogPane().setPrefSize(500, 400);
    }

    private String convertMarkdownToHtml(String markdown) {
        Parser parser = Parser.builder().build();
        org.commonmark.node.Node document = parser.parse(markdown);
        HtmlRenderer renderer = HtmlRenderer.builder().build();

        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <style>
                        body {
                            font-family: sans-serif;
                            padding: 10px;
                        }
                    </style>
                </head>
                <body>
                """ + renderer.render(document) + """
                </body>
                </html>
                """;
    }

    // Esempio di avvio autonomo
    public static class HelpDialogApp extends Application {

        @Override
        public void start(Stage stage) {
            String helpContent = """
                    # Benvenuto nell'Aiuto

                    Questa è una guida in **Markdown**.

                    - Supporta liste
                    - Supporta *corsivo* e **grassetto**
                    - Ideale per documentazione rapida.
                    """;

            HelpDialog help = new HelpDialog(stage, helpContent);
            help.showAndWait();
        }
    }

    public static void main(String[] args) {
        Application.launch(HelpDialogApp.class, args);
    }
}
