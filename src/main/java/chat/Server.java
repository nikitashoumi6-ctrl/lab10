package chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Server {

    private static final Logger logger = LoggerFactory.getLogger(Server.class);
    private static final int PORT = 8080;

    private final ServerSocket serverSocket;
    private final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();

    public Server() throws IOException {
        serverSocket = new ServerSocket(PORT);
        logger.info("Сервер запущен на порту {}", PORT);
    }

    public void start() {
        while (true) {
            try {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket, this);
                new Thread(handler).start();
            } catch (IOException e) {
                logger.error("Ошибка при accept() клиента", e);
            }
        }
    }

    public void addClient(String nickname, ClientHandler handler) {
        clients.put(nickname, handler);
        logger.info("Пользователь подключился: {}", nickname);
    }

    public void removeClient(String nickname) {
        clients.remove(nickname);
        logger.info("Пользователь отключился: {}", nickname);
    }

    public void sendMessage(String from, String to, String text) {
        if ("ALL".equals(to)) {
            broadcast(from, text);
        } else {
            ClientHandler handler = clients.get(to);
            if (handler != null) {
                handler.send("[" + from + " → " + to + "]: " + text);
            }
        }
    }

    private void broadcast(String from, String text) {
        String formatted = "[" + from + " → ALL]: " + text;
        for (ClientHandler handler : clients.values()) {
            handler.send(formatted);
        }
    }

    public String[] getOnlineUsers() {
        return clients.keySet().toArray(new String[0]);
    }

    public static void main(String[] args) {
        try {
            new Server().start();
        } catch (IOException e) {
            logger.error("Не удалось запустить сервер", e);
        }
    }
}