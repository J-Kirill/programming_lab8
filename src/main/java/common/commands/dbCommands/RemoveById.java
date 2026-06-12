package common.commands.dbCommands;

import common.MetaHashSet;
import common.commands.Command;
import common.stored.CArgs;
import common.stored.Request;
import common.stored.Response;
import common.stored.Route;

import java.util.Deque;
import java.util.Scanner;

public class RemoveById implements Command {
    public RemoveById() {}

    @Override
    public Response execute(Request request, MetaHashSet<Route> collection,
                            Scanner scanner, Deque<String> history,
                            DatabaseCommands dbCommands) {
        CArgs args = request.cArgs();
        try {
            // Исправление: Long.getLong читает системное свойство (баг), нужен parseLong
            long id = Long.parseLong(args.group2());

            if (dbCommands.deleteById(id, request.login())) {
                // Исправление: удаляем и из in-memory коллекции сервера,
                // иначе команда show продолжает возвращать удалённый объект
                collection.stream()
                        .filter(r -> r.getId() == (int) id)
                        .findFirst()
                        .ifPresent(collection::remove);

                return new Response("Успешно удалено id=" + id, true);
            }
            return new Response("Ошибка: запись не найдена или нет доступа", false);
        } catch (NumberFormatException ex) {
            return new Response("Некорректный id: " + args.group2(), false);
        } catch (Exception ex) {
            return new Response(ex.getMessage(), false);
        }
    }
}
