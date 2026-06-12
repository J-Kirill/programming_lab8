package common.stored;

import java.io.Serializable;
import java.util.List;

/**
 * Ответ сервера. Поле routes заполняется командой show и возвращает
 * список объектов для отображения в GUI-таблице.
 */
public class Response implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String  message;
    private final boolean success;
    private final List<Route> routes; // null для обычных команд

    /** Конструктор для обычных команд (без списка маршрутов). */
    public Response(String message, boolean success) {
        this(message, success, null);
    }

    /** Конструктор для команды show (со списком маршрутов). */
    public Response(String message, boolean success, List<Route> routes) {
        this.message = message;
        this.success = success;
        this.routes  = routes;
    }

    public String       message() { return message; }
    public Boolean      success() { return success; }
    public List<Route>  routes()  { return routes;  }
}
