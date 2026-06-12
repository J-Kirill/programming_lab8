package Client.gui;

import Client.TCPClient;
import Client.SSHTunnel;
import common.InvalidData;
import common.PasswordHasher;
import common.stored.CArgs;
import common.stored.Request;
import common.stored.Response;
import common.stored.Route;
import javafx.application.Platform;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * Сервис, работающий между GUI и сетевым клиентом.
 * Запускает фоновый поток, который каждые POLL_INTERVAL_SEC секунд
 * запрашивает «show» у сервера и оповещает подписчиков.
 */
public class ClientService {

    private static final int POLL_INTERVAL_SEC = 2;

    private final TCPClient  client;
    private final String     login;
    private final String     hashedPassword;

    private SSHTunnel tunnel = null; // закрывается при stop()
    private volatile List<Route>          lastRoutes  = new ArrayList<>();
    private final List<Consumer<List<Route>>> listeners   = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler  =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "route-poller");
                t.setDaemon(true);
                return t;
            });

    public ClientService(TCPClient client, String login, String hashedPassword) {
        this.client         = client;
        this.login          = login;
        this.hashedPassword = hashedPassword;
        startPolling();
    }

    // ── Поллинг ─────────────────────────────────────────────────────────────

    private void startPolling() {
        scheduler.scheduleAtFixedRate(this::poll, 0, POLL_INTERVAL_SEC, TimeUnit.SECONDS);
    }

    private void poll() {
        try {
            Response resp = sendRaw("show", null);
            if (resp.success() && resp.routes() != null) {
                lastRoutes = resp.routes();
                List<Route> snapshot = new ArrayList<>(lastRoutes);
                Platform.runLater(() -> listeners.forEach(l -> l.accept(snapshot)));
            }
        } catch (Exception ignored) { /* сервер временно недоступен */ }
    }

    // ── Отправка команд ──────────────────────────────────────────────────────

    /** Команда без объекта (info, history, remove_by_id 5, …). */
    public Response sendCommand(String commandLine) throws Exception {
        Response r = sendRaw(commandLine, null);
        triggerRefresh();
        return r;
    }

    /**
     * Команда с заранее собранным CArgs — используется когда аргумент содержит
     * символы вне [a-zA-Z0-9_] (например, путь к файлу со слэшами/точками),
     * которые CArgs.parse() не умеет парсить.
     */
    public Response sendCommandWithCArgs(CArgs cArgs, Route route) throws Exception {
        Request req = new Request(cArgs, route, login, hashedPassword);
        Response r  = client.sendRequest(req);
        triggerRefresh();
        return r;
    }

    /** Команда с объектом (add, update 5, add_if_max, remove_greater). */
    public Response sendCommandWithRoute(String commandLine, Route route) throws Exception {
        Response r = sendRaw(commandLine, route);
        triggerRefresh();
        return r;
    }

    /** Немедленный запрос show для обновления данных. */
    public void triggerRefresh() {
        scheduler.execute(this::poll);
    }

    private Response sendRaw(String commandLine, Route route) throws IOException, InvalidData {
        CArgs cArgs   = CArgs.parse(commandLine);
        Request req   = new Request(cArgs, route, login, hashedPassword);
        return client.sendRequest(req);
    }

    // ── Подписка ─────────────────────────────────────────────────────────────

    public void addRoutesListener(Consumer<List<Route>> listener) {
        listeners.add(listener);
    }

    public void removeRoutesListener(Consumer<List<Route>> listener) {
        listeners.remove(listener);
    }

    // ── Геттеры ──────────────────────────────────────────────────────────────

    public void        setTunnel(SSHTunnel t)  { this.tunnel = t; }
    public String      getLogin()        { return login; }
    public List<Route> getLastRoutes()   { return new ArrayList<>(lastRoutes); }

    // ── Завершение ───────────────────────────────────────────────────────────

    public void stop() {
        scheduler.shutdownNow();
        try { client.close(); } catch (IOException ignored) {}
        if (tunnel != null) tunnel.disconnect();
    }
}
