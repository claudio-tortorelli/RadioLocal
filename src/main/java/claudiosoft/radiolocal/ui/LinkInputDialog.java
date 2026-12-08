package claudiosoft.radiolocal.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

public class LinkInputDialog extends JDialog {

    /**
     * Mostra un dialogo modale con un campo di testo.
     *
     * @return il testo inserito se si preme OK, altrimenti una stringa vuota.
     */
    public static String showDialog(Frame owner, String title, String label) {
        JDialog dialog = new JDialog(owner, title, true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        final String[] result = {""};

        JTextField field = new JTextField(30);
        JButton btnOk = new JButton("OK");
        JButton btnCancel = new JButton("Annulla");

        btnOk.addActionListener(e -> {
            result[0] = field.getText().trim();
            dialog.dispose();
        });
        btnCancel.addActionListener(e -> {
            result[0] = "";
            dialog.dispose();
        });

        // Invio = OK, Esc = Annulla
        dialog.getRootPane().setDefaultButton(btnOk);
        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel center = new JPanel(new BorderLayout(5, 5));
        center.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        center.add(new JLabel(label), BorderLayout.NORTH);
        center.add(field, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(btnCancel);
        buttons.add(btnOk);

        dialog.setLayout(new BorderLayout());
        dialog.add(center, BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(owner);

        // setVisible(true) su un dialogo modale blocca finché il dialogo non viene chiuso
        field.requestFocusInWindow();
        dialog.setVisible(true);

        return result[0];
    }
}
