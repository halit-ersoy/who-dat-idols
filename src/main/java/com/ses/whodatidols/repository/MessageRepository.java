package com.ses.whodatidols.repository;

import com.ses.whodatidols.model.Message;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

@Repository
@SuppressWarnings({"SqlResolve", "SqlDialectInspection", "RedundantOrderingDirection", "unused"})
public class MessageRepository {

    private final JdbcTemplate jdbcTemplate;
    private static volatile boolean tablesEnsured = false;

    public MessageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private void ensureMessageTableExists() {
        if (tablesEnsured) return;
        synchronized (MessageRepository.class) {
            if (tablesEnsured) return;
            String sql = "IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'UserMessages') " +
                    "CREATE TABLE UserMessages (" +
                    "ID UNIQUEIDENTIFIER PRIMARY KEY DEFAULT NEWID()," +
                    "SenderID UNIQUEIDENTIFIER NOT NULL," +
                    "ReceiverID UNIQUEIDENTIFIER NOT NULL," +
                    "Content NVARCHAR(MAX) NOT NULL," +
                    "Timestamp DATETIME DEFAULT GETUTCDATE()," +
                    "IsRead BIT DEFAULT 0," +
                    "IsDelivered BIT DEFAULT 0," +
                    "FOREIGN KEY (SenderID) REFERENCES Person(ID)," +
                    "FOREIGN KEY (ReceiverID) REFERENCES Person(ID)" +
                    ")";
            try {
                jdbcTemplate.execute(sql);
                jdbcTemplate.execute("IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('UserMessages') AND name = 'IsDelivered') "
                        + "BEGIN ALTER TABLE UserMessages ADD IsDelivered BIT DEFAULT 0; END");
                jdbcTemplate.execute("IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('UserMessages') AND name = 'MsgOrder') "
                        + "BEGIN ALTER TABLE UserMessages ADD MsgOrder BIGINT IDENTITY(1,1); END");

                jdbcTemplate.execute("""
                    IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'DeletedUserMessages')
                    CREATE TABLE DeletedUserMessages (
                        ID UNIQUEIDENTIFIER PRIMARY KEY DEFAULT NEWID(),
                        OriginalMessageID UNIQUEIDENTIFIER NOT NULL,
                        SenderID UNIQUEIDENTIFIER NOT NULL,
                        ReceiverID UNIQUEIDENTIFIER NOT NULL,
                        Content NVARCHAR(MAX) NOT NULL,
                        Timestamp DATETIME NOT NULL,
                        MsgOrder BIGINT NULL,
                        IsRead BIT NOT NULL DEFAULT 0,
                        IsDelivered BIT NOT NULL DEFAULT 0,
                        DeletedByUserID UNIQUEIDENTIFIER NULL,
                        DeletedByLabel NVARCHAR(100) NULL,
                        DeletedAt DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
                        DeleteScope NVARCHAR(24) NOT NULL DEFAULT 'USER'
                    );
                    IF NOT EXISTS (SELECT * FROM sys.indexes WHERE name = 'IX_DeletedUserMessages_Pair' AND object_id = OBJECT_ID('DeletedUserMessages'))
                    CREATE NONCLUSTERED INDEX IX_DeletedUserMessages_Pair ON DeletedUserMessages(SenderID, ReceiverID, DeletedAt DESC);
                """);

                jdbcTemplate.execute("""
                    IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'UserDeletedConversations')
                    CREATE TABLE UserDeletedConversations (
                        UserID UNIQUEIDENTIFIER NOT NULL,
                        OtherUserID UNIQUEIDENTIFIER NOT NULL,
                        DeletedAt DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
                        DeletedBeforeOrder BIGINT NOT NULL DEFAULT 0,
                        PRIMARY KEY (UserID, OtherUserID)
                    );
                """);
                tablesEnsured = true;
            } catch (Exception e) {
                System.err.println("Error ensuring message tables: " + e.getMessage());
            }
        }
    }

