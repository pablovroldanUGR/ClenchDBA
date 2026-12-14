package UI;

import common.RunStatus;
import java.awt.Color;
import entorno.Main;
import java.awt.Font;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.JPanel;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.border.EmptyBorder;
import java.util.ArrayList;
import common.CellType;

public class GUI extends javax.swing.JFrame {
    
    private static final java.util.logging.Logger logger = java.util.logging.Logger.getLogger(GUI.class.getName());
    
    private static final Color UNKNOWN_CELL = new Color(27, 35, 47);
    private static final Color FREE_CELL = new Color(27, 187, 47);
    private static final Color WALL_CELL = new Color(100, 100, 100);
    private static final Color AGENT_CELL = new Color(255, 35, 47);
    private static final Color GOAL_CELL = new Color(255, 255, 47);
    private static final Color CELL_BORDER = new Color(45, 55, 70);
    
    private static final Color BACKGROUND = new Color(13, 17, 24);
    private static final Color SURFACE = new Color(27, 35, 47);
    private static final Color TEXT = new Color(229, 236, 245);
    private static final Color GREEN = new Color(31, 180, 110);
    private static final Color RED = new Color(255, 65, 75);
    
    private int challengeID = 1;
    private final CellType[][] mapData = new CellType[Main.MAP_ROWS][Main.MAP_COL];
    
    
    private void initComponentsCustom(){      
        startButton.setText("PLAY");
        startButton.setBackground(GREEN);
        startButton.setForeground(TEXT);
        
        stopButton.setText("STOP");
        stopButton.setBackground(RED);
        stopButton.setForeground(TEXT);
        
        terminalText.setText("");
        terminalText.setBackground(BACKGROUND);
        terminalText.setForeground(TEXT);
        terminalText.setCaretColor(TEXT);
        terminalText.setBorder(new EmptyBorder(12, 13, 12, 13));
        terminalText.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        
        infoText.setText("");
        infoText.setBackground(BACKGROUND);
        infoText.setForeground(TEXT);
        infoText.setCaretColor(TEXT);
        infoText.setBorder(new EmptyBorder(12, 13, 12, 13));
        infoText.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        
        mapPanel.setBackground(UNKNOWN_CELL);
        mapPanel.setDoubleBuffered(false);

        // Swing usa colores claros por defecto en el contenedor y los controles.
        getContentPane().setBackground(BACKGROUND);

        jScrollPane1.setBackground(BACKGROUND);
        jScrollPane1.getViewport().setBackground(BACKGROUND);
        jScrollPane2.setBackground(BACKGROUND);
        jScrollPane2.getViewport().setBackground(BACKGROUND);

        challengeSelector.setBackground(SURFACE);
        challengeSelector.setForeground(TEXT);
        jLabel1.setForeground(TEXT);
        
        // Para que al cerrar la ventana se cierre la run
        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                if(Main.getRunStatus() == RunStatus.ACTIVE)
                    Main.closeRun();
                
                dispose();
                System.exit(0);
            }
        });
    }
    
    public void printText(String text){
        Runnable appendLine = () -> {
            javax.swing.JScrollBar scrollBar = jScrollPane1.getVerticalScrollBar();
            int previousValue = scrollBar.getValue();
            boolean wasAtBottom = previousValue + scrollBar.getVisibleAmount()
                    >= scrollBar.getMaximum() - 1;

            terminalText.append(text + "\n");

            if (wasAtBottom) {
                terminalText.setCaretPosition(terminalText.getDocument().getLength());
                scrollBar.setValue(scrollBar.getMaximum());
            } else {
                scrollBar.setValue(previousValue);
            }
        };

        if (javax.swing.SwingUtilities.isEventDispatchThread()) {
            appendLine.run();
        } else {
            javax.swing.SwingUtilities.invokeLater(appendLine);
        }
    }
    
    public void updateMap(ArrayList<ArrayList<CellType>> data){
        if(data == null || data.size() != Main.MAP_ROWS){
            Main.printGUI("[GUI][ERROR] El mapa recibido tiene dimensiones incorrectas.");
            return;
        }
        for(int i = 0; i < Main.MAP_ROWS; i++){
            ArrayList<CellType> row = data.get(i);
            if(row == null || row.size() != Main.MAP_COL){
                Main.printGUI("[GUI][ERROR] El mapa recibido tiene dimensiones incorrectas.");
                return;
            }
            for(int j = 0; j < Main.MAP_COL; j++) mapData[i][j] = row.get(j);
        }
        mapPanel.repaint();
    }
    
    public void updateInfo(String info){
        infoText.setText(info);
    }

    private static Color getCellColor(CellType type) {
        return switch (type) {
            case WALL -> WALL_CELL;
            case FREE -> FREE_CELL;
            case AGENT -> AGENT_CELL;
            case GOAL -> GOAL_CELL;
            case UNKNOWN -> UNKNOWN_CELL;
        };
    }
    
    
    /**
     * Creates new form GUI2
     */
    public GUI() {
        initComponents();
        initComponentsCustom();
        configureResponsiveLayout();
        setExtendedState(javax.swing.JFrame.MAXIMIZED_BOTH);
    }

    private void configureResponsiveLayout() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(new EmptyBorder(12, 12, 12, 12));
        root.setBackground(BACKGROUND);

        JPanel mapAndInfo = new JPanel(new BorderLayout(18, 0));
        mapAndInfo.setOpaque(false);

        JPanel mapArea = new JPanel(null) {
            @Override
            public void doLayout() {
                int side = Math.min(getWidth(), getHeight());
                int x = (getWidth() - side) / 2;
                int y = (getHeight() - side) / 2;
                mapPanel.setBounds(x, y, side, side);
            }
        };
        mapArea.setOpaque(false);
        mapArea.setPreferredSize(new Dimension(480, 480));
        mapArea.add(mapPanel);
        mapAndInfo.add(mapArea, BorderLayout.CENTER);

        // BorderLayout.EAST conserva el ancho preferido y ajusta solo la altura.
        jScrollPane2.setPreferredSize(new Dimension(303, 480));
        mapAndInfo.add(jScrollPane2, BorderLayout.EAST);
        root.add(mapAndInfo, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(18, 0));
        bottom.setOpaque(false);
        // La región central inferior crece en ancho; la altura la fija el tamaño
        // preferido de la terminal.
        jScrollPane1.setPreferredSize(new Dimension(641, 138));
        bottom.add(jScrollPane1, BorderLayout.CENTER);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));

        JPanel challengeControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        challengeControls.setOpaque(false);
        challengeControls.add(jLabel1);
        challengeControls.add(challengeSelector);
        controls.add(challengeControls);
        controls.add(Box.createVerticalStrut(10));

        startButton.setPreferredSize(new Dimension(104, 40));
        startButton.setMaximumSize(new Dimension(104, 40));
        startButton.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        controls.add(startButton);
        controls.add(Box.createVerticalStrut(10));

        stopButton.setPreferredSize(new Dimension(104, 40));
        stopButton.setMaximumSize(new Dimension(104, 40));
        stopButton.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        controls.add(stopButton);
        bottom.add(controls, BorderLayout.EAST);

        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
        pack();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        terminalText = new javax.swing.JTextArea();
        challengeSelector = new javax.swing.JComboBox<>();
        startButton = new javax.swing.JButton();
        stopButton = new javax.swing.JButton();
        mapPanel = new javax.swing.JPanel(){
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                super.paintComponent(g);
                int width = getWidth();
                int height = getHeight();
                g.setColor(UNKNOWN_CELL);
                g.fillRect(0, 0, width, height);
                if (width <= 0 || height <= 0) return;

                // Dibuja el mapa centrado con celdas cuadradas.
                double cellSize = Math.min((double) width / Main.MAP_COL,
                        (double) height / Main.MAP_ROWS);
                double mapWidth = cellSize * Main.MAP_COL;
                double mapHeight = cellSize * Main.MAP_ROWS;
                double offsetX = (width - mapWidth) / 2.0;
                double offsetY = (height - mapHeight) / 2.0;

                for (int row = 0; row < Main.MAP_ROWS; row++) {
                    int y = (int) Math.round(offsetY + row * cellSize);
                    int cellHeight = (int) Math.round(offsetY + (row + 1) * cellSize) - y;
                    for (int col = 0; col < Main.MAP_COL; col++) {
                        CellType type = mapData[row][col];
                        if (type != null && type != CellType.UNKNOWN) {
                            int x = (int) Math.round(offsetX + col * cellSize);
                            int cellWidth = (int) Math.round(offsetX + (col + 1) * cellSize) - x;
                            g.setColor(getCellColor(type));
                            g.fillRect(x, y, cellWidth, cellHeight);
                        }
                    }
                }

                // Dibuja cada límite compartido una sola vez.
                g.setColor(CELL_BORDER);
                int left = (int) Math.round(offsetX);
                int right = (int) Math.round(offsetX + mapWidth);
                int top = (int) Math.round(offsetY);
                int bottom = (int) Math.round(offsetY + mapHeight);
                for (int col = 0; col <= Main.MAP_COL; col++) {
                    int x = (int) Math.round(offsetX + col * cellSize);
                    g.drawLine(x, top, x, bottom);
                }
                for (int row = 0; row <= Main.MAP_ROWS; row++) {
                    int y = (int) Math.round(offsetY + row * cellSize);
                    g.drawLine(left, y, right, y);
                }
            }
        };
        jScrollPane2 = new javax.swing.JScrollPane();
        infoText = new javax.swing.JTextArea();
        jLabel1 = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);

        terminalText.setEditable(false);
        terminalText.setColumns(20);
        terminalText.setRows(5);
        jScrollPane1.setViewportView(terminalText);

        challengeSelector.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22" }));
        challengeSelector.addActionListener(this::challengeSelectorActionPerformed);

        startButton.setText("PLAY");
        startButton.addActionListener(this::startButton1ActionPerformed);

        stopButton.setText("STOP");
        stopButton.addActionListener(this::stopButtonActionPerformed);

        mapPanel.setPreferredSize(new java.awt.Dimension(480, 480));

        javax.swing.GroupLayout mapPanelLayout = new javax.swing.GroupLayout(mapPanel);
        mapPanel.setLayout(mapPanelLayout);
        mapPanelLayout.setHorizontalGroup(
            mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 480, Short.MAX_VALUE)
        );
        mapPanelLayout.setVerticalGroup(
            mapPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 480, Short.MAX_VALUE)
        );

        infoText.setEditable(false);
        infoText.setColumns(20);
        infoText.setRows(5);
        jScrollPane2.setViewportView(infoText);

        jLabel1.setText("Challenge:");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(mapPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, 303, Short.MAX_VALUE))
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                            .addComponent(jLabel1)
                            .addGap(18, 18, 18)
                            .addComponent(challengeSelector, javax.swing.GroupLayout.PREFERRED_SIZE, 51, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGap(14, 14, 14))
                        .addGroup(layout.createSequentialGroup()
                            .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 641, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGap(27, 27, 27)
                            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                .addComponent(startButton, javax.swing.GroupLayout.DEFAULT_SIZE, 104, Short.MAX_VALUE)
                                .addComponent(stopButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                            .addGap(29, 29, 29))))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap(38, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(mapPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 480, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(27, 27, 27)
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 138, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(36, 36, 36)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(challengeSelector, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel1))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(startButton, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(stopButton, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(19, 19, 19))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void challengeSelectorActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_challengeSelectorActionPerformed
        
        Object selected = challengeSelector.getSelectedItem();
        
        if(selected != null){
            this.challengeID = Integer.parseInt(selected.toString());
        }
    }//GEN-LAST:event_challengeSelectorActionPerformed

    private void startButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_startButton1ActionPerformed
        RunStatus runStatus = Main.getRunStatus();
        
        
        if(runStatus != RunStatus.ACTIVE){        
            for (int i = 0; i < Main.MAP_ROWS; i++) java.util.Arrays.fill(mapData[i], CellType.UNKNOWN);
            mapPanel.repaint();
            Main.startChallenge(this.challengeID);
        }
        else{
            Main.printGUI("[GUI][WARN] Ya hay una run activa; no se inició otra.");
        }
    }//GEN-LAST:event_startButton1ActionPerformed

    private void stopButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_stopButtonActionPerformed
        RunStatus runStatus = Main.getRunStatus();
        
                
        if(runStatus == RunStatus.ACTIVE){
            Main.closeRun();
        }
        else{
            Main.printGUI("[GUI][WARN] No hay una run activa para detener.");
        }
    }//GEN-LAST:event_stopButtonActionPerformed

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ex) {
            logger.log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(() -> new GUI().setVisible(true));
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JComboBox<String> challengeSelector;
    private javax.swing.JTextArea infoText;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JPanel mapPanel;
    private javax.swing.JButton startButton;
    private javax.swing.JButton stopButton;
    private javax.swing.JTextArea terminalText;
    // End of variables declaration//GEN-END:variables
}
