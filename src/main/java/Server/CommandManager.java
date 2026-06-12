package Server;

import common.MetaHashSet;
import common.PasswordHasher;
import common.commands.Command;
import common.commands.dbCommands.DatabaseCommands;
import common.stored.Request;
import common.stored.Response;
import common.stored.Route;

import java.sql.*;
import java.util.Deque;
import java.util.Scanner;

public class CommandManager {

    public static Response handle(Request request) throws Exception {
        // ── Регистрация нового пользователя через сеть ──────────────────────
        if (request.isRegister()) {
            try {
                boolean ok = registerUserFromNetwork(request.login(), request.password());
                return ok ? new Response("Регистрация успешна", true)
                          : new Response("Логин уже занят", false);
            } catch (SQLException e) {
                return new Response("Ошибка регистрации: " + e.getMessage(), false);
            }
        }

        // ── Проверка аутентификации ──────────────────────────────────────────
        try {
            if (!authenticate(request.login(), request.password())) {
                return new Response("Неверный логин или пароль", false);
            }
            // Пустой запрос — просто проверка логина (auth-пинг)
            if (request.cArgs() == null && request.route() == null) {
                return new Response("Аутентификация успешна", true);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return new Response("Ошибка БД при аутентификации: " + e.getMessage(), false);
        }

        // ── Выполнение команды ───────────────────────────────────────────────
        Command c = new Command() {
            @Override
            public Response execute(Request req, MetaHashSet<Route> col,
                                    Scanner sc, Deque<String> hist,
                                    DatabaseCommands db) {
                return null;
            }
        };
        return c.doCommand(request, ServerMain.collection, ServerMain.scanner,
                           ServerMain.history, DatabaseManager.getInstance());
    }

    // ── Регистрация через GUI-клиент (пароль уже захэширован на клиенте) ───
    public static boolean registerUserFromNetwork(String login, String hashedPassword)
            throws SQLException {
        String sql = "INSERT INTO users (login, password_hash) VALUES (?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, login);
            stmt.setString(2, hashedPassword); // хэш передаётся с клиента
            stmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            if (e.getSQLState().startsWith("23")) return false; // уникальность нарушена
            throw e;
        }
    }

    // ── Регистрация через консоль сервера (пароль в открытом виде) ─────────
    public static boolean registerUser(String login, String password) throws SQLException {
        return registerUserFromNetwork(login, PasswordHasher.hash(password));
    }

    public static boolean authenticate(String login, String password) throws SQLException {
        String sql = "SELECT password_hash FROM users WHERE login = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, login);
            ResultSet rs = stmt.executeQuery();
            if (!rs.next()) return false;
            return rs.getString("password_hash").equals(password);
        }
    }
}
