import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * ChatClient provides the GUI for user interaction, 
 * including login, signup, lobby, and chat room interfaces.
 */
public class ChatClient extends JFrame {
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    private CardLayout cardLayout = new CardLayout();
    private JPanel mainPanel = new JPanel(cardLayout);

    // GUI Components
    private JTextField loginIdField, signupIdField, signupNickField;
    private JPasswordField loginPwField, signupPwField;
    private JPanel roomListPanel;
    private JTextArea chatArea;
    private JTextField chatInput;
    private JLabel roomTitleLabel;

    private String myNickname;
    private String currentRoomName;

    public ChatClient() {
        setTitle("Visual Java Chat");
        setSize(400, 600);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        initLoginPanel();
        initSignupPanel();
        initLobbyPanel();
        initChatPanel();

        add(mainPanel);
        cardLayout.show(mainPanel, "LOGIN");

        connectServer();
    }

    private void connectServer() {
        try {
            // "localhost" should be replaced with the server IP if running on different machines
            socket = new Socket("localhost", 9999);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        handleServerMessage(line);
                    }
                } catch (IOException e) {
                    SwingUtilities.invokeLater(() -> 
                        JOptionPane.showMessageDialog(this, "Disconnected from server."));
                }
            }).start();
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Cannot connect to server.");
        }
    }

    private void handleServerMessage(String msg) {
        String[] tokens = msg.split(":", 2);
        String command = tokens[0];

        switch (command) {
            case "LOGIN_SUCCESS":
                myNickname = tokens[1];
                SwingUtilities.invokeLater(() -> cardLayout.show(mainPanel, "LOBBY"));
                break;
            case "LOGIN_FAIL":
                SwingUtilities.invokeLater(() -> 
                    JOptionPane.showMessageDialog(this, "Login Failed: " + tokens[1]));
                break;
            case "SIGNUP_SUCCESS":
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, "Signup Success! Please Login.");
                    cardLayout.show(mainPanel, "LOGIN");
                });
                break;
            case "SIGNUP_FAIL":
                SwingUtilities.invokeLater(() -> 
                    JOptionPane.showMessageDialog(this, "Signup Failed: " + tokens[1]));
                break;
            case "ROOM_LIST":
                updateRoomList(tokens.length > 1 ? tokens[1] : "");
                break;
            case "CHAT":
                SwingUtilities.invokeLater(() -> {
                    chatArea.append(tokens[1] + "\n");
                    chatArea.setCaretPosition(chatArea.getDocument().getLength());
                });
                break;
        }
    }

    private void initLoginPanel() {
        JPanel panel = new JPanel(new GridLayout(6, 1, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(50, 50, 50, 50));

        loginIdField = new JTextField();
        loginPwField = new JPasswordField();
        JButton btnLogin = new JButton("Login");
        JButton btnGoSignup = new JButton("Go to Signup");

        panel.add(new JLabel("ID:"));
        panel.add(loginIdField);
        panel.add(new JLabel("Password:"));
        panel.add(loginPwField);
        panel.add(btnLogin);
        panel.add(btnGoSignup);

        btnLogin.addActionListener(e -> {
            String id = loginIdField.getText();
            String pw = new String(loginPwField.getPassword());
            if (!id.isEmpty() && !pw.isEmpty()) {
                out.println("LOGIN:" + id + ":" + pw);
            }
        });

        btnGoSignup.addActionListener(e -> cardLayout.show(mainPanel, "SIGNUP"));
        mainPanel.add(panel, "LOGIN");
    }

    private void initSignupPanel() {
        JPanel panel = new JPanel(new GridLayout(8, 1, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(30, 50, 30, 50));

        signupIdField = new JTextField();
        signupPwField = new JPasswordField();
        signupNickField = new JTextField();
        JButton btnSubmit = new JButton("Create Account");
        JButton btnBack = new JButton("Back to Login");

        panel.add(new JLabel("ID:"));
        panel.add(signupIdField);
        panel.add(new JLabel("Password:"));
        panel.add(signupPwField);
        panel.add(new JLabel("Nickname:"));
        panel.add(signupNickField);
        panel.add(btnSubmit);
        panel.add(btnBack);

        btnSubmit.addActionListener(e -> {
            String id = signupIdField.getText();
            String pw = new String(signupPwField.getPassword());
            String nick = signupNickField.getText();
            if (!id.isEmpty() && !pw.isEmpty() && !nick.isEmpty()) {
                out.println("SIGNUP:" + id + "/" + pw + "/" + nick + ":dummy");
            }
        });

        btnBack.addActionListener(e -> cardLayout.show(mainPanel, "LOGIN"));
        mainPanel.add(panel, "SIGNUP");
    }

    private void initLobbyPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        JLabel label = new JLabel("--- Chat Lobby ---", JLabel.CENTER);
        label.setFont(new Font("Arial", Font.BOLD, 18));
        panel.add(label, BorderLayout.NORTH);

        roomListPanel = new JPanel();
        roomListPanel.setLayout(new BoxLayout(roomListPanel, BoxLayout.Y_AXIS));
        JScrollPane scrollPane = new JScrollPane(roomListPanel);
        panel.add(scrollPane, BorderLayout.CENTER);

        JButton btnCreate = new JButton("Create New Room");
        btnCreate.addActionListener(e -> {
            String name = JOptionPane.showInputDialog(this, "Room Name:");
            if (name != null && !name.trim().isEmpty()) {
                currentRoomName = name;
                roomTitleLabel.setText("Room: " + name);
                chatArea.setText("");
                out.println("CREATE_ROOM:" + name);
                cardLayout.show(mainPanel, "CHAT");
            }
        });
        panel.add(btnCreate, BorderLayout.SOUTH);

        mainPanel.add(panel, "LOBBY");
    }

    private void initChatPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        roomTitleLabel = new JLabel("Room", JLabel.CENTER);
        panel.add(roomTitleLabel, BorderLayout.NORTH);

        chatArea = new JTextArea();
        chatArea.setEditable(false);
        panel.add(new JScrollPane(chatArea), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        chatInput = new JTextField();
        JButton btnSend = new JButton("Send");
        JButton btnLeave = new JButton("Leave");

        bottom.add(chatInput, BorderLayout.CENTER);
        bottom.add(btnSend, BorderLayout.EAST);
        bottom.add(btnLeave, BorderLayout.WEST);
        panel.add(bottom, BorderLayout.SOUTH);

        ActionListener sendAction = e -> {
            String text = chatInput.getText();
            if (!text.isEmpty()) {
                out.println("CHAT:" + text);
                chatInput.setText("");
            }
        };

        chatInput.addActionListener(sendAction);
        btnSend.addActionListener(sendAction);
        btnLeave.addActionListener(e -> {
            out.println("LEAVE_ROOM:dummy");
            cardLayout.show(mainPanel, "LOBBY");
        });

        mainPanel.add(panel, "CHAT");
    }

    private void updateRoomList(String data) {
        SwingUtilities.invokeLater(() -> {
            roomListPanel.removeAll();
            if (!data.isEmpty()) {
                String[] rooms = data.split(",");
                for (String r : rooms) {
                    JButton btn = new JButton("Join: " + r);
                    btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
                    btn.setAlignmentX(Component.CENTER_ALIGNMENT);
                    btn.addActionListener(e -> {
                        currentRoomName = r;
                        roomTitleLabel.setText("Room: " + r);
                        chatArea.setText("");
                        out.println("JOIN_ROOM:" + r);
                        cardLayout.show(mainPanel, "CHAT");
                    });
                    roomListPanel.add(btn);
                    roomListPanel.add(Box.createVerticalStrut(5));
                }
            }
            roomListPanel.revalidate();
            roomListPanel.repaint();
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new ChatClient().setVisible(true);
        });
    }
}