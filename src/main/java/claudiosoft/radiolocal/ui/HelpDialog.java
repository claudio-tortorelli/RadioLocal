package claudiosoft.radiolocal.ui;
import org.commonmark.node.*;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

import javax.swing.*;
import java.awt.*;

public class HelpDialog extends JDialog {

    public HelpDialog(Frame owner, String markdownText) {
        // Imposta il dialogo come modale e associa al frame proprietario
        super(owner, "Help", true);

        setLayout(new BorderLayout());
        setSize(500, 400);
        setLocationRelativeTo(owner);

        // Processa il testo Markdown in HTML
        String htmlContent = convertMarkdownToHtml(markdownText);

        // JEditorPane è in grado di renderizzare HTML semplice
        JEditorPane editorPane = new JEditorPane();
        editorPane.setContentType("text/html");
        editorPane.setText(htmlContent);
        editorPane.setEditable(false);

        // Aggiunge lo scroll in caso di testi lunghi
        JScrollPane scrollPane = new JScrollPane(editorPane);
        add(scrollPane, BorderLayout.CENTER);

        // Pulsante di chiusura
        JButton closeButton = new JButton("Chiudi");
        closeButton.addActionListener(e -> dispose());

        JPanel buttonPanel = new JPanel();
        buttonPanel.add(closeButton);
        add(buttonPanel, BorderLayout.SOUTH);
    }

    private String convertMarkdownToHtml(String markdown) {
        Parser parser = Parser.builder().build();
        Node document = parser.parse(markdown);
        HtmlRenderer renderer = HtmlRenderer.builder().build();

        // Aggiungiamo un wrapper HTML di base per migliorare il rendering in Swing
        return "<html><body style='font-family:sans-serif; padding:10px;'>"
                + renderer.render(document)
                + "</body></html>";
    }

    // Esempio di integrazione con TrayIcon
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            // Frame invisibile necessario per il dialogo modale
            Frame frame = new Frame();
            frame.setVisible(false);

            // Simulazione del click nel menu della TrayIcon
            String helpContent = "# Benvenuto nell'Aiuto\n\n"
                    + "Questa è una guida in **Markdown**.\n\n"
                    + "- Supporta liste\n"
                    + "- Supporta *corsivo* e **grassetto**\n"
                    + "- Ideale per documentazione rapida.";

            HelpDialog help = new HelpDialog(frame, helpContent);
            help.setVisible(true);
        });
    }
}
