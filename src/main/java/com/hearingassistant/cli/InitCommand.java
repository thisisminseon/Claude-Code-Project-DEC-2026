package com.hearingassistant.cli;

import java.io.PrintWriter;
import java.util.List;
import java.util.concurrent.Callable;

import com.hearingassistant.db.Database;
import com.hearingassistant.db.MigrationRunner;

import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/** Creates the database and applies pending migrations. Safe to run repeatedly. */
@Command(name = "init", mixinStandardHelpOptions = true,
        description = "データベースを作成し、未適用のマイグレーションを適用します（何度実行しても安全です）。")
public final class InitCommand implements Callable<Integer> {

    @Mixin
    DbOptions db;

    @Spec
    CommandSpec spec;

    @Override
    public Integer call() {
        PrintWriter out = spec.commandLine().getOut();
        try (Database database = db.open()) {
            MigrationRunner runner = new MigrationRunner(database);
            List<String> applied = runner.migrate();
            if (applied.isEmpty()) {
                out.println("データベースは最新の状態です。");
            } else {
                out.println("マイグレーションを適用しました：");
                applied.forEach(script -> out.println("  - " + script));
            }
            out.println("スキーマバージョン：V" + runner.currentVersion());
            out.println("データベース　　　：" + db.path());
        }
        return 0;
    }
}
