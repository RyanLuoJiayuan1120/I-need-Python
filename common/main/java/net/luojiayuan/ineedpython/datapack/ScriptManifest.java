package net.luojiayuan.ineedpython.datapack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;

/** Parsed {@code data/<namespace>/python/scripts.json}. */
public final class ScriptManifest {

    private final List<String> order;

    private ScriptManifest(List<String> order) {
        this.order = order;
    }

    public static ScriptManifest parse(String json) {
        if (json == null || json.isBlank()) {
            return new ScriptManifest(List.of());
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                return new ScriptManifest(List.of());
            }
            List<String> order = new ArrayList<>();
            JsonElement orderEl = root.getAsJsonObject().get("order");
            if (orderEl != null && orderEl.isJsonArray()) {
                for (JsonElement element : orderEl.getAsJsonArray()) {
                    if (element != null && element.isJsonPrimitive()
                            && element.getAsJsonPrimitive().isString()) {
                        String value = element.getAsString();
                        if (value != null && !value.isBlank()) {
                            order.add(value);
                        }
                    }
                }
            }
            return new ScriptManifest(List.copyOf(order));
        } catch (Exception e) {
            return new ScriptManifest(List.of());
        }
    }

    public List<String> order() {
        return order;
    }
}
