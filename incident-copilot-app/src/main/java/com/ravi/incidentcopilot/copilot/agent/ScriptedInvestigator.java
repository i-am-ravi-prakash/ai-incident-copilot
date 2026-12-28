package com.ravi.incidentcopilot.copilot.agent;

import java.util.*;


final class ScriptedInvestigator {
    static final List<String> CHECKS = List.of("ops_search_logs","code_search","code_read","code_changes");
    static String query(Map<String,Captured> checks) {
        var logs=checks.get("ops_search_logs");
        if(logs==null) return "missing evidence";
        var text=logs.data().path("values").toString();
        if(text.contains("NullPointerException")) return "null reference missing item";
        if(text.contains("TimeoutException")) return "downstream deadline timeout";
        return "triage errors";
    }

    static Report report(Map<String,Captured> checks) {
        var logs=checks.get("ops_search_logs");
        var code=checks.get("code_read");
        var frame=StackFrame.first(logs);
        if(frame==null || code==null || !frame.matches(code.data().at("/values/path").asText()))
            return Report.insufficient("No unambiguous source match for the recorded stack frame.");
        var line=code.data().at("/values/lines");
        boolean found=false;
        for(var row:line) if(row.asText().startsWith(frame.line()+" ")) found=true;
        if(!found) return Report.insufficient("The cited line is unavailable in this revision.");
        String message=logs.data().path("values").toString();
        String diagnosis, advice;
        if(message.contains("NullPointerException") && !message.contains("TimeoutException")) {
            diagnosis="A missing value may have been dereferenced.";
            advice="Reproduce with missing input and check the caller's null handling.";
        } else if(message.contains("TimeoutException") && !message.contains("NullPointerException")) {
            diagnosis="The operation may have exceeded its deadline.";
            advice="Compare dependency latency with the configured deadline before changing retries.";
        } else return Report.insufficient("The scripted checks cannot distinguish these signals.");
        var ids=List.of(logs.id(),code.id());
        var knowledge=checks.get(AgentTools.KNOWLEDGE);
        String location=frame.file()+":"+frame.line();
        return new Report(1,diagnosis,List.of(new Report.Observation("Stack frame and source match at "+location,ids)),
            List.of(new Report.Hypothesis(diagnosis,Report.Support.WEAK,ids,List.of(),List.of("Runtime input"))),
            knowledge!=null && !knowledge.data().isEmpty()?List.of(knowledge.id()):List.of(),
            List.of(new Report.Action(advice,ids)),List.of("Verify the deployed revision and reproduce the failure."),
            Report.Disposition.ANALYSIS_COMPLETE);
    }
}
