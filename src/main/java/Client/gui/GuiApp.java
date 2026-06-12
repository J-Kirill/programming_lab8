package Client.gui;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

/**
 * Точка входа JavaFX-приложения.
 * Хранит ссылку на активный ClientService чтобы корректно
 * останавливать сетевые ресурсы при выходе и смене аккаунта.
 */
public class GuiApp extends Application {

    public  static Stage         primaryStage;
    private static ClientService currentService;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;

        // Гарантируем остановку при закрытии окна
        stage.setOnCloseRequest(e -> shutdownAndExit());

        new AuthWindow(stage).show();
    }

    // ── Переход к главному окну ───────────────────────────────────────────────

    public static void showMain(ClientService service) {
        currentService = service;
        Platform.runLater(() -> new MainWindow(primaryStage, service).show());
    }

    // ── Выход из аккаунта → назад к авторизации ───────────────────────────────

    public static void logout() {
        stopCurrentService();
        Platform.runLater(() -> new AuthWindow(primaryStage).show());
    }

    // ── Завершение приложения ─────────────────────────────────────────────────

    /** Закрывает сетевое соединение и завершает JVM. */
    public static void shutdownAndExit() {
        stopCurrentService();
        Platform.exit();
        System.exit(0);
    }

    private static void stopCurrentService() {
        if (currentService != null) {
            currentService.stop();
            currentService = null;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
