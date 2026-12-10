package nexus.audit;

import nexus.testkit.*;
import java.util.Map;

public class AuditLogTest {
    @Test void redactsSecretsInMessagesAndFields() {
        InMemoryAuditLog log = new InMemoryAuditLog();
        log.append("x", "conectando com token=abc123 e Bearer eyJhbGci.def", Map.of("password", "hunter2", "ok", "valor", "msg", "api_key: zzz"));
        AuditEntry e = log.entries().get(0);
        Assert.isFalse(e.message().contains("abc123") || e.message().contains("eyJhbGci"));
        Assert.eq("***", e.fields().get("password"));
        Assert.eq("valor", e.fields().get("ok"));
        Assert.isFalse(e.fields().get("msg").contains("zzz"));
        Assert.isFalse(log.toJsonLines().contains("hunter2"));
    }
    @Test void isAppendOnlyAndJsonIsEscaped() {
        InMemoryAuditLog log = new InMemoryAuditLog();
        log.append("e1", "linha \"1\"\nlinha 2");
        log.append("e2", "b");
        Assert.eq(2, log.entries().size());
        try { log.entries().clear(); Assert.fail("a lista devolvida deveria ser imutável"); } catch (UnsupportedOperationException ok) { }
        String j = log.toJsonLines();
        Assert.isTrue(j.contains("\\\"1\\\"") && j.contains("\\n"));
        Assert.eq(2, j.split("\n").length);
    }
}
