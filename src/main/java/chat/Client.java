package chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class Client {

    private static final String HOST = "localhost";
    private static final int PORT = 8080;

    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private Scanner scanner;
    private String nickname;
    private volatile boolean running = true;

    private volatile String[] lastUsers = new String[0];
    private volatile CountDownLatch usersLatch = new CountDownLatch(0);

    public void start() {
        scanner = new Scanner(System.in);

        System.out.print("Введите никнейм: ");
        nickname = scanner.nextLine().trim();
        if (nickname.isBlank()) {
            System.out.println("Никнейм не может быть пустым");
            return;
        }

        try {
            socket = new Socket(HOST, PORT);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new PrintWriter(socket.getOutputStream(), true);

            writer.println(nickname);

            Thread readerThread = new Thread(this::readMessages);
            readerThread.setDaemon(true);
            readerThread.start();

            sendMessages();
        } catch (IOException e) {
            System.out.println("Не удалось подключиться к серверу: " + e.getMessage());
        } finally {
            close();
        }
    }

    private void readMessages() {
        try {
            String line;
            while (running && (line = reader.readLine()) != null) {
                if (line.startsWith("USERS_LIST:")) {
                    String s = line.substring("USERS_LIST:".length());
                    lastUsers = s.isEmpty() ? new String[0] : s.split(",");
                    usersLatch.countDown();
                } else {
                    System.out.println(line);
                }
            }
        } catch (IOException e) {
            if (running) {
                System.out.println("Соединение разорвано");
            }
        }
    }

    private void sendMessages() {
        while (running) {
            System.out.println("\nТип сообщения: 1 — личное, 2 — широковещательное, 3 — выход");
            System.out.print("Ваш выбор: ");
            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1" -> sendPrivateMessage();
                case "2" -> sendBroadcastMessage();
                case "3" -> {
                    writer.println("DISCONNECT");
                    running = false;
                }
                default -> System.out.println("Неверный выбор");
            }
        }
    }

    private void sendPrivateMessage() {
        usersLatch = new CountDownLatch(1);
        writer.println("USERS");
        try {
            usersLatch.await(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }

        String[] users = lastUsers;
        if (users.length == 0) {
            System.out.println("Нет подключённых пользователей");
            return;
        }

        System.out.println("Подключённые пользователи:");
        for (int i = 0; i < users.length; i++) {
            System.out.println("  " + (i + 1) + ". " + users[i]);
        }

        System.out.print("Номер адресата: ");
        try {
            int idx = Integer.parseInt(scanner.nextLine().trim()) - 1;
            if (idx < 0 || idx >= users.length) {
                System.out.println("Неверный номер");
                return;
            }
            System.out.print("Текст сообщения: ");
            String text = scanner.nextLine();
            writer.println("MSG:" + users[idx] + ":" + text);
        } catch (NumberFormatException e) {
            System.out.println("Неверный номер");
        }
    }

    private void sendBroadcastMessage() {
        System.out.print("Текст сообщения: ");
        writer.println("BROADCAST:" + scanner.nextLine());
    }

    private void close() {
        running = false;
        try {
            if (reader != null) reader.close();
            if (writer != null) writer.close();
            if (socket != null && !socket.isClosed()) socket.close();
            if (scanner != null) scanner.close();
        } catch (IOException e) {
            System.out.println("Ошибка при закрытии: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        new Client().start();
    }
}