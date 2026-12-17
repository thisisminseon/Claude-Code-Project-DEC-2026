package com.hearingassistant.repository;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HexFormat;

import com.hearingassistant.domain.DocumentVersion;

/** Stores input documents and their content revisions. */
public final class DocumentRepository extends JdbcRepository {

    public DocumentRepository(Connection connection) {
        super(connection);
    }

    /**
     * Registers the content of a document.
     *
     * <p>A new version is created only when the content differs from the latest stored version,
     * so analysing the same file twice does not create duplicate revisions.
     */
    public DocumentVersion saveVersion(Path source, String content, Charset encoding) throws SQLException {
        String sourcePath = source.toAbsolutePath().normalize().toString();
        String title = source.getFileName().toString();
        long documentId = findOrCreateDocument(sourcePath, title);
        String hash = sha256(content);

        try (PreparedStatement ps = connection.prepareStatement("""
                SELECT id, version_no, content_hash FROM document_versions
                WHERE document_id = ? ORDER BY version_no DESC LIMIT 1""")) {
            ps.setLong(1, documentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getString("content_hash").equals(hash)) {
                    return new DocumentVersion(rs.getLong("id"), documentId, title,
                            rs.getInt("version_no"), hash, false);
                }
            }
        }

        int nextVersion = nextVersionNo(documentId);
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO document_versions (document_id, version_no, content, content_hash, source_encoding)
                VALUES (?, ?, ?, ?, ?)""")) {
            ps.setLong(1, documentId);
            ps.setInt(2, nextVersion);
            ps.setString(3, content);
            ps.setString(4, hash);
            ps.setString(5, encoding.name());
            ps.executeUpdate();
        }
        return new DocumentVersion(lastInsertId(), documentId, title, nextVersion, hash, true);
    }

    private long findOrCreateDocument(String sourcePath, String title) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id FROM documents WHERE source_path = ?")) {
            ps.setString(1, sourcePath);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("id");
                }
            }
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO documents (source_path, title) VALUES (?, ?)")) {
            ps.setString(1, sourcePath);
            ps.setString(2, title);
            ps.executeUpdate();
        }
        return lastInsertId();
    }

    private int nextVersionNo(long documentId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COALESCE(MAX(version_no), 0) + 1 FROM document_versions WHERE document_id = ?")) {
            ps.setLong(1, documentId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    static String sha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is mandatory on every Java platform, so this cannot happen.
            throw new IllegalStateException(e);
        }
    }
}
