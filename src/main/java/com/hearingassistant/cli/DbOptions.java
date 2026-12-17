package com.hearingassistant.cli;

import java.nio.file.Path;

import com.hearingassistant.db.Database;

import picocli.CommandLine.Option;

/** Shared --db option, mixed into every command that touches the database. */
public final class DbOptions {

    @Option(names = "--db", paramLabel = "<パス>", defaultValue = "data/hearing.db",
            description = "SQLiteデータベースファイルのパス（既定：${DEFAULT-VALUE}）")
    Path dbPath;

    Database open() {
        return Database.open(dbPath);
    }

    Path path() {
        return dbPath.toAbsolutePath().normalize();
    }
}
