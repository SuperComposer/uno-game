import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Swing-based Uno client and TCP room host using Card, Deck, and Hand.
 */
public class Main {
    private static final int DEFAULT_PORT = 5555;
    private static final int DRAW_PENALTY_DELAY_MS = 800;
    private static final String[] VALID_COLORS = {"Red", "Blue", "Green", "Yellow"};

    private JFrame frame;
    private JPanel rootPanel;
    private CardLayout cardLayout;

    // Mode / Lobby UI
    private JTextField hostIpField;
    private JTextField portField;
    private JTextField roomCodeField;
    private JTextField hostPlayerCountField;
    private JLabel lobbyStatusLabel;

    // Waiting room UI
    private JLabel waitingRoomInfoLabel;
    private JLabel waitingPlayersLabel;

    // Client networking
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    // Local client game state (only this player's hand is sent privately)
    private int myPlayerIndex = -1;
    private int numPlayers = 0;
    private Hand myHand;
    private Card topCard;
    private int currentPlayerIndex = 0;
    private boolean clockwise = true;
    private int[] opponentCounts = new int[0];
    private int selectedCardIndex = -1;
    private boolean inputLocked = false;

    // Game UI
    private JLabel turnBannerLabel;
    private JLabel opponentsLabel;
    private JLabel statusBannerLabel;
    private TopCardPanel topCardPanel;
    private HandPanel handPanel;
    private JButton drawButton;
    private JButton playButton;

