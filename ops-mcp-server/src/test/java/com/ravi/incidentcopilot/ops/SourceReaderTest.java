package com.ravi.incidentcopilot.ops;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.contracts.ServiceRegistry.Target;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SourceReaderTest {
    @Test void readsOnlyRegularFilesFromPinnedRevision() throws Exception {
        var t=new Target("search","prod","loki","example/search","src","a".repeat(40),true);
        var json=new ObjectMapper();
        var http=new ProviderHttp(json) {
            @Override com.fasterxml.jackson.databind.JsonNode read(String url,Map<String,String> headers,Object body) {
                String sha="b".repeat(40);
                if(url.endsWith("/git/trees/"+t.revision()+"?recursive=1"))
                    return json.valueToTree(Map.of("tree",java.util.List.of(
                        Map.of("path","src/X.java","sha",sha,"mode","100644","size",5),
                        Map.of("path","src/Y.java","sha",sha,"mode","120000","size",5))));
                assertThat(url).endsWith("/git/blobs/"+sha);
                return json.valueToTree(Map.of("content","aGVsbG8=","sha",sha,"encoding","base64"));
            }
        };
        var reader=new SourceReader(http,"");
        assertThat(reader.read(t,"code_read","src/X.java",1).toString()).contains("1 hello");
        for (String path:java.util.List.of("src/Y.java","src/../x.java","src/.env","src/secret.yml","other/Z.java"))
            assertThatThrownBy(()->reader.read(t,"code_read",path,1)).isInstanceOf(IllegalArgumentException.class);
    }
}
