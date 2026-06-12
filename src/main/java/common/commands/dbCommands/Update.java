package common.commands.dbCommands;

import common.MetaHashSet;
import common.commands.Command;
import common.stored.CArgs;
import common.stored.Request;
import common.stored.Response;
import common.stored.Route;

import java.util.Deque;
import java.util.Scanner;

public class Update implements Command {
    public Update() {}

    @Override
    public Response execute(Request request, MetaHashSet<Route> collection,
                            Scanner scanner, Deque<String> history,
                            DatabaseCommands dbCommands) {
        CArgs args = request.cArgs();
        Route newRoute = request.route();
        try {
            long id = Long.parseLong(args.group2()); // исправлено: Long.getLong → Long.parseLong
            if (dbCommands.updateById(id, newRoute, request.login())) {
                for (Route route : collection) {
                    if (route.getId() == (int) id) {
                        collection.remove(route);
                        newRoute.setId((int) id);
                        collection.add(newRoute);
                        return new Response("Успешно обновлено", true);
                    }
                }
                return new Response("Запись обновлена в БД, но не найдена в кэше", false);
            }
            return new Response("Ошибка при обновлении в БД (нет доступа или не существует)", false);
        } catch (Exception e) {
            return new Response(e.getMessage(), false);
        }
    }
}