    private void ensureUserBlocksTableExists() {
        String sql = "IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'UserBlocks') " +
                "CREATE TABLE UserBlocks (" +
                "BlockerID UNIQUEIDENTIFIER NOT NULL," +
                "BlockedID UNIQUEIDENTIFIER NOT NULL," +
                "CreatedAt DATETIME DEFAULT GETUTCDATE()," +
                "PRIMARY KEY (BlockerID, BlockedID), " +
                "FOREIGN KEY (BlockerID) REFERENCES Person(ID)," +
                "FOREIGN KEY (BlockedID) REFERENCES Person(ID)" +
                ")";
        try {
            jdbcTemplate.execute(sql);
        } catch (Exception e) {
            System.err.println("Error creating UserBlocks table: " + e.getMessage());
        }
    }

    private void ensureUserReportsTableExists() {
        String sql = "IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'UserReports') " +
                "CREATE TABLE UserReports (" +
                "ID UNIQUEIDENTIFIER PRIMARY KEY DEFAULT NEWID()," +
                "ReporterID UNIQUEIDENTIFIER NOT NULL," +
                "ReportedID UNIQUEIDENTIFIER NOT NULL," +
                "Reason NVARCHAR(255) NOT NULL," +
                "ContentContext NVARCHAR(MAX)," +
                "CreatedAt DATETIME DEFAULT GETUTCDATE()," +
                "IsResolved BIT DEFAULT 0," +
                "FOREIGN KEY (ReporterID) REFERENCES Person(ID)," +
                "FOREIGN KEY (ReportedID) REFERENCES Person(ID)" +
                ")";
        try {
            jdbcTemplate.execute(sql);
        } catch (Exception e) {
            System.err.println("Error creating UserReports table: " + e.getMessage());
        }
    }

    public Message sendMessage(UUID senderId, UUID receiverId, String content) {
        ensureMessageTableExists();
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        Long msgOrder = null;
        try {
            String sql = "INSERT INTO UserMessages (ID, SenderID, ReceiverID, Content, Timestamp) OUTPUT INSERTED.MsgOrder VALUES (?, ?, ?, ?, ?)";
            msgOrder = jdbcTemplate.queryForObject(sql, Long.class, id, senderId, receiverId, content, java.sql.Timestamp.from(now));
        } catch (Exception e) {
            String fallbackSql = "INSERT INTO UserMessages (ID, SenderID, ReceiverID, Content, Timestamp) VALUES (?, ?, ?, ?, ?)";
            jdbcTemplate.update(fallbackSql, id, senderId, receiverId, content, java.sql.Timestamp.from(now));
        }

        Message m = new Message();
        m.setId(id);
        m.setSenderId(senderId);
        m.setReceiverId(receiverId);
        m.setContent(content);
        m.setTimestamp(now);
        m.setMsgOrder(msgOrder);
        m.setRead(false);
        m.setDelivered(false);
        return m;
    }

    public List<Message> getChatHistory(UUID user1, UUID user2) {
        ensureMessageTableExists();
        String sql = "SELECT m.ID, m.SenderID, m.ReceiverID, m.Content, m.Timestamp, m.MsgOrder, m.IsRead, m.IsDelivered, " +
                "p1.nickname as SenderNickname, p2.nickname as ReceiverNickname, p1.role as SenderRole, p2.role as ReceiverRole, " +
                "p1.isVerified as SenderVerified, p2.isVerified as ReceiverVerified, " +
                "ISNULL(p1.isBanned, 0) as SenderBanned, ISNULL(p2.isBanned, 0) as ReceiverBanned, " +
                "ISNULL(p1.isDeleted, 0) as SenderDeleted, ISNULL(p2.isDeleted, 0) as ReceiverDeleted " +
                "FROM UserMessages m " +
                "JOIN Person p1 ON m.SenderID = p1.ID " +
                "JOIN Person p2 ON m.ReceiverID = p2.ID " +
                "LEFT JOIN UserDeletedConversations dc ON dc.UserID = ? AND dc.OtherUserID = ? " +
                "WHERE ((m.SenderID = ? AND m.ReceiverID = ?) OR (m.SenderID = ? AND m.ReceiverID = ?)) " +
                "AND (dc.UserID IS NULL OR COALESCE(m.MsgOrder, 0) > dc.DeletedBeforeOrder) " +
                "ORDER BY COALESCE(m.MsgOrder, 0) ASC, m.Timestamp ASC";

        return jdbcTemplate.query(sql, (rs, rowNum) -> mapMessage(rs), user1, user2, user1, user2, user2, user1);
    }

