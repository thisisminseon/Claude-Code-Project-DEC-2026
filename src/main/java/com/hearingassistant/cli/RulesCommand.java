package com.hearingassistant.cli;

import java.io.PrintWriter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;

import com.hearingassistant.db.Database;
import com.hearingassistant.db.MigrationRunner;
import com.hearingassistant.domain.AmbiguityRule;
import com.hearingassistant.domain.Priority;
import com.hearingassistant.repository.PriorityRepository;
import com.hearingassistant.repository.RuleRepository;

import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/** Lists the enabled detection rules, grouped by category. */
@Command(name = "rules", mixinStandardHelpOptions = true,
        description = "登録されている検出ルール（有効なもの）を一覧表示します。")
public final class RulesCommand implements Callable<Integer> {

    private record Snapshot(List<AmbiguityRule> rules, Map<String, Priority> priorities) {
    }

    @Mixin
    DbOptions db;

    @Spec
    CommandSpec spec;

    @Override
    public Integer call() {
        PrintWriter out = spec.commandLine().getOut();
        try (Database database = db.open()) {
            new MigrationRunner(database).migrate();
            Snapshot snapshot = database.inTransaction(conn -> new Snapshot(
                    new RuleRepository(conn).findEnabled(),
                    new PriorityRepository(conn).findAll()));

            out.println("検出ルール一覧（" + snapshot.rules().size() + "件）");
            String currentCategory = null;
            for (AmbiguityRule rule : snapshot.rules()) {
                if (!Objects.equals(currentCategory, rule.categoryCode())) {
                    currentCategory = rule.categoryCode();
                    out.println();
                    out.println("■ " + rule.categoryNameJa());
                }
                String priority = snapshot.priorities().get(rule.priorityCode()).shortJa();
                out.println("  [" + priority + "] " + rule.code() + "：" + rule.descriptionJa());
                out.println("         パターン：" + rule.pattern());
            }
        }
        return 0;
    }
}
