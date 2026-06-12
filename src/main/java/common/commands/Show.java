package common.commands;

import common.commands.dbCommands.DatabaseCommands;
import common.MetaHashSet;
import common.stored.Request;
import common.stored.Response;
import common.stored.Route;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Scanner;

public class Show implements Command {
    public Show() {}

    /**
     * Не записываем show в историю: GUI вызывает её автоматически каждые 2 сек
     * для поллинга, и история засорялась бы одной командой.
     * Переопределение default-метода интерфейса не нарушает SOLID —
     * мы расширяем поведение, а не ломаем контракт.
     */
    @Override
    public Response historyExecute(Request request, MetaHashSet<Route> collection,
                                   Scanner scanner, Deque<String> history,
                                   DatabaseCommands dbCommands) throws Exception {
        return execute(request, collection, scanner, history, dbCommands);
    }

    @Override
    public Response execute(Request request, MetaHashSet<Route> collection,
                            Scanner scanner, Deque<String> history,
                            DatabaseCommands dbCommands) {
        try {
            List<Route> routes = new ArrayList<>(collection);
            return new Response("Коллекция содержит " + routes.size() + " маршрут(ов).", true, routes);
        } catch (Exception e) {
            return new Response(e.getMessage(), false);
        }
    }
}

