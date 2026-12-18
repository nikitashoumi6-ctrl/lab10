package chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class ClientHandler implements Runnable {

    private static final Logger logger = LoggerFactory.getLogger(ClientHandler.class);

    private final Socket socket;
    private final Server server;
    private BufferedReader reader;
    private PrintWriter writer;
    private String nickname;

    public ClientHandler(Socket socket, Server server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new PrintWriter(socket.getOutputStream(), true);

            nickname = reader.readLine();
            if (nickname == null || nickname.isBlank()) {
                send("[SERVER → " + nickname + "]: Некорректный никнейм");
                socket.close();
                return;
            }

            server.addClient(nickname, this);
            send("[SERVER → " + nickname + "]: Вы подключились как " + nickname);

            String line;
            while ((line = reader.readLine()) != null) {
                processMessage(line);
            }
        } catch (IOException e) {
            logger.warn("Разрыв соединения с клиентом {}", nickname, e);
        } finally {
            cleanup();
        }
    }

    private void processMessage(String line) {
        if (line.startsWith("USERS")) {
            String[] users = server.getOnlineUsers();
            send("USERS_LIST:" + String.join(",", users));
        } else if (line.startsWith("MSG:")) {
            int firstColon = line.indexOf(':');
            int secondColon = line.indexOf(':', firstColon + 1);
            if (secondColon == -1) {
                send("[SERVER → " + nickname + "]: Некорректный формат сообщения");
                logger.warn("Некорректный формат личного сообщения от {}", nickname);
                return;
            }
            String to = line.substring(firstColon + 1, secondColon);
            String text = line.substring(secondColon + 1);
            logger.info("Личное сообщение: отправитель={}, получатель={}, текст={}", nickname, to, text);
            server.sendMessage(nickname, to, text);
        } else if (line.startsWith("BROADCAST:")) {
            String text = line.substring("BROADCAST:".length());
            logger.info("Широковещательное сообщение: отправитель={}, текст={}", nickname, text);
            server.sendMessage(nickname, "ALL", text);
        } else if (line.equals("DISCONNECT")) {
            send("[SERVER → " + nickname + "]: Отключение...");
            logger.info("Клиент {} запросил отключение", nickname);
            try {
                socket.close();
            } catch (IOException e) {
                logger.error("Ошибка при закрытии сокета клиента {}", nickname, e);
            }
        } else {
            send("[SERVER → " + nickname + "]: Неизвестная команда");
            logger.warn("Неизвестная команда от {}: {}", nickname, line);
        }
    }

    public synchronized void send(String message) {
        if (writer != null) {
            writer.println(message);
            writer.flush();
        }
    }

    private void cleanup() {
        if (nickname != null) {
            server.removeClient(nickname);
        }
        try {
            if (reader != null) reader.close();
            if (writer != null) writer.close();
            if (!socket.isClosed()) socket.close();
        } catch (IOException e) {
            logger.error("Ошибка при освобождении ресурсов клиента {}", nickname, e);
        }
    }
}