    public List<Message> getChatHistoryForAdmin(UUID user1, UUID user2) {
        ensureMessageTableExists();
        String sql = "SELECT m.ID, m.SenderID, m.ReceiverID, m.Content, m.Timestamp, m.MsgOrder, m.IsRead, m.IsDelivered, " +
                "p1.nickname as SenderNickname, p2.nickname as ReceiverNickname, p1.role as SenderRole, p2.role as ReceiverRole, " +
                "p1.isVerified as SenderVerified, p2.isVerified as ReceiverVerified, " +
                "ISNULL(p1.isBanned, 0) as SenderBanned, ISNULL(p2.isBanned, 0) as ReceiverBanned, " +
                "ISNULL(p1.isDeleted, 0) as SenderDeleted, ISNULL(p2.isDeleted, 0) as ReceiverDeleted " +
                "FROM UserMessages m " +
                "JOIN Person p1 ON m.SenderID = p1.ID " +
                "JOIN Person p2 ON m.ReceiverID = p2.ID " +
                "WHERE (m.SenderID = ? AND m.ReceiverID = ?) OR (m.SenderID = ? AND m.ReceiverID = ?) " +
                "ORDER BY COALESCE(m.MsgOrder, 0) ASC, m.Timestamp ASC";

        return jdbcTemplate.query(sql, (rs, rowNum) -> mapMessage(rs), user1, user2, user2, user1);
    }

    public List<Message> getConversationList(UUID userId) {
        ensureMessageTableExists();
        String sqlServerPart = "SELECT ID, SenderID, ReceiverID, Content, Timestamp, MsgOrder, IsRead, IsDelivered, SenderNickname, ReceiverNickname, SenderRole, ReceiverRole, SenderVerified, ReceiverVerified, SenderBanned, ReceiverBanned, SenderDeleted, ReceiverDeleted FROM ("
                + "  SELECT m.ID, m.SenderID, m.ReceiverID, m.Content, m.Timestamp, m.MsgOrder, m.IsRead, m.IsDelivered, "
                + "  p1.nickname as SenderNickname, p2.nickname as ReceiverNickname, p1.role as SenderRole, p2.role as ReceiverRole, "
                + "  p1.isVerified as SenderVerified, p2.isVerified as ReceiverVerified, "
                + "  ISNULL(p1.isBanned, 0) as SenderBanned, ISNULL(p2.isBanned, 0) as ReceiverBanned, "
                + "  ISNULL(p1.isDeleted, 0) as SenderDeleted, ISNULL(p2.isDeleted, 0) as ReceiverDeleted, "
                + "  ROW_NUMBER() OVER (PARTITION BY CASE WHEN m.SenderID < m.ReceiverID THEN CAST(m.SenderID AS VARCHAR(36)) + CAST(m.ReceiverID AS VARCHAR(36)) ELSE CAST(m.ReceiverID AS VARCHAR(36)) + CAST(m.SenderID AS VARCHAR(36)) END ORDER BY COALESCE(m.MsgOrder, 0) DESC, m.Timestamp DESC) as RowNum "
                + "  FROM UserMessages m "
                + "  JOIN Person p1 ON m.SenderID = p1.ID "
                + "  JOIN Person p2 ON m.ReceiverID = p2.ID "
                + "  LEFT JOIN UserDeletedConversations dc ON dc.UserID = ? AND dc.OtherUserID = CASE WHEN m.SenderID = ? THEN m.ReceiverID ELSE m.SenderID END "
                + "  WHERE (m.SenderID = ? OR m.ReceiverID = ?) "
                + "  AND (dc.UserID IS NULL OR COALESCE(m.MsgOrder, 0) > dc.DeletedBeforeOrder)"
                + ") x WHERE RowNum = 1 ORDER BY COALESCE(MsgOrder, 0) DESC, Timestamp DESC";

        return jdbcTemplate.query(sqlServerPart, (rs, rowNum) -> mapMessage(rs), userId, userId, userId, userId);
    }

