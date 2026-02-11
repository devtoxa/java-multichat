import java.io.*;
import java.net.*;
import java.sql.*;
import java.util.*;
import java.util.List;

/**
 * ChatServer handles client connections, database authentication,
 * and manages chat rooms.
 */

// --- Database Configuration ---
class DBConfig {
    public static final String URL = "jdbc:mariadb://localhost:3306/chat_db";
    public static final String USER = "root"; // Update according to your environment
    public static final String PW = "1234"; // Update according to your environment
}

public class ChatServer {
    private static final int PORT = 9999;
    private static Map<String, List<ClientHandler>> rooms = new HashMap<>();
    private static List<ClientHandler> lobbyUsers = new ArrayList<>();

    public static void main(String[] args) {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("Chat Server started on port " + PORT);

            while (true) {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket);
                handler.start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static synchronized void broadcastRoomList() {
        String roomListData = "ROOM_LIST:" + String.join(",", rooms.keySet());
        for (ClientHandler user : lobbyUsers) {
            user.sendMessage(roomListData);
        }
    }

    public static synchronized void joinRoom(String roomName, ClientHandler user) {
        rooms.putIfAbsent(roomName, new ArrayList<>());
        rooms.get(roomName).add(user);
        broadcastToRoom(roomName, "[SYSTEM] " + user.getNickname() + " joined the room.");
    }

    public static synchronized void leaveRoom(String roomName, ClientHandler user) {
        if (rooms.containsKey(roomName)) {
            rooms.get(roomName).remove(user);
            broadcastToRoom(roomName, "[SYSTEM] " + user.getNickname() + " left the room.");
            if (rooms.get(roomName).isEmpty()) {
                rooms.remove(roomName);
                broadcastRoomList();
            }
        }
    }

    public static void broadcastToRoom(String roomName, String message) {
        List<ClientHandler> users = rooms.get(roomName);
        if (users != null) {
            for (ClientHandler u : users) {
                u.sendMessage("CHAT:" + message);
            }
        }
    }

    public static void addToLobby(ClientHandler user) {
        lobbyUsers.add(user);
        broadcastRoomList();
    }

    public static void removeFromLobby(ClientHandler user) {
        lobbyUsers.remove(user);
    }
}

class ClientHandler extends Thread {
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String userId;
    private String nickname;
    private String currentRoom;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    public String getNickname() { return nickname; }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            String line;
            while ((line = in.readLine()) != null) {
                String[] tokens = line.split(":", 3);
                String command = tokens[0];

                switch (command) {
                    case "LOGIN":
                        handleLogin(tokens[1], tokens[2]);
                        break;
                    case "SIGNUP":
                        handleSignup(tokens[1], tokens[2]);
                        break;
                    case "CREATE_ROOM":
                        this.currentRoom = tokens[1];
                        ChatServer.removeFromLobby(this);
                        ChatServer.joinRoom(currentRoom, this);
                        ChatServer.broadcastRoomList();
                        break;
                    case "JOIN_ROOM":
                        this.currentRoom = tokens[1];
                        ChatServer.removeFromLobby(this);
                        ChatServer.joinRoom(currentRoom, this);
                        break;
                    case "LEAVE_ROOM":
                        ChatServer.leaveRoom(currentRoom, this);
                        this.currentRoom = null;
                        ChatServer.addToLobby(this);
                        break;
                    case "CHAT":
                        if (currentRoom != null) {
                            ChatServer.broadcastToRoom(currentRoom, nickname + ": " + tokens[1]);
                        }
                        break;
                }
            }
        } catch (IOException e) {
            System.out.println("Client disconnected: " + nickname);
        } finally {
            if (currentRoom != null) ChatServer.leaveRoom(currentRoom, this);
            ChatServer.removeFromLobby(this);
            try { socket.close(); } catch (IOException e) {}
        }
    }

    private void handleLogin(String id, String pw) {
        try (Connection conn = DriverManager.getConnection(DBConfig.URL, DBConfig.USER, DBConfig.PW)) {
            String sql = "SELECT nickname FROM users WHERE id=? AND password=?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, id);
            pstmt.setString(2, pw);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                this.userId = id;
                this.nickname = rs.getString("nickname");
                sendMessage("LOGIN_SUCCESS:" + nickname);
                ChatServer.addToLobby(this);
            } else {
                sendMessage("LOGIN_FAIL:Invalid credentials");
            }
        } catch (SQLException e) {
            sendMessage("LOGIN_FAIL:DB Error");
            e.printStackTrace();
        }
    }

    private void handleSignup(String data, String dummy) {
        String[] info = data.split("/");
        try (Connection conn = DriverManager.getConnection(DBConfig.URL, DBConfig.USER, DBConfig.PW)) {
            String sql = "INSERT INTO users (id, password, nickname) VALUES (?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, info[0]);
            pstmt.setString(2, info[1]);
            pstmt.setString(3, info[2]);
            pstmt.executeUpdate();
            sendMessage("SIGNUP_SUCCESS:Account created");
        } catch (SQLException e) {
            sendMessage("SIGNUP_FAIL:ID already exists or DB Error");
        }
    }

    public void sendMessage(String msg) {
        out.println(msg);
    }
}