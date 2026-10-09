package gui;
import javax.swing.*;
import java.awt.*;

public class MiniJajaGUI {

    public static void main(String[] args) {

        JFrame frame = new JFrame("MiniJaja");
        frame.setSize(800, 600);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel panel = new JPanel();

        JButton loadButton = new JButton("Load");
        JButton compileButton = new JButton("Compile");
        JButton executeButton = new JButton("Execute");

        panel.add(loadButton);
        panel.add(compileButton);
        panel.add(executeButton);

        frame.add(panel, BorderLayout.NORTH);

        frame.setVisible(true);
    }
}