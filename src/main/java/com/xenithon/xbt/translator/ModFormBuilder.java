package com.xenithon.xbt.translator;

import java.util.ArrayList;
import java.util.List;

public final class ModFormBuilder {
    public String buildList(String title, List<String> options) {
        StringBuilder json = new StringBuilder("{\"type\":\"form\",\"title\":\"")
            .append(escape(title)).append("\",\"buttons\":[");
        for (int i = 0; i < options.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"text\":\"").append(escape(options.get(i))).append("\"}");
        }
        return json.append("]}").toString();
    }

    public String buildModal(String title, String content, String confirm, String cancel) {
        return "{\"type\":\"modal\",\"title\":\"" + escape(title)
            + "\",\"content\":\"" + escape(content)
            + "\",\"button1\":\"" + escape(confirm)
            + "\",\"button2\":\"" + escape(cancel) + "\"}";
    }

    public String buildCustom(String title, List<Control> controls) {
        List<String> values = new ArrayList<>();
        for (Control control : controls) {
            values.add("{\"type\":\"" + escape(control.type())
                + "\",\"text\":\"" + escape(control.text()) + "\"}");
        }
        return "{\"type\":\"custom_form\",\"title\":\"" + escape(title)
            + "\",\"content\":[" + String.join(",", values) + "]}";
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public record Control(String type, String text) {
    }
}