    public int deleteConversationForUser(UUID myId, String myNickname, UUID otherId) {
        ensureMessageTableExists();
        String safeLabel = (myNickname == null || myNickname.isBlank()) ? "USER" : myNickname.trim();
        if (safeLabel.length() > 100) safeLabel = safeLabel.substring(0, 100);

        Long maxOrder = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(COALESCE(MsgOrder, 0)), 0) FROM UserMessages " +
                        "WHERE (SenderID = ? AND ReceiverID = ?) OR (SenderID = ? AND ReceiverID = ?)",
                Long.class, myId, otherId, otherId, myId);
        long cutoff = maxOrder != null ? maxOrder : 0L;

        // Archive messages into DeletedUserMessages (avoid duplicate archive copies of the exact same message by same user)
        int archived = jdbcTemplate.update("""
            INSERT INTO DeletedUserMessages
                (OriginalMessageID, SenderID, ReceiverID, Content, Timestamp, MsgOrder, IsRead, IsDelivered,
                 DeletedByUserID, DeletedByLabel, DeletedAt, DeleteScope)
            SELECT m.ID, m.SenderID, m.ReceiverID, m.Content, m.Timestamp, m.MsgOrder, m.IsRead, m.IsDelivered,
                   ?, ?, SYSUTCDATETIME(), 'USER'
            FROM UserMessages m
            LEFT JOIN UserDeletedConversations dc ON dc.UserID = ? AND dc.OtherUserID = ?
            WHERE ((m.SenderID = ? AND m.ReceiverID = ?) OR (m.SenderID = ? AND m.ReceiverID = ?))
              AND (dc.UserID IS NULL OR COALESCE(m.MsgOrder, 0) > dc.DeletedBeforeOrder)
              AND NOT EXISTS (
                  SELECT 1 FROM DeletedUserMessages d
                  WHERE d.OriginalMessageID = m.ID AND d.DeletedByUserID = ? AND d.DeleteScope = 'USER'
              )
        """, myId, safeLabel, myId, otherId, myId, otherId, otherId, myId, myId);

        // Hide messages up to current maxOrder for this user only
        jdbcTemplate.update("""
            UPDATE UserDeletedConversations
            SET DeletedAt = SYSUTCDATETIME(), DeletedBeforeOrder = ?
            WHERE UserID = ? AND OtherUserID = ?;
            IF @@ROWCOUNT = 0
            BEGIN
                INSERT INTO UserDeletedConversations (UserID, OtherUserID, DeletedAt, DeletedBeforeOrder)
                VALUES (?, ?, SYSUTCDATETIME(), ?);
            END
        """, cutoff, myId, otherId, myId, otherId, cutoff);

        return archived;
    }

    public List<Map<String, Object>> getDeletedConversations() {
        ensureMessageTableExists();
        String sql = """
            SELECT User1Id, User2Id, User1Nickname, User2Nickname,
                   User1Banned, User2Banned,
                   DeletedByLabel, DeleteScope, MsgCount, LastContent, LastTimestamp, DeletedAt
            FROM (
                SELECT
                    CASE WHEN d.SenderID < d.ReceiverID THEN d.SenderID ELSE d.ReceiverID END AS User1Id,
                    CASE WHEN d.SenderID < d.ReceiverID THEN d.ReceiverID ELSE d.SenderID END AS User2Id,
                    CASE WHEN d.SenderID < d.ReceiverID THEN p1.nickname ELSE p2.nickname END AS User1Nickname,
                    CASE WHEN d.SenderID < d.ReceiverID THEN p2.nickname ELSE p1.nickname END AS User2Nickname,
                    CASE WHEN d.SenderID < d.ReceiverID THEN ISNULL(p1.isBanned, 0) ELSE ISNULL(p2.isBanned, 0) END AS User1Banned,
                    CASE WHEN d.SenderID < d.ReceiverID THEN ISNULL(p2.isBanned, 0) ELSE ISNULL(p1.isBanned, 0) END AS User2Banned,
                    ISNULL(d.DeletedByLabel, 'Bilinmiyor') AS DeletedByLabel,
                    d.DeleteScope,
                    COUNT(*) OVER (PARTITION BY
                        CASE WHEN d.SenderID < d.ReceiverID THEN d.SenderID ELSE d.ReceiverID END,
                        CASE WHEN d.SenderID < d.ReceiverID THEN d.ReceiverID ELSE d.SenderID END,
                        ISNULL(d.DeletedByLabel, 'Bilinmiyor'),
                        d.DeleteScope
                    ) AS MsgCount,
                    d.Content AS LastContent,
                    d.Timestamp AS LastTimestamp,
                    MAX(d.DeletedAt) OVER (PARTITION BY
                        CASE WHEN d.SenderID < d.ReceiverID THEN d.SenderID ELSE d.ReceiverID END,
                        CASE WHEN d.SenderID < d.ReceiverID THEN d.ReceiverID ELSE d.SenderID END,
                        ISNULL(d.DeletedByLabel, 'Bilinmiyor'),
                        d.DeleteScope
                    ) AS DeletedAt,
                    ROW_NUMBER() OVER (PARTITION BY
                        CASE WHEN d.SenderID < d.ReceiverID THEN d.SenderID ELSE d.ReceiverID END,
                        CASE WHEN d.SenderID < d.ReceiverID THEN d.ReceiverID ELSE d.SenderID END,
                        ISNULL(d.DeletedByLabel, 'Bilinmiyor'),
                        d.DeleteScope
                        ORDER BY COALESCE(d.MsgOrder, 0) DESC, d.Timestamp DESC
                    ) AS RowNum
                FROM DeletedUserMessages d
                JOIN Person p1 ON d.SenderID = p1.ID
                JOIN Person p2 ON d.ReceiverID = p2.ID
            ) t
            WHERE RowNum = 1
            ORDER BY DeletedAt DESC, LastTimestamp DESC
        """;
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("user1Id", rs.getString("User1Id"));
            m.put("user2Id", rs.getString("User2Id"));
            m.put("user1Nickname", rs.getString("User1Nickname"));
            m.put("user2Nickname", rs.getString("User2Nickname"));
            m.put("user1Banned", rs.getBoolean("User1Banned"));
            m.put("user2Banned", rs.getBoolean("User2Banned"));
            m.put("deletedByLabel", rs.getString("DeletedByLabel"));
            m.put("deleteScope", rs.getString("DeleteScope"));
            m.put("msgCount", rs.getInt("MsgCount"));
            m.put("lastContent", rs.getString("LastContent"));
            java.sql.Timestamp lastTs = rs.getTimestamp("LastTimestamp");
            m.put("lastTimestamp", lastTs != null ? lastTs.toInstant() : null);
            java.sql.Timestamp delTs = rs.getTimestamp("DeletedAt");
            m.put("deletedAt", delTs != null ? delTs.toInstant() : null);
            return m;
        });
    }

    public List<Map<String, Object>> getDeletedChatHistory(UUID user1, UUID user2, String deletedByLabel, String deleteScope) {
        ensureMessageTableExists();
        String sql = """
            SELECT d.OriginalMessageID, d.SenderID, d.ReceiverID, d.Content, d.Timestamp, d.MsgOrder,
                   d.IsRead, d.DeletedByLabel, d.DeleteScope, d.DeletedAt,
                   p1.nickname AS SenderNickname, p2.nickname AS ReceiverNickname,
                   ISNULL(p1.isBanned, 0) AS SenderBanned, ISNULL(p2.isBanned, 0) AS ReceiverBanned
            FROM DeletedUserMessages d
            JOIN Person p1 ON d.SenderID = p1.ID
            JOIN Person p2 ON d.ReceiverID = p2.ID
            WHERE ((d.SenderID = ? AND d.ReceiverID = ?) OR (d.SenderID = ? AND d.ReceiverID = ?))
              AND (? = '' OR ISNULL(d.DeletedByLabel, 'Bilinmiyor') = ?)
              AND (? = '' OR d.DeleteScope = ?)
            ORDER BY COALESCE(d.MsgOrder, 0) ASC, d.Timestamp ASC
        """;
        String by = deletedByLabel == null ? "" : deletedByLabel.trim();
        String sc = deleteScope == null ? "" : deleteScope.trim();
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getString("OriginalMessageID"));
            m.put("senderId", rs.getString("SenderID"));
            m.put("receiverId", rs.getString("ReceiverID"));
            m.put("senderNickname", rs.getString("SenderNickname"));
            m.put("receiverNickname", rs.getString("ReceiverNickname"));
            m.put("senderBanned", rs.getBoolean("SenderBanned"));
            m.put("receiverBanned", rs.getBoolean("ReceiverBanned"));
            m.put("content", rs.getString("Content"));
            m.put("isRead", rs.getBoolean("IsRead"));
            m.put("deletedByLabel", rs.getString("DeletedByLabel"));
            m.put("deleteScope", rs.getString("DeleteScope"));
            java.sql.Timestamp ts = rs.getTimestamp("Timestamp");
            m.put("timestamp", ts != null ? ts.toInstant() : null);
            java.sql.Timestamp delTs = rs.getTimestamp("DeletedAt");
            m.put("deletedAt", delTs != null ? delTs.toInstant() : null);
            return m;
        }, user1, user2, user2, user1, by, by, sc, sc);
    }

    public void markAsRead(UUID senderId, UUID receiverId) {
        ensureMessageTableExists();
        String sql = "UPDATE UserMessages SET IsRead = 1, IsDelivered = 1 WHERE SenderID = ? AND ReceiverID = ? AND IsRead = 0";
        jdbcTemplate.update(sql, senderId, receiverId);
    }

    public void markAsDelivered(UUID receiverId) {
        ensureMessageTableExists();
        String sql = "UPDATE UserMessages SET IsDelivered = 1 WHERE ReceiverID = ? AND IsDelivered = 0";
        jdbcTemplate.update(sql, receiverId);
    }

    public List<Message> getAllConversations() {
        ensureMessageTableExists();
        String sql = "SELECT ID, SenderID, ReceiverID, Content, Timestamp, MsgOrder, IsRead, IsDelivered, SenderNickname, ReceiverNickname, SenderRole, ReceiverRole, SenderVerified, ReceiverVerified, SenderBanned, ReceiverBanned, SenderDeleted, ReceiverDeleted FROM ("
                + "  SELECT m.ID, m.SenderID, m.ReceiverID, m.Content, m.Timestamp, m.MsgOrder, m.IsRead, m.IsDelivered, "
                + "  p1.nickname as SenderNickname, p2.nickname as ReceiverNickname, p1.role as SenderRole, p2.role as ReceiverRole, "
                + "  p1.isVerified as SenderVerified, p2.isVerified as ReceiverVerified, "
                + "  ISNULL(p1.isBanned, 0) as SenderBanned, ISNULL(p2.isBanned, 0) as ReceiverBanned, "
                + "  ISNULL(p1.isDeleted, 0) as SenderDeleted, ISNULL(p2.isDeleted, 0) as ReceiverDeleted, "
                + "  ROW_NUMBER() OVER (PARTITION BY CASE WHEN m.SenderID < m.ReceiverID THEN CAST(m.SenderID AS VARCHAR(36)) + CAST(m.ReceiverID AS VARCHAR(36)) ELSE CAST(m.ReceiverID AS VARCHAR(36)) + CAST(m.SenderID AS VARCHAR(36)) END ORDER BY COALESCE(m.MsgOrder, 0) DESC, m.Timestamp DESC) as RowNum "
                + "  FROM UserMessages m "
                + "  JOIN Person p1 ON m.SenderID = p1.ID "
                + "  JOIN Person p2 ON m.ReceiverID = p2.ID "
                + ") x WHERE RowNum = 1 ORDER BY COALESCE(MsgOrder, 0) DESC, Timestamp DESC";

        return jdbcTemplate.query(sql, (rs, rowNum) -> mapMessage(rs));
    }

    private Message mapMessage(java.sql.ResultSet rs) throws java.sql.SQLException {
        Message m = new Message();
        m.setId(UUID.fromString(rs.getString("ID")));
        m.setSenderId(UUID.fromString(rs.getString("SenderID")));
        m.setReceiverId(UUID.fromString(rs.getString("ReceiverID")));
        m.setContent(rs.getString("Content"));
        java.sql.Timestamp ts = rs.getTimestamp("Timestamp");
        if (ts != null) m.setTimestamp(ts.toInstant());
        try {
            long order = rs.getLong("MsgOrder");
            if (!rs.wasNull()) m.setMsgOrder(order);
        } catch (Exception ignored) {}
        m.setRead(rs.getBoolean("IsRead"));
        m.setDelivered(rs.getBoolean("IsDelivered"));
        m.setSenderNickname(rs.getString("SenderNickname"));
        m.setReceiverNickname(rs.getString("ReceiverNickname"));
        m.setSenderRole(rs.getString("SenderRole"));
        m.setReceiverRole(rs.getString("ReceiverRole"));
        m.setSenderVerified(rs.getBoolean("SenderVerified"));
        m.setReceiverVerified(rs.getBoolean("ReceiverVerified"));
        m.setSenderBanned(rs.getBoolean("SenderBanned"));
        m.setReceiverBanned(rs.getBoolean("ReceiverBanned"));
        m.setSenderDeleted(rs.getBoolean("SenderDeleted"));
        m.setReceiverDeleted(rs.getBoolean("ReceiverDeleted"));
        return m;
    }

    public boolean isBlocked(UUID u1, UUID u2) {
        ensureUserBlocksTableExists();
        String sql = "SELECT COUNT(*) FROM UserBlocks WHERE (BlockerID = ? AND BlockedID = ?) OR (BlockerID = ? AND BlockedID = ?)";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, u1, u2, u2, u1);
        return count != null && count > 0;
    }

    public boolean isBlockedByMe(UUID me, UUID them) {
        ensureUserBlocksTableExists();
        String sql = "SELECT COUNT(*) FROM UserBlocks WHERE BlockerID = ? AND BlockedID = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, me, them);
        return count != null && count > 0;
    }

    public void blockUser(UUID blockerId, UUID blockedId) {
        ensureUserBlocksTableExists();
        String sql = "IF NOT EXISTS (SELECT * FROM UserBlocks WHERE BlockerID = ? AND BlockedID = ?) " +
                "INSERT INTO UserBlocks (BlockerID, BlockedID, CreatedAt) VALUES (?, ?, ?)";
        jdbcTemplate.update(sql, blockerId, blockedId, blockerId, blockedId, java.sql.Timestamp.from(Instant.now()));
    }

    public void unblockUser(UUID blockerId, UUID blockedId) {
        ensureUserBlocksTableExists();
        String sql = "DELETE FROM UserBlocks WHERE BlockerID = ? AND BlockedID = ?";
        jdbcTemplate.update(sql, blockerId, blockedId);
    }

    public void reportUser(UUID reporterId, UUID reportedId, String reason, String context) {
        ensureUserReportsTableExists();
        String sql = "INSERT INTO UserReports (ReporterID, ReportedID, Reason, ContentContext, CreatedAt) VALUES (?, ?, ?, ?, ?)";
        jdbcTemplate.update(sql, reporterId, reportedId, reason, context, java.sql.Timestamp.from(Instant.now()));
    }

    public List<Map<String, Object>> getAllReports() {
        ensureUserReportsTableExists();
        String sql = "SELECT r.*, p1.nickname as ReporterNickname, p2.nickname as ReportedNickname " +
                "FROM UserReports r " +
                "JOIN Person p1 ON r.ReporterID = p1.ID " +
                "JOIN Person p2 ON r.ReportedID = p2.ID " +
                "WHERE r.IsResolved = 0 " +
                "ORDER BY r.CreatedAt DESC";
        return jdbcTemplate.queryForList(sql);
    }

    public void resolveReport(UUID reportId) {
        ensureUserReportsTableExists();
        jdbcTemplate.update("UPDATE UserReports SET IsResolved = 1 WHERE ID = ?", reportId);
    }
}
