package nexus.model;

/** QUERY, APPLY e ROLLBACK podem ser executados; PLAN e EXPLAIN são só texto; SIMULATION nunca toca o aparelho. */
public enum PlanMode {
    QUERY, PLAN, SIMULATION, APPLY, ROLLBACK, EXPLAIN;
    public boolean executable() { return this != PLAN && this != EXPLAIN; }
}
