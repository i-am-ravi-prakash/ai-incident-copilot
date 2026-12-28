package com.ravi.incidentcopilot.ops;

import com.fasterxml.jackson.databind.JsonNode;
import com.ravi.incidentcopilot.contracts.Redact;
import com.ravi.incidentcopilot.contracts.ServiceRegistry.Target;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Only regular source blobs in the administrator's pinned tree are readable. */
@Component
class SourceReader {
    private final ProviderHttp http;
    private final Map<String,String> headers;

    SourceReader(ProviderHttp http,@Value("${COPILOT_GITHUB_TOKEN:}") String token) {
        this.http=http;
        this.headers=token.isBlank()? Map.of() : Map.of("Authorization","Bearer "+token);
    }

    private JsonNode get(Target t, String path) throws Exception {
        return http.read("https://api.github.com/repos/"+t.repository()+path,headers,null);
    }

    static boolean allowed(Target t, String path) {
        return path.length()<=240 && (t.root().isEmpty() || path.startsWith(t.root()+"/"))
                && path.matches("([a-zA-Z0-9_-][a-zA-Z0-9_.-]*/)*[a-zA-Z0-9_-][a-zA-Z0-9_.-]*\\.(java|kt|go|py|js|ts|tsx|rs|rb|cs|cpp|php|scala|sql|yaml|yml|properties)")
                && !path.toLowerCase(Locale.ROOT).matches(".*(secret|credential|password|private.key|keystore).*");
    }

    private Map<String,String> tree(Target t) throws Exception {
        if (t.logs().equals("fixture")) {
            return Map.of(t.root()+"/"+(t.revision().equals("fixture-catalog")?"Catalog":"Sender")+".java","fixture");
        }
        var response=get(t,"/git/trees/"+t.revision()+"?recursive=1");
        if (response.path("truncated").asBoolean() || !response.path("tree").isArray())
            throw new IllegalStateException("Incomplete tree");
        Map<String,String> files=new TreeMap<>();
        for (var item:response.path("tree")) {
            String path=item.path("path").asText(), sha=item.path("sha").asText();
            if (allowed(t,path) && item.path("mode").asText().matches("100(644|755)")
                    && item.path("size").asLong(Long.MAX_VALUE)<=160000 && sha.matches("[0-9a-f]{40}"))
                files.put(path,sha);
        }
        return files;
    }

    private String blob(Target t, String sha) throws Exception {
        if (t.logs().equals("fixture")) return t.revision().equals("fixture-catalog")
                ? "class Catalog {\n  String lookup(Item item) {\n    return item.name();\n  }\n}"
                : "class Sender {\n  void deliver() {\n    client.sendWithTimeout(200);\n  }\n}";
        var data=get(t,"/git/blobs/"+sha);
        if (!sha.equals(data.path("sha").asText()) || !"base64".equals(data.path("encoding").asText()))
            throw new IllegalStateException("Unexpected blob");
        return new String(Base64.getMimeDecoder().decode(data.get("content").asText()),StandardCharsets.UTF_8);
    }

    Object read(Target t, String tool, String query, int line) throws Exception {
        if (tool.equals("code_changes")) {
            if (t.logs().equals("fixture")) return List.of();
            var commit=get(t,"/commits/"+t.revision());
            if (!t.revision().equals(commit.path("sha").asText())) throw new IllegalStateException();
            List<Object> changes=new ArrayList<>();
            for (var f:commit.path("files")) {
                String name=f.path("filename").asText();
                if (allowed(t,name) && changes.size()<5 && !f.has("previous_filename"))
                    changes.add(Map.of("path",name,"patch",safe(f.path("patch").asText("Unavailable"),850)));
            }
            return changes;
        }
        var tree=tree(t);
        if (tool.equals("code_search"))
            return tree.keySet().stream().filter(p->p.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))
                    .limit(20).toList();
        if (!tool.equals("code_read") || !tree.containsKey(query)) throw new IllegalArgumentException();
        var lines=blob(t,tree.get(query)).lines().toList();
        var excerpt=new ArrayList<String>();
        for (int i=Math.max(1,line-5);i<=Math.min(lines.size(),line+10);i++)
            excerpt.add(i+" "+safe(lines.get(i-1),260));
        return Map.of("path",query,"lines",excerpt);
    }

    private static String safe(String text,int max) {
        return Redact.text(text.substring(0,Math.min(text.length(),max)));
    }
}
