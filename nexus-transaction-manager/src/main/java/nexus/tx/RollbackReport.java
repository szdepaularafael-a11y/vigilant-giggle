package nexus.tx;

import java.util.List;

public record RollbackReport(String txId, Status status, List<String> lines) {
    public enum Status { ROLLED_BACK, INCOMPLETE, NOTHING_TO_ROLL_BACK, NOT_FOUND }
}
