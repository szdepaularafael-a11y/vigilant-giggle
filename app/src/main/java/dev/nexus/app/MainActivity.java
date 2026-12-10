package dev.nexus.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.*;
import java.time.Duration;
import java.util.List;
import nexus.audit.InMemoryAuditLog;
import nexus.compiler.*;
import nexus.compiler.Compiler;
import nexus.intent.*;
import nexus.model.CapabilitySnapshot;
import nexus.runtime.*;
import nexus.tx.TransactionManager;

public class MainActivity extends Activity {
    private static final TransactionManager TX = new TransactionManager();
    private static final InMemoryAuditLog AUDIT = new InMemoryAuditLog();
    private final Compiler compiler = new Compiler();
    private final RuleBasedIntentEngine intent = new RuleBasedIntentEngine();
    private EditText input;
    private TextView output;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#16161D"));
        root.setPadding(32, 48, 32, 32);
        TextView title = new TextView(this);
        title.setText("NEXUS — Brevent 2.0 (núcleo)");
        title.setTextColor(Color.parseColor("#B388FF")); title.setTextSize(20);
        root.addView(title);
        input = new EditText(this);
        input.setHint("NEXUS inspect device   |   ou descreva em português");
        input.setHintTextColor(Color.GRAY); input.setTextColor(Color.WHITE);
        input.setText("NEXUS inspect capabilities");
        root.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout row = new LinearLayout(this);
        row.addView(button("Validar", v -> validate()));
        row.addView(button("Executar (leitura)", v -> execute()));
        root.addView(row);
        output = new TextView(this);
        output.setTextColor(Color.parseColor("#E0E0E0")); output.setTypeface(Typeface.MONOSPACE); output.setTextSize(12);
        output.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this); sv.addView(output);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        output.setText("Validar: compila e mostra o plano (nunca executa).\nExecutar: roda só consultas de leitura reais; nada que altere o aparelho existe nesta versão.\n");
    }

    private Button button(String t, android.view.View.OnClickListener l) {
        Button x = new Button(this); x.setText(t); x.setOnClickListener(l); return x;
    }

    private boolean isNcl(String s) { return s.trim().regionMatches(true, 0, "nexus", 0, 5); }

    private void validate() {
        String text = input.getText().toString();
        CapabilitySnapshot snap = AndroidProbe.probe(this);
        StringBuilder sb = new StringBuilder();
        if (isNcl(text)) sb.append(compiler.compile(text, snap).render());
        else {
            IntentProposal p = intent.interpret(text);
            sb.append("Proposta da IA (nada foi executado):\n").append(p.rationalePt()).append("\n\n");
            for (String c : p.commands()) { sb.append("> ").append(c).append('\n').append(compiler.compile(c, snap).render()).append('\n'); }
            for (String q : p.questions()) sb.append("? ").append(q).append('\n');
            for (String r : p.reviewQueue()) sb.append("[fila de revisão] ").append(r).append('\n');
        }
        output.setText(sb.toString());
    }

    private void execute() {
        String text = input.getText().toString();
        if (!isNcl(text)) { output.setText("Execução só aceita comandos NEXUS. Use Validar para ver o que a IA propõe."); return; }
        CapabilitySnapshot snap = AndroidProbe.probe(this);
        CompilationResult cr = compiler.compile(text, snap);
        StringBuilder sb = new StringBuilder();
        ExecutionEngine engine = new ExecutionEngine(Catalog.defaultCatalog(),
                List.of(new AndroidAdapters.Diagnostic(this, snap), new AndroidAdapters.Display_(this)),
                TX, AUDIT, plan -> false /* nenhuma confirmação é dada nesta versão */, Duration.ofSeconds(5));
        for (CommandResult r : cr.commands()) {
            if (r.plan() == null) { for (nexus.model.Diagnostic d : r.diagnostics()) sb.append(d.render()).append('\n'); continue; }
            ExecutionReport rep = engine.run(r.plan(), CancelToken.none());
            sb.append(rep.status()).append(": ").append(rep.messagePt()).append('\n');
            for (StepResult s : rep.steps()) sb.append("• ").append(s.operationId()).append(" [").append(s.status()).append("]\n").append(s.detail()).append('\n');
        }
        for (nexus.model.Diagnostic d : cr.diagnostics()) if (d.isError() && cr.commands().isEmpty()) sb.append(d.render()).append('\n');
        output.setText(sb.length() == 0 ? "Nada a executar." : sb.toString());
    }
}
