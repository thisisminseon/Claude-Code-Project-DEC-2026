package com.hearingassistant.db;

import java.sql.Connection;
import java.sql.SQLException;

/** A unit of JDBC work executed by {@link Database#inTransaction(SqlWork)}. */
@FunctionalInterface
public interface SqlWork<T> {

    T execute(Connection connection) throws SQLException;
}
