package com.hearingassistant.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.sqlite.SQLiteConfig;

/**
 * Thin wrapper around a single SQLite connection.
 *
 * <p>The CLI is single-threaded and short-lived, so one connection per command is enough.
 * All writes should go through {@link #inTransaction(SqlWork)}.
 */
public final class Database implements AutoCloseable {

    private static final int BUSY_TIMEOUT_MILLIS = 5_000;

    private final Connection connection;

    private Database(Connection connection) {
        this.connection = connection;
    }

    /** Opens a file-based database, creating the parent folder if it does not exist. */
    public static Database open(Path file) {
        Path absolute = file.toAbsolutePath().normalize();
        try {
            Path parent = absolute.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new DataAccessException("データベースの保存先フォルダを作成できませんでした：" + parent(absolute), e);
        }
        return connect("jdbc:sqlite:" + absolute);
    }

    /** Opens a private in-memory database. Mainly used by tests. */
    public static Database inMemory() {
        return connect("jdbc:sqlite::memory:");
    }

    private static Database connect(String url) {
        SQLiteConfig config = new SQLiteConfig();
        // SQLite ignores foreign keys unless they are enabled on each connection.
        config.enforceForeignKeys(true);
        config.setBusyTimeout(BUSY_TIMEOUT_MILLIS);
        try {
            return new Database(DriverManager.getConnection(url, config.toProperties()));
        } catch (SQLException e) {
            throw new DataAccessException("データベースに接続できませんでした：" + url, e);
        }
    }

    private static Path parent(Path path) {
        return path.getParent() != null ? path.getParent() : path;
    }

    /**
     * Runs the given work in a transaction. Commits on success, rolls back on any exception.
     *
     * @return the value returned by the work
     */
    public <T> T inTransaction(SqlWork<T> work) {
        try {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                T result = work.execute(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new DataAccessException("データベースの処理に失敗しました：" + e.getMessage(), e);
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new DataAccessException("データベースの切断に失敗しました。", e);
        }
    }
}
