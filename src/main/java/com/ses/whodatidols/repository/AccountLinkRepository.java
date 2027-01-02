package com.ses.whodatidols.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Repository
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class AccountLinkRepository {

    public record AccessLogEntry(
            UUID userId,
            String nickname,
            String email,
            String fullName,
            String role,
            boolean isBanned,
            String banReason,
            boolean isDeleted,
            String ipAddress,
            String platform,
            String eventType,
            String userAgentHash,
            String deviceSummary,
            String deviceToken,
            Instant firstSeenAt,
            Instant lastSeenAt,
            int hitCount
    ) {
    }

    public record LinkDecision(
            UUID userA,
            UUID userB,
            String status,
            String note,
            String decidedBy,
            Instant decidedAt
    ) {
    }

    private final JdbcTemplate jdbcTemplate;
    private static volatile boolean schemaEnsured = false;

    @Autowired
    public AccountLinkRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        ensureSchema();
    }

    public void ensureSchema() {
        if (schemaEnsured) return;
        synchronized (AccountLinkRepository.class) {
            if (schemaEnsured) return;
            try {
                jdbcTemplate.execute("""
                    IF NOT EXISTS (SELECT * FROM sys.objects WHERE object_id = OBJECT_ID(N'[WhoDatIdols].[dbo].[UserAccessLog]') AND type in (N'U'))
                    BEGIN
                        CREATE TABLE [WhoDatIdols].[dbo].[UserAccessLog] (
                            [ID] UNIQUEIDENTIFIER NOT NULL DEFAULT NEWID() PRIMARY KEY,
                            [UserId] UNIQUEIDENTIFIER NOT NULL,
                            [IpAddress] NVARCHAR(64) NOT NULL,
                            [Platform] NVARCHAR(32) NOT NULL DEFAULT 'whodatidols',
                            [EventType] NVARCHAR(32) NOT NULL DEFAULT 'ACTIVITY',
                            [UserAgentHash] NVARCHAR(64) NOT NULL DEFAULT '',
                            [DeviceSummary] NVARCHAR(120) NULL,
                            [DeviceToken] NVARCHAR(64) NOT NULL DEFAULT '',
                            [FirstSeenAt] DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
                            [LastSeenAt] DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
                            [HitCount] INT NOT NULL DEFAULT 1,
                            CONSTRAINT [FK_UserAccessLog_Person] FOREIGN KEY ([UserId]) REFERENCES [WhoDatIdols].[dbo].[Person]([ID]) ON DELETE CASCADE
                        );
                        CREATE NONCLUSTERED INDEX [IX_UserAccessLog_IpAddress] ON [WhoDatIdols].[dbo].[UserAccessLog]([IpAddress], [UserId]);
                        CREATE NONCLUSTERED INDEX [IX_UserAccessLog_UserId] ON [WhoDatIdols].[dbo].[UserAccessLog]([UserId], [LastSeenAt] DESC);
                        CREATE NONCLUSTERED INDEX [IX_UserAccessLog_DeviceToken] ON [WhoDatIdols].[dbo].[UserAccessLog]([DeviceToken], [UserId]) WHERE [DeviceToken] <> '';
                    END
                """);

                jdbcTemplate.execute("""
                    IF NOT EXISTS (SELECT * FROM sys.objects WHERE object_id = OBJECT_ID(N'[WhoDatIdols].[dbo].[AccountLinkDecision]') AND type in (N'U'))
                    BEGIN
                        CREATE TABLE [WhoDatIdols].[dbo].[AccountLinkDecision] (
                            [ID] UNIQUEIDENTIFIER NOT NULL DEFAULT NEWID() PRIMARY KEY,
                            [UserA] UNIQUEIDENTIFIER NOT NULL,
                            [UserB] UNIQUEIDENTIFIER NOT NULL,
                            [Status] NVARCHAR(24) NOT NULL,
                            [Note] NVARCHAR(500) NULL,
                            [DecidedBy] NVARCHAR(100) NULL,
                            [DecidedAt] DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
                            CONSTRAINT [UQ_AccountLinkDecision_Pair] UNIQUE ([UserA], [UserB])
                        );
                    END
                """);

                schemaEnsured = true;
            } catch (Exception e) {
                System.err.println("AccountLinkRepository.ensureSchema warning: " + e.getMessage());
            }
        }
    }

    public void recordAccess(UUID userId,
                             String ipAddress,
                             String platform,
                             String eventType,
                             String userAgentHash,
                             String deviceSummary,
                             String deviceToken) {
        if (userId == null || ipAddress == null || ipAddress.isBlank()) {
            return;
        }
        ensureSchema();
        String safePlatform = (platform == null || platform.isBlank()) ? "whodatidols" : platform.trim().toLowerCase();
        String safeEvent = (eventType == null || eventType.isBlank()) ? "ACTIVITY" : eventType.trim().toUpperCase();
        String safeUa = userAgentHash == null ? "" : userAgentHash;
        String safeSummary = deviceSummary == null ? "" : (deviceSummary.length() > 120 ? deviceSummary.substring(0, 120) : deviceSummary);
        String safeDevice = deviceToken == null ? "" : (deviceToken.length() > 64 ? deviceToken.substring(0, 64) : deviceToken);

        String upsertSql = """
            UPDATE [WhoDatIdols].[dbo].[UserAccessLog]
            SET LastSeenAt = SYSUTCDATETIME(),
                HitCount = HitCount + 1,
                DeviceSummary = CASE WHEN ? <> '' THEN ? ELSE DeviceSummary END,
                EventType = CASE WHEN EventType = 'ACTIVITY' AND ? <> 'ACTIVITY' THEN ? ELSE EventType END
            WHERE UserId = ? AND IpAddress = ? AND Platform = ? AND UserAgentHash = ? AND DeviceToken = ?;

            IF @@ROWCOUNT = 0
            BEGIN
                INSERT INTO [WhoDatIdols].[dbo].[UserAccessLog]
                    (UserId, IpAddress, Platform, EventType, UserAgentHash, DeviceSummary, DeviceToken, FirstSeenAt, LastSeenAt, HitCount)
                VALUES
                    (?, ?, ?, ?, ?, ?, ?, SYSUTCDATETIME(), SYSUTCDATETIME(), 1);
            END
        """;

        jdbcTemplate.update(upsertSql,
                safeSummary, safeSummary, safeEvent, safeEvent,
                userId, ipAddress, safePlatform, safeUa, safeDevice,
                userId, ipAddress, safePlatform, safeEvent, safeUa, safeSummary, safeDevice);
    }

    public List<AccessLogEntry> findAllAccessLogs(int lookbackDays) {
        ensureSchema();
        int days = Math.max(7, Math.min(365, lookbackDays));
        String sql = """
            SELECT l.UserId,
                   p.nickname,
                   p.email,
                   LTRIM(RTRIM(ISNULL(p.name, '') + ' ' + ISNULL(p.surname, ''))) AS fullName,
                   ISNULL(p.role, 'USER') AS role,
                   ISNULL(p.isBanned, 0) AS isBanned,
                   p.banReason,
                   ISNULL(p.isDeleted, 0) AS isDeleted,
                   l.IpAddress,
                   l.Platform,
                   l.EventType,
                   ISNULL(l.UserAgentHash, '') AS UserAgentHash,
                   ISNULL(l.DeviceSummary, '') AS DeviceSummary,
                   ISNULL(l.DeviceToken, '') AS DeviceToken,
                   l.FirstSeenAt,
                   l.LastSeenAt,
                   l.HitCount
            FROM [WhoDatIdols].[dbo].[UserAccessLog] l
            INNER JOIN [WhoDatIdols].[dbo].[Person] p ON p.ID = l.UserId
            WHERE l.LastSeenAt >= DATEADD(DAY, -?, SYSUTCDATETIME())
            ORDER BY l.LastSeenAt DESC
        """;
        return jdbcTemplate.query(sql, (rs, rowNum) -> mapEntry(rs), days);
    }

    public List<AccessLogEntry> findAccessLogsByUser(UUID userId) {
        ensureSchema();
        String sql = """
            SELECT l.UserId,
                   p.nickname,
                   p.email,
                   LTRIM(RTRIM(ISNULL(p.name, '') + ' ' + ISNULL(p.surname, ''))) AS fullName,
                   ISNULL(p.role, 'USER') AS role,
                   ISNULL(p.isBanned, 0) AS isBanned,
                   p.banReason,
                   ISNULL(p.isDeleted, 0) AS isDeleted,
                   l.IpAddress,
                   l.Platform,
                   l.EventType,
                   ISNULL(l.UserAgentHash, '') AS UserAgentHash,
                   ISNULL(l.DeviceSummary, '') AS DeviceSummary,
                   ISNULL(l.DeviceToken, '') AS DeviceToken,
                   l.FirstSeenAt,
                   l.LastSeenAt,
                   l.HitCount
            FROM [WhoDatIdols].[dbo].[UserAccessLog] l
            INNER JOIN [WhoDatIdols].[dbo].[Person] p ON p.ID = l.UserId
            WHERE l.UserId = ?
            ORDER BY l.LastSeenAt DESC
        """;
        return jdbcTemplate.query(sql, (rs, rowNum) -> mapEntry(rs), userId);
    }

    public Map<String, LinkDecision> findAllDecisions() {
        ensureSchema();
        String sql = """
            SELECT UserA, UserB, Status, Note, DecidedBy, DecidedAt
            FROM [WhoDatIdols].[dbo].[AccountLinkDecision]
        """;
        Map<String, LinkDecision> map = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            UUID a = UUID.fromString(rs.getString("UserA"));
            UUID b = UUID.fromString(rs.getString("UserB"));
            Timestamp ts = rs.getTimestamp("DecidedAt");
            LinkDecision d = new LinkDecision(
                    a, b,
                    rs.getString("Status"),
                    rs.getString("Note"),
                    rs.getString("DecidedBy"),
                    ts != null ? ts.toInstant() : null
            );
            map.put(pairKey(a, b), d);
        });
        return map;
    }

    public void saveDecision(UUID user1, UUID user2, String status, String note, String decidedBy) {
        ensureSchema();
        UUID[] sorted = canonicalPair(user1, user2);
        String safeNote = note == null ? null : (note.length() > 500 ? note.substring(0, 500) : note.trim());
        String safeBy = decidedBy == null ? "admin" : (decidedBy.length() > 100 ? decidedBy.substring(0, 100) : decidedBy);
        String sql = """
            UPDATE [WhoDatIdols].[dbo].[AccountLinkDecision]
            SET Status = ?, Note = ?, DecidedBy = ?, DecidedAt = SYSUTCDATETIME()
            WHERE UserA = ? AND UserB = ?;

            IF @@ROWCOUNT = 0
            BEGIN
                INSERT INTO [WhoDatIdols].[dbo].[AccountLinkDecision] (UserA, UserB, Status, Note, DecidedBy, DecidedAt)
                VALUES (?, ?, ?, ?, ?, SYSUTCDATETIME());
            END
        """;
        jdbcTemplate.update(sql, status, safeNote, safeBy, sorted[0], sorted[1],
                sorted[0], sorted[1], status, safeNote, safeBy);
    }

    public void deleteDecision(UUID user1, UUID user2) {
        ensureSchema();
        UUID[] sorted = canonicalPair(user1, user2);
        jdbcTemplate.update(
                "DELETE FROM [WhoDatIdols].[dbo].[AccountLinkDecision] WHERE UserA = ? AND UserB = ?",
                sorted[0], sorted[1]);
    }

    public static UUID[] canonicalPair(UUID a, UUID b) {
        return a.toString().compareToIgnoreCase(b.toString()) <= 0 ? new UUID[]{a, b} : new UUID[]{b, a};
    }

    public static String pairKey(UUID a, UUID b) {
        UUID[] sorted = canonicalPair(a, b);
        return sorted[0].toString().toLowerCase() + "|" + sorted[1].toString().toLowerCase();
    }

    private AccessLogEntry mapEntry(java.sql.ResultSet rs) throws java.sql.SQLException {
        Timestamp first = rs.getTimestamp("FirstSeenAt");
        Timestamp last = rs.getTimestamp("LastSeenAt");
        return new AccessLogEntry(
                UUID.fromString(rs.getString("UserId")),
                rs.getString("nickname"),
                rs.getString("email"),
                rs.getString("fullName"),
                rs.getString("role"),
                rs.getBoolean("isBanned"),
                rs.getString("banReason"),
                rs.getBoolean("isDeleted"),
                rs.getString("IpAddress"),
                rs.getString("Platform"),
                rs.getString("EventType"),
                rs.getString("UserAgentHash"),
                rs.getString("DeviceSummary"),
                rs.getString("DeviceToken"),
                first != null ? first.toInstant() : null,
                last != null ? last.toInstant() : null,
                rs.getInt("HitCount")
        );
    }
}
