package com.ravi.incidentcopilot.contracts;

import java.util.*;

public enum InvestigationTool {
    ops_search_logs("Read recent logs. Optional query is a literal substring.",false,false),
    code_search("Find source paths by filename substring. Empty query lists paths.",false,false),
    code_read("Read a returned path in query, around the optional 1-based line.",true,true),
    ops_service_metrics("Read service health summaries within the incident window. No arguments.",false,false),
    ops_database_diagnostics("Read current PostgreSQL connection and lock wait counts. No arguments.",false,false),
    code_changes("Inspect changed source in the pinned revision.",false,false);

    public final String description;
    public final boolean required;
    private final boolean line;
    InvestigationTool(String description,boolean required,boolean line) {
        this.description=description;
        this.required=required;
        this.line=line;
    }
    public Map<String,Object> fields() {
        Map<String,Object> fields=new LinkedHashMap<>();
        if(this!=code_changes && this!=ops_database_diagnostics && this!=ops_service_metrics) fields.put("query",Map.of("type","string","maxLength",240));
        if(line) fields.put("line",Map.of("type","integer","minimum",1,"maximum",160000));
        return fields;
    }
    public void validate(Map<String,Object> input) {
        if (!fields().keySet().containsAll(input.keySet()) || !(input.getOrDefault("query","") instanceof String q)
            || q.length()>240 || required && q.isBlank() || !(input.getOrDefault("line",1) instanceof Integer n)
            || n<1 || n>160000) throw new IllegalArgumentException("Invalid tool arguments");
    }
}
