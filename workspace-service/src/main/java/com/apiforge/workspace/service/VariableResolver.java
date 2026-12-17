package com.apiforge.workspace.service;

import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces {{name}} placeholders with the values of the selected environment. */
public final class VariableResolver {

    private static final Pattern VARIABLE = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.-]+)\\s*\\}\\}");

    private VariableResolver() {
    }

    /**
     * @param unresolved collects the names of variables that have no value (left untouched in the text)
     */
    public static String resolve(String text, Map<String, String> variables, Set<String> unresolved) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        Matcher m = VARIABLE.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = variables.get(m.group(1));
            if (value == null) {
                unresolved.add(m.group(1));
                m.appendReplacement(out, Matcher.quoteReplacement(m.group(0)));
            } else {
                m.appendReplacement(out, Matcher.quoteReplacement(value));
            }
        }
        m.appendTail(out);
        return out.toString();
    }
}
