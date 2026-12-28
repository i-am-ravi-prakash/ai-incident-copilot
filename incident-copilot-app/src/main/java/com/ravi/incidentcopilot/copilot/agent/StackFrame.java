package com.ravi.incidentcopilot.copilot.agent;

import java.util.Map;
import java.util.function.BiFunction;
import java.util.regex.Pattern;

record StackFrame(String file,int line) {
    private static final Pattern FRAME=Pattern.compile("([A-Za-z0-9_-]+[.][A-Za-z]+):([1-9][0-9]{0,4})\\b");

    static StackFrame first(Captured logs) {
        if (logs==null) return null;
        for(var row:logs.data().path("values")) {
            var match=FRAME.matcher(row.path("message").asText());
            if(match.find()) return new StackFrame(match.group(1),Integer.parseInt(match.group(2)));
        }
        return null;
    }

    boolean matches(String path) { return path.equals(file) || path.endsWith("/"+file); }

    static void capture(Captured logs, BiFunction<String,Map<String,Object>,Captured> tool) {
        var frame=first(logs);
        if(frame==null) return;
        var paths=tool.apply("code_search",Map.of("query",frame.file()));
        if(paths==null || paths.data().path("values").size()!=1) return;
        String path=paths.data().at("/values/0").asText();
        if(frame.matches(path)) tool.apply("code_read",Map.of("query",path,"line",frame.line()));
    }
}
