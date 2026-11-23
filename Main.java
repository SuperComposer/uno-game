import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Random;

/**
 * Swing-based graphical driver for a local Uno game using Card, Deck, and Hand.
 */
public class Main {
    private static final String[] VALID_COLORS = {"Red", "Blue", "Green", "Yellow"};
    private static final int DRAW_PENALTY_DELAY_MS = 800;

    private JFrame frame;
    private JPanel rootPanel;
    private CardLayout cardLayout;

    // Lobby / Setup components
    private int roomCode;
    private JLabel generatedCodeLabel;
    private JTextField roomInputField;
    private JLabel roomStatusLabel;

    private JLabel setupPromptLabel;
    private JTextField playerCountField;
    private JLabel playerCountStatusLabel;

    // Game state
    private int numPlayers;
    private Deck deck;
    private ArrayList<Hand> players;
    private Card topCard;
    private int currentPlayerIndex;
    private boolean clockwise = true;
    private int selectedCardIndex = -1;
    private boolean inputLocked = false;

    // Game UI components
    private JLabel turnBannerLabel;
    private JLabel opponentsLabel;
    private JLabel statusBannerLabel;
    private TopCardPanel topCardPanel;
    private HandPanel handPanel;
    private JButton drawButton;
    private JButton playButton;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().createAndShowGui());
    }

    private void createAndShowGui() {
        Random random = new Random();
        roomCode = 1000 + random.nextInt(9000);

        frame = new JFrame("UNO");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(940, 640);
        frame.setMinimumSize(new Dimension(780, 540));
        frame.setLocationRelativeTo(null);

        cardLayout = new CardLayout();
        rootPanel = new JPanel(cardLayout);
        rootPanel.setBackground(new Color(24, 58, 42));

        rootPanel.add(buildRoomPanel(), "ROOM");
        rootPanel.add(buildPlayerCountPanel(), "PLAYERS");
        rootPanel.add(buildGamePanel(), "GAME");

        frame.setContentPane(rootPanel);
        cardLayout.show(rootPanel, "ROOM");
        frame.setVisible(true);
    }

    private JPanel buildRoomPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(24, 58, 42));

        JPanel cardBox = new JPanel();
        cardBox.setLayout(new BoxLayout(cardBox, BoxLayout.Y_AXIS));
        cardBox.setBackground(new Color(34, 78, 56));
        cardBox.setBorder(new EmptyBorder(32, 40, 32, 40));

        JLabel title = new JLabel("WELCOME TO UNO");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 28));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        generatedCodeLabel = new JLabel("Room Code: " + roomCode);
        generatedCodeLabel.setForeground(new Color(255, 215, 64));
        generatedCodeLabel.setFont(new Font("Monospaced", Font.BOLD, 20));
        generatedCodeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel prompt = new JLabel("Enter room code to join:");
        prompt.setForeground(Color.WHITE);
        prompt.setFont(new Font("SansSerif", Font.PLAIN, 15));
        prompt.setAlignmentX(Component.CENTER_ALIGNMENT);

        roomInputField = new JTextField(10);
        roomInputField.setMaximumSize(new Dimension(200, 36));
        roomInputField.setFont(new Font("Monospaced", Font.BOLD, 18));
        roomInputField.setHorizontalAlignment(JTextField.CENTER);
        roomInputField.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton joinButton = new JButton("Join Room");
        joinButton.setFont(new Font("SansSerif", Font.BOLD, 15));
        joinButton.setAlignmentX(Component.CENTER_ALIGNMENT);

        roomStatusLabel = new JLabel(" ");
        roomStatusLabel.setForeground(new Color(255, 130, 130));
        roomStatusLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
        roomStatusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        joinButton.addActionListener(e -> handleJoinRoom());
        roomInputField.addActionListener(e -> handleJoinRoom());

        cardBox.add(title);
        cardBox.add(Box.createVerticalStrut(10));
        cardBox.add(generatedCodeLabel);
        cardBox.add(Box.createVerticalStrut(24));
        cardBox.add(prompt);
        cardBox.add(Box.createVerticalStrut(8));
        cardBox.add(roomInputField);
        cardBox.add(Box.createVerticalStrut(14));
        cardBox.add(joinButton);
        cardBox.add(Box.createVerticalStrut(12));
        cardBox.add(roomStatusLabel);

        panel.add(cardBox);
        return panel;
    }

    private void handleJoinRoom() {
        String text = roomInputField.getText().trim();
        try {
            int entered = Integer.parseInt(text);
            if (entered == roomCode) {
                roomStatusLabel.setText(" ");
                setupPromptLabel.setText("Joined Room " + roomCode + " — Enter number of players (2 - 6):");
                cardLayout.show(rootPanel, "PLAYERS");
                playerCountField.requestFocusInWindow();
            } else {
                roomStatusLabel.setText("Incorrect room code. Try again.");
            }
        } catch (NumberFormatException ex) {
            roomStatusLabel.setText("Please enter a valid 4-digit room code.");
        }
    }

    private JPanel buildPlayerCountPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(24, 58, 42));

        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBackground(new Color(34, 78, 56));
        box.setBorder(new EmptyBorder(32, 40, 32, 40));

        setupPromptLabel = new JLabel("Enter number of players (2 - 6):");
        setupPromptLabel.setForeground(Color.WHITE);
        setupPromptLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        setupPromptLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        playerCountField = new JTextField(6);
        playerCountField.setMaximumSize(new Dimension(140, 36));
        playerCountField.setFont(new Font("SansSerif", Font.BOLD, 18));
        playerCountField.setHorizontalAlignment(JTextField.CENTER);
        playerCountField.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton startButton = new JButton("Start Game");
        startButton.setFont(new Font("SansSerif", Font.BOLD, 15));
        startButton.setAlignmentX(Component.CENTER_ALIGNMENT);

        playerCountStatusLabel = new JLabel(" ");
        playerCountStatusLabel.setForeground(new Color(255, 130, 130));
        playerCountStatusLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
        playerCountStatusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        startButton.addActionListener(e -> handleStartGame());
        playerCountField.addActionListener(e -> handleStartGame());

        box.add(setupPromptLabel);
        box.add(Box.createVerticalStrut(14));
        box.add(playerCountField);
        box.add(Box.createVerticalStrut(14));
        box.add(startButton);
        box.add(Box.createVerticalStrut(12));
        box.add(playerCountStatusLabel);

        panel.add(box);
        return panel;
    }

    private void handleStartGame() {
        String text = playerCountField.getText().trim();
        try {
            int count = Integer.parseInt(text);
            if (count < 2 || count > 6) {
                playerCountStatusLabel.setText("Please enter a number between 2 and 6.");
                return;
            }
            numPlayers = count;
            initializeMatch();
            cardLayout.show(rootPanel, "GAME");
            refreshGameView("Game started! Player 1's turn.");
        } catch (NumberFormatException ex) {
            playerCountStatusLabel.setText("Please enter a valid number (2 - 6).");
        }
    }

    private void initializeMatch() {
        deck = new Deck();
        players = new ArrayList<>();
        for (int i = 0; i < numPlayers; i++) {
            players.add(new Hand(deck));
        }

        topCard = deck.draw();
        while (topCard.getWild() || !topCard.getFace().matches("[0-9]")) {
            deck.shuffle();
            topCard = deck.draw();
        }

        currentPlayerIndex = 0;
        clockwise = true;
        selectedCardIndex = -1;
        inputLocked = false;
    }

    private JPanel buildGamePanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(new Color(24, 58, 42));
        panel.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel topBar = new JPanel(new BorderLayout(12, 4));
        topBar.setOpaque(false);

        JPanel leftInfo = new JPanel();
        leftInfo.setLayout(new BoxLayout(leftInfo, BoxLayout.Y_AXIS));
        leftInfo.setOpaque(false);

        turnBannerLabel = new JLabel("PLAYER 1'S TURN");
        turnBannerLabel.setForeground(new Color(255, 215, 64));
        turnBannerLabel.setFont(new Font("SansSerif", Font.BOLD, 20));
        turnBannerLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        opponentsLabel = new JLabel("Opponents: ");
        opponentsLabel.setForeground(new Color(210, 235, 220));
        opponentsLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        opponentsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        leftInfo.add(turnBannerLabel);
        leftInfo.add(Box.createVerticalStrut(4));
        leftInfo.add(opponentsLabel);

        statusBannerLabel = new JLabel("Select a playable card or draw.");
        statusBannerLabel.setForeground(Color.WHITE);
        statusBannerLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));

        topBar.add(leftInfo, BorderLayout.WEST);
        topBar.add(statusBannerLabel, BorderLayout.EAST);

        JPanel centerPanel = new JPanel(new GridBagLayout());
        centerPanel.setOpaque(false);
        topCardPanel = new TopCardPanel();
        centerPanel.add(topCardPanel);

        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.setOpaque(false);

        handPanel = new HandPanel();
        JScrollPane handScroll = new JScrollPane(
                handPanel,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED
        );
        handScroll.setOpaque(false);
        handScroll.getViewport().setOpaque(false);
        handScroll.setBorder(null);
        handScroll.setPreferredSize(new Dimension(880, 175));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 4));
        controls.setOpaque(false);

        drawButton = new JButton("Draw");
        drawButton.setFont(new Font("SansSerif", Font.BOLD, 15));
        drawButton.setPreferredSize(new Dimension(120, 38));

        playButton = new JButton("Play");
        playButton.setFont(new Font("SansSerif", Font.BOLD, 15));
        playButton.setPreferredSize(new Dimension(120, 38));

        drawButton.addActionListener(e -> handleDrawAction());
        playButton.addActionListener(e -> handlePlayAction());

        controls.add(drawButton);
        controls.add(playButton);

        bottomPanel.add(handScroll, BorderLayout.CENTER);
        bottomPanel.add(controls, BorderLayout.SOUTH);

        panel.add(topBar, BorderLayout.NORTH);
        panel.add(centerPanel, BorderLayout.CENTER);
        panel.add(bottomPanel, BorderLayout.SOUTH);

        return panel;
    }

    private void handleDrawAction() {
        if (inputLocked) {
            return;
        }
        Hand currentHand = players.get(currentPlayerIndex);
        int playerNum = currentPlayerIndex + 1;
        currentHand.draw(deck, 1);
        selectedCardIndex = -1;
        currentPlayerIndex = getNextPlayerIndex(currentPlayerIndex, numPlayers, clockwise);
        refreshGameView("Player " + playerNum + " drew a card.");
    }

    private void handlePlayAction() {
        if (inputLocked) {
            return;
        }
        Hand currentHand = players.get(currentPlayerIndex);
        int playerNum = currentPlayerIndex + 1;

        if (selectedCardIndex < 0 || selectedCardIndex >= currentHand.size()) {
            statusBannerLabel.setText("Click a card first, then click Play.");
            return;
        }

        Card cardToRemove = currentHand.getHand().get(selectedCardIndex);
        Card playedCard = cardToRemove;
        if (!playedCard.canPlay(topCard)) {
            statusBannerLabel.setText("That card cannot be played on the current top card. Try again.");
            return;
        }

        if (playedCard.getWild()) {
            String pickedColor = promptWildColor();
            if (pickedColor == null) {
                statusBannerLabel.setText("Choose a wild color to complete your play.");
                return;
            }
            playedCard = new Card(playedCard.getFace(), pickedColor, true);
        }

        currentHand.play(cardToRemove);
        topCard = playedCard;
        selectedCardIndex = -1;

        StringBuilder msg = new StringBuilder("Player " + playerNum + " played " + describeCard(playedCard) + ".");

        if (currentHand.size() == 1) {
            msg.append(" Player ").append(playerNum).append(" yelled UNO!");
        }

        if (currentHand.size() == 0) {
            refreshGameView("🎉 Player " + playerNum + " wins the game!");
            setControlsEnabled(false);
            JOptionPane.showMessageDialog(frame, "Congratulations! Player " + playerNum + " wins the game!", "Game Over", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        boolean otherPlayerGainedCards = false;
        String face = playedCard.getFace();

        if (face.equals("Reverse")) {
            if (numPlayers == 2) {
                currentPlayerIndex = getNextPlayerIndex(currentPlayerIndex, numPlayers, clockwise);
                msg.append(" Reverse in 2-player skips the opponent!");
            } else {
                clockwise = !clockwise;
                msg.append(" Direction reversed!");
            }
        } else if (face.equals("Skip")) {
            int skipped = getNextPlayerIndex(currentPlayerIndex, numPlayers, clockwise);
            currentPlayerIndex = skipped;
            msg.append(" Player ").append(skipped + 1).append(" was skipped!");
        } else if (face.equals("Draw Two")) {
            int target = getNextPlayerIndex(currentPlayerIndex, numPlayers, clockwise);
            players.get(target).draw(deck, 2);
            currentPlayerIndex = target;
            otherPlayerGainedCards = true;
            msg.append(" Player ").append(target + 1).append(" draws 2 and is skipped!");
        } else if (face.equals("Draw Four")) {
            int target = getNextPlayerIndex(currentPlayerIndex, numPlayers, clockwise);
            players.get(target).draw(deck, 4);
            currentPlayerIndex = target;
            otherPlayerGainedCards = true;
            msg.append(" Player ").append(target + 1).append(" draws 4 and is skipped!");
        }

        int nextPlayerIndex = getNextPlayerIndex(currentPlayerIndex, numPlayers, clockwise);

        if (otherPlayerGainedCards) {
            // Pause briefly at the end of the turn so the draw penalty is visible before advancing
            setControlsEnabled(false);
            statusBannerLabel.setText(msg.toString());
            updateOpponentsLabel();
            topCardPanel.repaint();
            handPanel.revalidate();
            handPanel.repaint();

            Timer delayTimer = new Timer(DRAW_PENALTY_DELAY_MS, e -> {
                currentPlayerIndex = nextPlayerIndex;
                refreshGameView(msg.toString());
            });
            delayTimer.setRepeats(false);
            delayTimer.start();
        } else {
            currentPlayerIndex = nextPlayerIndex;
            refreshGameView(msg.toString());
        }
    }

    private void updateOpponentsLabel() {
        if (players == null || players.isEmpty()) {
            opponentsLabel.setText("Opponents: ");
            return;
        }
        StringBuilder sb = new StringBuilder("Opponents: ");
        boolean first = true;
        for (int i = 0; i < numPlayers; i++) {
            if (i == currentPlayerIndex) {
                continue;
            }
            if (!first) {
                sb.append("  |  ");
            }
            int count = players.get(i).size();
            sb.append("P").append(i + 1).append(": ").append(count)
                    .append(count == 1 ? " card" : " cards");
            first = false;
        }
        opponentsLabel.setText(sb.toString());
    }

    private String promptWildColor() {
        return (String) JOptionPane.showInputDialog(
                frame,
                "Wild card played! Choose a color:",
                "Select Wild Color",
                JOptionPane.PLAIN_MESSAGE,
                null,
                VALID_COLORS,
                VALID_COLORS[0]
        );
    }

    private void refreshGameView(String message) {
        int playerNum = currentPlayerIndex + 1;
        String dirSymbol = numPlayers == 2 ? "2P" : (clockwise ? "↻ CW" : "↺ CCW");
        turnBannerLabel.setText("PLAYER " + playerNum + "'S TURN  [" + dirSymbol + "]");
        updateOpponentsLabel();
        statusBannerLabel.setText(message);
        setControlsEnabled(true);
        topCardPanel.repaint();
        handPanel.revalidate();
        handPanel.repaint();
    }

    private void setControlsEnabled(boolean enabled) {
        inputLocked = !enabled;
        drawButton.setEnabled(enabled);
        playButton.setEnabled(enabled);
    }

    private String describeCard(Card card) {
        if (card.getWild()) {
            return card.getFace() + " (" + card.getColor() + ")";
        }
        return card.getColor() + " " + card.getFace();
    }

    private Color mapCardColor(Card card) {
        if (card.getWild()) {
            String c = card.getColor();
            if ("Red".equalsIgnoreCase(c)) return new Color(214, 40, 40);
            if ("Blue".equalsIgnoreCase(c)) return new Color(30, 110, 210);
            if ("Green".equalsIgnoreCase(c)) return new Color(36, 158, 72);
            if ("Yellow".equalsIgnoreCase(c)) return new Color(235, 185, 20);
            return new Color(35, 35, 40);
        }
        return switch (card.getColor()) {
            case "Red" -> new Color(214, 40, 40);
            case "Blue" -> new Color(30, 110, 210);
            case "Green" -> new Color(36, 158, 72);
            case "Yellow" -> new Color(235, 185, 20);
            default -> new Color(90, 90, 90);
        };
    }

    private void drawUnoCard(Graphics2D g2, Card card, int x, int y, int w, int h, boolean playable, boolean selected) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int drawY = selected ? y - 14 : y;

        RoundRectangle2D rect = new RoundRectangle2D.Float(x, drawY, w, h, 16, 16);
        g.setColor(mapCardColor(card));
        g.fill(rect);

        g.setColor(new Color(255, 255, 255, 235));
        Ellipse2D oval = new Ellipse2D.Float(x + w * 0.14f, drawY + h * 0.22f, w * 0.72f, h * 0.56f);
        g.fill(oval);

        if (selected) {
            g.setStroke(new BasicStroke(4f));
            g.setColor(Color.WHITE);
            g.draw(rect);
        } else if (playable) {
            g.setStroke(new BasicStroke(3f));
            g.setColor(new Color(255, 235, 90));
            g.draw(rect);
        } else {
            g.setStroke(new BasicStroke(2f));
            g.setColor(new Color(20, 20, 20));
            g.draw(rect);
        }

        String label = card.getFace();
        Font labelFont = label.length() > 4
                ? new Font("SansSerif", Font.BOLD, 12)
                : new Font("SansSerif", Font.BOLD, 17);
        g.setFont(labelFont);
        g.setColor(mapCardColor(card).equals(new Color(35, 35, 40)) ? Color.BLACK : mapCardColor(card));
        FontMetrics fm = g.getFontMetrics();
        int textX = x + (w - fm.stringWidth(label)) / 2;
        int textY = drawY + (h - fm.getHeight()) / 2 + fm.getAscent();
        g.drawString(label, textX, textY);

        if (card.getWild()) {
            g.setFont(new Font("SansSerif", Font.BOLD, 10));
            g.setColor(Color.WHITE);
            g.drawString(card.getColor(), x + 8, drawY + 14);
        }

        g.dispose();
    }

    private class TopCardPanel extends JPanel {
        TopCardPanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(130, 175));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (topCard != null) {
                drawUnoCard((Graphics2D) g, topCard, 15, 15, 95, 140, false, false);
            }
        }
    }

    private class HandPanel extends JPanel {
        private static final int CARD_W = 88;
        private static final int CARD_H = 128;
        private static final int GAP = 10;
        private static final int TOP_PADDING = 20;

        HandPanel() {
            setOpaque(false);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (inputLocked || players == null || players.isEmpty()) {
                        return;
                    }
                    Hand hand = players.get(currentPlayerIndex);
                    for (int i = 0; i < hand.size(); i++) {
                        int x = 16 + i * (CARD_W + GAP);
                        int y = (i == selectedCardIndex) ? TOP_PADDING - 14 : TOP_PADDING;
                        if (e.getX() >= x && e.getX() <= x + CARD_W && e.getY() >= y && e.getY() <= y + CARD_H) {
                            selectedCardIndex = (selectedCardIndex == i) ? -1 : i;
                            repaint();
                            return;
                        }
                    }
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            int count = (players == null || players.isEmpty()) ? 0 : players.get(currentPlayerIndex).size();
            int width = Math.max(820, 32 + count * (CARD_W + GAP));
            return new Dimension(width, 165);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (players == null || players.isEmpty()) {
                return;
            }
            Hand hand = players.get(currentPlayerIndex);
            Graphics2D g2 = (Graphics2D) g;
            for (int i = 0; i < hand.size(); i++) {
                Card card = hand.getHand().get(i);
                int x = 16 + i * (CARD_W + GAP);
                boolean playable = !inputLocked && card.canPlay(topCard);
                boolean selected = (i == selectedCardIndex);
                drawUnoCard(g2, card, x, TOP_PADDING, CARD_W, CARD_H, playable, selected);
            }
        }
    }

    /**
     * Calculates the index of the next player based on turn direction (clockwise or counter-clockwise).
     */
    public static int getNextPlayerIndex(int currentIndex, int numPlayers, boolean clockwise) {
        if (clockwise) {
            return (currentIndex + 1) % numPlayers;
        } else {
            return (currentIndex - 1 + numPlayers) % numPlayers;
        }
    }
}