    // Server-side state (active only on the host instance)
    private final Object serverLock = new Object();
    private ServerSocket serverSocket;
    private int hostedRoomCode;
    private int hostedMaxPlayers;
    private final List<ClientSession> sessions = new ArrayList<>();
    private Deck serverDeck;
    private List<Hand> serverHands;
    private Card serverTopCard;
    private int serverCurrentPlayer;
    private boolean serverClockwise = true;
    private boolean serverGameStarted = false;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().createAndShowGui());
    }

    private void createAndShowGui() {
        frame = new JFrame("UNO Multiplayer");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(960, 660);
        frame.setMinimumSize(new Dimension(800, 560));
        frame.setLocationRelativeTo(null);

        cardLayout = new CardLayout();
        rootPanel = new JPanel(cardLayout);
        rootPanel.setBackground(new Color(24, 58, 42));

        rootPanel.add(buildLobbyPanel(), "LOBBY");
        rootPanel.add(buildWaitingPanel(), "WAITING");
        rootPanel.add(buildGamePanel(), "GAME");

        frame.setContentPane(rootPanel);
        cardLayout.show(rootPanel, "LOBBY");
        frame.setVisible(true);
    }

    private JPanel buildLobbyPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(24, 58, 42));

        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBackground(new Color(34, 78, 56));
        box.setBorder(new EmptyBorder(28, 36, 28, 36));

        JLabel title = new JLabel("UNO ROOM LOBBY");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 26));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel ipLabel = new JLabel("Host IP Address:");
        ipLabel.setForeground(Color.WHITE);
        ipLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        hostIpField = new JTextField("127.0.0.1", 16);
        hostIpField.setMaximumSize(new Dimension(220, 32));
        hostIpField.setHorizontalAlignment(JTextField.CENTER);
        hostIpField.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel portLabel = new JLabel("Port:");
        portLabel.setForeground(Color.WHITE);
        portLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        portField = new JTextField(String.valueOf(DEFAULT_PORT), 8);
        portField.setMaximumSize(new Dimension(120, 32));
        portField.setHorizontalAlignment(JTextField.CENTER);
        portField.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel codeLabel = new JLabel("4-Digit Room Code (to Join):");
        codeLabel.setForeground(Color.WHITE);
        codeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        roomCodeField = new JTextField(8);
        roomCodeField.setMaximumSize(new Dimension(140, 34));
        roomCodeField.setFont(new Font("Monospaced", Font.BOLD, 17));
        roomCodeField.setHorizontalAlignment(JTextField.CENTER);
        roomCodeField.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel countLabel = new JLabel("Number of Players (2 - 6, to Host):");
        countLabel.setForeground(Color.WHITE);
        countLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        hostPlayerCountField = new JTextField("2", 6);
        hostPlayerCountField.setMaximumSize(new Dimension(120, 32));
        hostPlayerCountField.setHorizontalAlignment(JTextField.CENTER);
        hostPlayerCountField.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 6));
        btnRow.setOpaque(false);

        JButton hostBtn = new JButton("Host Room");
        JButton joinBtn = new JButton("Join Room");
        hostBtn.setFont(new Font("SansSerif", Font.BOLD, 14));
        joinBtn.setFont(new Font("SansSerif", Font.BOLD, 14));

        hostBtn.addActionListener(e -> handleHostRoom());
        joinBtn.addActionListener(e -> handleJoinRoom());

        btnRow.add(hostBtn);
        btnRow.add(joinBtn);

        lobbyStatusLabel = new JLabel(" ");
        lobbyStatusLabel.setForeground(new Color(255, 145, 145));
        lobbyStatusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        box.add(title);
        box.add(Box.createVerticalStrut(18));
        box.add(ipLabel);
        box.add(Box.createVerticalStrut(4));
        box.add(hostIpField);
        box.add(Box.createVerticalStrut(10));
        box.add(portLabel);
        box.add(Box.createVerticalStrut(4));
        box.add(portField);
        box.add(Box.createVerticalStrut(12));
        box.add(codeLabel);
        box.add(Box.createVerticalStrut(4));
        box.add(roomCodeField);
        box.add(Box.createVerticalStrut(12));
        box.add(countLabel);
        box.add(Box.createVerticalStrut(4));
        box.add(hostPlayerCountField);
        box.add(Box.createVerticalStrut(14));
        box.add(btnRow);
        box.add(Box.createVerticalStrut(8));
        box.add(lobbyStatusLabel);

        panel.add(box);
        return panel;
    }

    private JPanel buildWaitingPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(24, 58, 42));

        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBackground(new Color(34, 78, 56));
        box.setBorder(new EmptyBorder(32, 40, 32, 40));

        waitingRoomInfoLabel = new JLabel("Waiting for players...");
        waitingRoomInfoLabel.setForeground(new Color(255, 215, 64));
        waitingRoomInfoLabel.setFont(new Font("SansSerif", Font.BOLD, 20));
        waitingRoomInfoLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        waitingPlayersLabel = new JLabel("Connected: 0 / 0");
        waitingPlayersLabel.setForeground(Color.WHITE);
        waitingPlayersLabel.setFont(new Font("SansSerif", Font.PLAIN, 16));
        waitingPlayersLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        box.add(waitingRoomInfoLabel);
        box.add(Box.createVerticalStrut(14));
        box.add(waitingPlayersLabel);

        panel.add(box);
        return panel;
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

        turnBannerLabel = new JLabel("WAITING...");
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

        statusBannerLabel = new JLabel("Waiting for game state...");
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
        handScroll.setPreferredSize(new Dimension(900, 175));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 4));
        controls.setOpaque(false);

        drawButton = new JButton("Draw");
        drawButton.setFont(new Font("SansSerif", Font.BOLD, 15));
        drawButton.setPreferredSize(new Dimension(120, 38));
        drawButton.setVisible(false);

        playButton = new JButton("Play");
        playButton.setFont(new Font("SansSerif", Font.BOLD, 15));
        playButton.setPreferredSize(new Dimension(120, 38));
        playButton.setVisible(false);

        drawButton.addActionListener(e -> sendAction(ActionType.DRAW, -1, null));
        playButton.addActionListener(e -> handlePlayClicked());

        controls.add(drawButton);
        controls.add(playButton);

        bottomPanel.add(handScroll, BorderLayout.CENTER);
        bottomPanel.add(controls, BorderLayout.SOUTH);

        panel.add(topBar, BorderLayout.NORTH);
        panel.add(centerPanel, BorderLayout.CENTER);
        panel.add(bottomPanel, BorderLayout.SOUTH);

        return panel;
    }

    private void handleHostRoom() {
        int port;
        int maxPlayers;
        try {
            port = Integer.parseInt(portField.getText().trim());
            maxPlayers = Integer.parseInt(hostPlayerCountField.getText().trim());
            if (maxPlayers < 2 || maxPlayers > 6) {
                lobbyStatusLabel.setText("Player count must be between 2 and 6.");
                return;
            }
        } catch (NumberFormatException ex) {
            lobbyStatusLabel.setText("Enter a valid port and player count.");
            return;
        }

        hostedRoomCode = 1000 + new Random().nextInt(9000);
        hostedMaxPlayers = maxPlayers;

        try {
            serverSocket = new ServerSocket(port);
        } catch (IOException ex) {
            lobbyStatusLabel.setText("Could not open port " + port + ": " + ex.getMessage());
            return;
        }

        Thread acceptor = new Thread(this::acceptClientsLoop, "Uno-Server-Acceptor");
        acceptor.setDaemon(true);
        acceptor.start();

        String localIp = "127.0.0.1";
        try {
            localIp = InetAddress.getLocalHost().getHostAddress();
        } catch (Exception ignored) {
        }

        waitingRoomInfoLabel.setText("Room Code: " + hostedRoomCode + "  |  Host IP: " + localIp + ":" + port);
        waitingPlayersLabel.setText("Connected: 0 / " + hostedMaxPlayers);
        cardLayout.show(rootPanel, "WAITING");

        connectClient("127.0.0.1", port, hostedRoomCode);
    }

    private void handleJoinRoom() {
        String ip = hostIpField.getText().trim();
        int port;
        int code;
        try {
            port = Integer.parseInt(portField.getText().trim());
            code = Integer.parseInt(roomCodeField.getText().trim());
        } catch (NumberFormatException ex) {
            lobbyStatusLabel.setText("Enter valid IP, port, and 4-digit room code.");
            return;
        }

        waitingRoomInfoLabel.setText("Connecting to Room " + code + "...");
        waitingPlayersLabel.setText("Please wait...");
        cardLayout.show(rootPanel, "WAITING");
        connectClient(ip, port, code);
    }

    private void connectClient(String ip, int port, int roomCode) {
        Thread reader = new Thread(() -> {
            try {
                socket = new Socket(ip, port);
                out = new ObjectOutputStream(socket.getOutputStream());
                in = new ObjectInputStream(socket.getInputStream());

                out.writeObject(roomCode);
                out.flush();

                while (true) {
                    Object msg = in.readObject();
                    if (msg instanceof StatePacket packet) {
                        SwingUtilities.invokeLater(() -> applyStatePacket(packet));
                    } else if (msg instanceof String err && err.startsWith("ERROR:")) {
                        SwingUtilities.invokeLater(() -> {
                            lobbyStatusLabel.setText(err.substring(6).trim());
                            cardLayout.show(rootPanel, "LOBBY");
                        });
                        break;
                    }
                }
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    lobbyStatusLabel.setText("Connection ended: " + ex.getMessage());
                    cardLayout.show(rootPanel, "LOBBY");
                });
            }
        }, "Uno-Client-Reader");
        reader.setDaemon(true);
        reader.start();
    }

    private void sendAction(ActionType type, int cardIndex, String wildColor) {
        if (inputLocked || myPlayerIndex != currentPlayerIndex || out == null) {
            return;
        }
        try {
            out.writeObject(new ActionPacket(type, myPlayerIndex, cardIndex, wildColor));
            out.flush();
        } catch (IOException ex) {
            statusBannerLabel.setText("Failed to send action: " + ex.getMessage());
        }
    }

    private void handlePlayClicked() {
        if (inputLocked || myPlayerIndex != currentPlayerIndex) {
            return;
        }
        if (myHand == null || selectedCardIndex < 0 || selectedCardIndex >= myHand.size()) {
            statusBannerLabel.setText("Select a card first, then click Play.");
            return;
        }

        Card card = myHand.getHand().get(selectedCardIndex);
        if (!card.canPlay(topCard)) {
            statusBannerLabel.setText("That card cannot be played on the current top card.");
            return;
        }

        String chosenColor = null;
        if (card.getWild()) {
            chosenColor = (String) JOptionPane.showInputDialog(
                    frame,
                    "Wild card played! Choose a color:",
                    "Select Wild Color",
                    JOptionPane.PLAIN_MESSAGE,
                    null,
                    VALID_COLORS,
                    VALID_COLORS[0]
            );
            if (chosenColor == null) {
                statusBannerLabel.setText("Choose a wild color to play that card.");
                return;
            }
        }

        int indexToPlay = selectedCardIndex;
        selectedCardIndex = -1;
        sendAction(ActionType.PLAY, indexToPlay, chosenColor);
    }

    private void applyStatePacket(StatePacket packet) {
        this.myPlayerIndex = packet.yourPlayerIndex;
        this.numPlayers = packet.numPlayers;
        this.myHand = packet.yourHand;
        this.topCard = packet.topCard;
        this.currentPlayerIndex = packet.currentPlayerIndex;
        this.clockwise = packet.clockwise;
        this.opponentCounts = packet.opponentCounts;

        if (!packet.gameStarted) {
            waitingRoomInfoLabel.setText("Room Code: " + packet.roomCode + "  (You are Player " + (myPlayerIndex + 1) + ")");
            waitingPlayersLabel.setText("Waiting for players: " + packet.connectedCount + " / " + packet.numPlayers);
            cardLayout.show(rootPanel, "WAITING");
            return;
        }

        cardLayout.show(rootPanel, "GAME");
        selectedCardIndex = -1;

        String dirSymbol = numPlayers == 2 ? "2P" : (clockwise ? "↻ CW" : "↺ CCW");
        if (packet.winnerPlayerIndex >= 0) {
            turnBannerLabel.setText("GAME OVER  [" + dirSymbol + "]");
        } else {
            turnBannerLabel.setText("YOU: P" + (myPlayerIndex + 1) + "  |  TURN: P" + (currentPlayerIndex + 1) + "  [" + dirSymbol + "]");
        }

        updateOpponentsLabel();
        statusBannerLabel.setText(packet.statusMessage);
        topCardPanel.repaint();
        handPanel.revalidate();
        handPanel.repaint();

        if (packet.winnerPlayerIndex >= 0) {
            setTurnControlsVisible(false);
            return;
        }

        boolean isMyTurn = (myPlayerIndex == currentPlayerIndex);
        if (packet.endOfTurnPenaltyDelay) {
            setTurnControlsVisible(false);
            inputLocked = true;
            Timer t = new Timer(DRAW_PENALTY_DELAY_MS, e -> {
                inputLocked = false;
                setTurnControlsVisible(myPlayerIndex == currentPlayerIndex);
                handPanel.repaint();
            });
            t.setRepeats(false);
            t.start();
        } else {
            inputLocked = false;
            setTurnControlsVisible(isMyTurn);
        }
    }

    private void setTurnControlsVisible(boolean visible) {
        drawButton.setVisible(visible);
        playButton.setVisible(visible);
        drawButton.setEnabled(visible && !inputLocked);
        playButton.setEnabled(visible && !inputLocked);
    }

    private void updateOpponentsLabel() {
        if (opponentCounts == null || opponentCounts.length == 0) {
            opponentsLabel.setText("Opponents: ");
            return;
        }
        StringBuilder sb = new StringBuilder("Opponents: ");
        boolean first = true;
        for (int i = 0; i < numPlayers; i++) {
            if (i == myPlayerIndex) {
                continue;
            }
            if (!first) {
                sb.append("  |  ");
            }
            int count = opponentCounts[i];
            sb.append("P").append(i + 1).append(": ").append(count)
                    .append(count == 1 ? " card" : " cards");
            first = false;
        }
        opponentsLabel.setText(sb.toString());
    }

    // ---------------- SERVER LOGIC ----------------

    private void acceptClientsLoop() {
        while (!serverSocket.isClosed()) {
            try {
                Socket clientSocket = serverSocket.accept();
                Thread clientThread = new Thread(() -> handleClientConnection(clientSocket));
                clientThread.setDaemon(true);
                clientThread.start();
            } catch (IOException ex) {
                break;
            }
        }
    }

    private void handleClientConnection(Socket clientSocket) {
        try {
            ObjectOutputStream cOut = new ObjectOutputStream(clientSocket.getOutputStream());
            ObjectInputStream cIn = new ObjectInputStream(clientSocket.getInputStream());

            Object firstObj = cIn.readObject();
            int code = (firstObj instanceof Integer) ? (Integer) firstObj : -1;

            synchronized (serverLock) {
                if (code != hostedRoomCode) {
                    cOut.writeObject("ERROR: Incorrect room code.");
                    cOut.flush();
                    clientSocket.close();
                    return;
                }
                if (serverGameStarted || sessions.size() >= hostedMaxPlayers) {
                    cOut.writeObject("ERROR: Room is full or game already started.");
                    cOut.flush();
                    clientSocket.close();
                    return;
                }

                int playerIdx = sessions.size();
                ClientSession session = new ClientSession(playerIdx, clientSocket, cOut, cIn);
                sessions.add(session);

                if (sessions.size() == hostedMaxPlayers) {
                    startServerGame("Room full! Game started. Player 1's turn.");
                } else {
                    broadcastLobbyState("Player " + (playerIdx + 1) + " joined the room.");
                }
            }

            while (true) {
                Object obj = cIn.readObject();
                if (obj instanceof ActionPacket action) {
                    processServerAction(action);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void startServerGame(String initialStatus) {
        serverDeck = new Deck();
        serverHands = new ArrayList<>();
        for (int i = 0; i < hostedMaxPlayers; i++) {
            serverHands.add(new Hand(serverDeck));
        }

        serverTopCard = serverDeck.draw();
        while (serverTopCard.getWild() || !serverTopCard.getFace().matches("[0-9]")) {
            serverDeck.shuffle();
            serverTopCard = serverDeck.draw();
        }

        serverCurrentPlayer = 0;
        serverClockwise = true;
        serverGameStarted = true;
        broadcastGameState(initialStatus, false, -1);
    }

    private void processServerAction(ActionPacket action) {
        synchronized (serverLock) {
            if (!serverGameStarted || action.playerIndex != serverCurrentPlayer) {
                return;
            }

            Hand hand = serverHands.get(serverCurrentPlayer);
            int pNum = serverCurrentPlayer + 1;

            if (action.type == ActionType.DRAW) {
                hand.draw(serverDeck, 1);
                serverCurrentPlayer = getNextPlayerIndex(serverCurrentPlayer, hostedMaxPlayers, serverClockwise);
                broadcastGameState("Player " + pNum + " drew a card.", false, -1);
                return;
            }

            if (action.type == ActionType.PLAY) {
                if (action.cardIndex < 0 || action.cardIndex >= hand.size()) {
                    return;
                }
                Card cardToRemove = hand.getHand().get(action.cardIndex);
                if (!cardToRemove.canPlay(serverTopCard)) {
                    return;
                }

                Card playedCard = cardToRemove;
                if (playedCard.getWild()) {
                    String col = isValidColor(action.wildColor) ? action.wildColor : "Red";
                    playedCard = new Card(playedCard.getFace(), col, true);
                }

                hand.play(cardToRemove);
                serverTopCard = playedCard;

                StringBuilder msg = new StringBuilder("Player " + pNum + " played " + describeCard(playedCard) + ".");
                if (hand.size() == 1) {
                    msg.append(" Player ").append(pNum).append(" yelled UNO!");
                }

                if (hand.size() == 0) {
                    msg.append(" Player ").append(pNum).append(" wins the game!");
                    broadcastGameState(msg.toString(), false, serverCurrentPlayer);
                    return;
                }

                boolean penaltyDelay = false;
                String face = playedCard.getFace();
                if (face.equals("Reverse")) {
                    if (hostedMaxPlayers == 2) {
                        serverCurrentPlayer = getNextPlayerIndex(serverCurrentPlayer, hostedMaxPlayers, serverClockwise);
                        msg.append(" Reverse in 2-player skips the opponent!");
                    } else {
                        serverClockwise = !serverClockwise;
                        msg.append(" Direction reversed!");
                    }
                } else if (face.equals("Skip")) {
                    int skipped = getNextPlayerIndex(serverCurrentPlayer, hostedMaxPlayers, serverClockwise);
                    serverCurrentPlayer = skipped;
                    msg.append(" Player ").append(skipped + 1).append(" was skipped!");
                } else if (face.equals("Draw Two")) {
                    int target = getNextPlayerIndex(serverCurrentPlayer, hostedMaxPlayers, serverClockwise);
                    serverHands.get(target).draw(serverDeck, 2);
                    serverCurrentPlayer = target;
                    penaltyDelay = true;
                    msg.append(" Player ").append(target + 1).append(" gained 2 cards and is skipped!");
                } else if (face.equals("Draw Four")) {
                    int target = getNextPlayerIndex(serverCurrentPlayer, hostedMaxPlayers, serverClockwise);
                    serverHands.get(target).draw(serverDeck, 4);
                    serverCurrentPlayer = target;
                    penaltyDelay = true;
                    msg.append(" Player ").append(target + 1).append(" gained 4 cards and is skipped!");
                }

                serverCurrentPlayer = getNextPlayerIndex(serverCurrentPlayer, hostedMaxPlayers, serverClockwise);
                broadcastGameState(msg.toString(), penaltyDelay, -1);
            }
        }
    }

    private void broadcastLobbyState(String status) {
        int[] counts = new int[hostedMaxPlayers];
        for (ClientSession s : sessions) {
            StatePacket p = new StatePacket(
                    s.playerIndex, hostedMaxPlayers, hostedRoomCode, sessions.size(),
                    false, null, null, 0, true, counts, status, false, -1
            );
            s.send(p);
        }
    }

    private void broadcastGameState(String status, boolean penaltyDelay, int winnerIdx) {
        int[] counts = new int[hostedMaxPlayers];
        for (int i = 0; i < hostedMaxPlayers; i++) {
            counts[i] = serverHands.get(i).size();
        }
        for (ClientSession s : sessions) {
            StatePacket p = new StatePacket(
                    s.playerIndex, hostedMaxPlayers, hostedRoomCode, sessions.size(),
                    true, serverHands.get(s.playerIndex), serverTopCard,
                    serverCurrentPlayer, serverClockwise, counts, status, penaltyDelay, winnerIdx
            );
            s.send(p);
        }
    }

    private boolean isValidColor(String c) {
        if (c == null) return false;
        for (String v : VALID_COLORS) {
            if (v.equalsIgnoreCase(c)) return true;
        }
        return false;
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

    private enum ActionType implements Serializable {
        DRAW, PLAY
    }

    private record ActionPacket(ActionType type, int playerIndex, int cardIndex, String wildColor) implements Serializable {
    }

    private record StatePacket(
            int yourPlayerIndex,
            int numPlayers,
            int roomCode,
            int connectedCount,
            boolean gameStarted,
            Hand yourHand,
            Card topCard,
            int currentPlayerIndex,
            boolean clockwise,
            int[] opponentCounts,
            String statusMessage,
            boolean endOfTurnPenaltyDelay,
            int winnerPlayerIndex
    ) implements Serializable {
    }

    private static class ClientSession {
        final int playerIndex;
        final Socket socket;
        final ObjectOutputStream out;
        final ObjectInputStream in;

        ClientSession(int playerIndex, Socket socket, ObjectOutputStream out, ObjectInputStream in) {
            this.playerIndex = playerIndex;
            this.socket = socket;
            this.out = out;
            this.in = in;
        }

        void send(Object obj) {
            try {
                out.writeObject(obj);
                out.flush();
                out.reset();
            } catch (IOException ignored) {
            }
        }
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
                    if (inputLocked || myPlayerIndex != currentPlayerIndex || myHand == null) {
                        return;
                    }
                    for (int i = 0; i < myHand.size(); i++) {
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
            int count = (myHand == null) ? 0 : myHand.size();
            int width = Math.max(840, 32 + count * (CARD_W + GAP));
            return new Dimension(width, 165);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (myHand == null) {
                return;
            }
            boolean isMyTurn = !inputLocked && (myPlayerIndex == currentPlayerIndex);
            Graphics2D g2 = (Graphics2D) g;
            for (int i = 0; i < myHand.size(); i++) {
                Card card = myHand.getHand().get(i);
                int x = 16 + i * (CARD_W + GAP);
                boolean playable = isMyTurn && card.canPlay(topCard);
                boolean selected = isMyTurn && (i == selectedCardIndex);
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
