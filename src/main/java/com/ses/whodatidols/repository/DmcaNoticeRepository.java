package com.ses.whodatidols.repository;

import com.ses.whodatidols.model.DmcaNotice;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Repository
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class DmcaNoticeRepository {

    private static final Logger logger = LoggerFactory.getLogger(DmcaNoticeRepository.class);
    private final JdbcTemplate jdbcTemplate;

    public DmcaNoticeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void init() {
        try {
            String sql = """
                    IF NOT EXISTS (SELECT * FROM sys.objects WHERE object_id = OBJECT_ID(N'[dbo].[DmcaNotices]') AND type in (N'U'))
                    BEGIN
                        CREATE TABLE [dbo].[DmcaNotices] (
                            [ID] UNIQUEIDENTIFIER PRIMARY KEY DEFAULT NEWID(),
                            [site] NVARCHAR(32) NOT NULL DEFAULT 'whodatidols',
                            [referenceId] NVARCHAR(100) NULL,
                            [lumenId] NVARCHAR(40) NULL,
                            [lumenUrl] NVARCHAR(500) NULL,
                            [affectedUrl] NVARCHAR(1000) NOT NULL,
                            [claimDateText] NVARCHAR(120) NULL,
                            [claimant] NVARCHAR(300) NULL,
                            [claimDescription] NVARCHAR(MAX) NULL,
                            [sourceAccount] NVARCHAR(80) NULL,
                            [sourceEmail] NVARCHAR(150) NULL,
                            [mailSubject] NVARCHAR(500) NULL,
                            [fakeScore] INT NOT NULL DEFAULT 0,
                            [fakeReasons] NVARCHAR(1000) NULL,
                            [riskLevel] NVARCHAR(20) NOT NULL DEFAULT 'SENSITIVE',
                            [status] NVARCHAR(32) NOT NULL DEFAULT 'NEW',
                            [approvalStatus] NVARCHAR(32) NOT NULL DEFAULT 'PENDING_APPROVAL',
                            [preparedDefenseText] NVARCHAR(MAX) NULL,
                            [preparedEmailSubject] NVARCHAR(300) NULL,
                            [preparedEmailBody] NVARCHAR(MAX) NULL,
                            [appealMethod] NVARCHAR(32) NOT NULL DEFAULT 'NONE',
                            [appealedAt] DATETIME2 NULL,
                            [deadlineAt] DATETIME2 NULL,
                            [notes] NVARCHAR(MAX) NULL,
                            [rawContentHash] NVARCHAR(64) NULL,
                            [createdAt] DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
                            [updatedAt] DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
                        );
                    END
                    IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID(N'[dbo].[DmcaNotices]') AND name = 'approvalStatus')
                        ALTER TABLE [dbo].[DmcaNotices] ADD [approvalStatus] NVARCHAR(32) NOT NULL DEFAULT 'PENDING_APPROVAL';
                    IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID(N'[dbo].[DmcaNotices]') AND name = 'preparedDefenseText')
                        ALTER TABLE [dbo].[DmcaNotices] ADD [preparedDefenseText] NVARCHAR(MAX) NULL;
                    IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID(N'[dbo].[DmcaNotices]') AND name = 'preparedEmailSubject')
                        ALTER TABLE [dbo].[DmcaNotices] ADD [preparedEmailSubject] NVARCHAR(300) NULL;
                    IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID(N'[dbo].[DmcaNotices]') AND name = 'preparedEmailBody')
                        ALTER TABLE [dbo].[DmcaNotices] ADD [preparedEmailBody] NVARCHAR(MAX) NULL;
                    IF NOT EXISTS (SELECT * FROM sys.indexes WHERE name = 'idx_dmca_site_status_created' AND object_id = OBJECT_ID('DmcaNotices'))
                    BEGIN
                        CREATE NONCLUSTERED INDEX idx_dmca_site_status_created ON [dbo].[DmcaNotices]([site], [status], [createdAt] DESC);
                    END
                    IF NOT EXISTS (SELECT * FROM sys.indexes WHERE name = 'idx_dmca_ref_lumen' AND object_id = OBJECT_ID('DmcaNotices'))
                    BEGIN
                        CREATE NONCLUSTERED INDEX idx_dmca_ref_lumen ON [dbo].[DmcaNotices]([referenceId], [lumenId]);
                    END
                    """;
            jdbcTemplate.execute(sql);
            logger.info("DmcaNotices table and draft/approval columns verified/created successfully.");
        } catch (Exception e) {
            logger.error("Error creating DmcaNotices table", e);
        }
    }

    public boolean existsDuplicate(String referenceId, String lumenId, String affectedUrl, String rawContentHash) {
        String cleanUrl = affectedUrl != null ? affectedUrl.trim() : "";
        if (referenceId != null && !referenceId.isBlank() && !cleanUrl.isBlank()) {
            Integer cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM DmcaNotices WHERE referenceId = ? AND LOWER(affectedUrl) = LOWER(?)",
                    Integer.class, referenceId.trim(), cleanUrl);
            if (cnt != null && cnt > 0) return true;
        }
        if (lumenId != null && !lumenId.isBlank() && !cleanUrl.isBlank()) {
            Integer cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM DmcaNotices WHERE lumenId = ? AND LOWER(affectedUrl) = LOWER(?)",
                    Integer.class, lumenId.trim(), cleanUrl);
            if (cnt != null && cnt > 0) return true;
        }
        if (rawContentHash != null && !rawContentHash.isBlank() && !cleanUrl.isBlank()) {
            Integer cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM DmcaNotices WHERE rawContentHash = ? AND LOWER(affectedUrl) = LOWER(?)",
                    Integer.class, rawContentHash.trim(), cleanUrl);
            return cnt != null && cnt > 0;
        }
        return false;
    }

    public void save(DmcaNotice n) {
        if (n.getId() == null) {
            n.setId(UUID.randomUUID());
        }
        if (n.getApprovalStatus() == null || n.getApprovalStatus().isBlank()) {
            n.setApprovalStatus("PENDING_APPROVAL");
        }
        Instant now = Instant.now();
        if (n.getCreatedAt() == null) n.setCreatedAt(now);
        n.setUpdatedAt(now);

        String sql = """
                INSERT INTO DmcaNotices (
                    ID, site, referenceId, lumenId, lumenUrl, affectedUrl,
                    claimDateText, claimant, claimDescription, sourceAccount, sourceEmail, mailSubject,
                    fakeScore, fakeReasons, riskLevel, status, approvalStatus,
                    preparedDefenseText, preparedEmailSubject, preparedEmailBody, appealMethod,
                    appealedAt, deadlineAt, notes, rawContentHash, createdAt, updatedAt
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(sql,
                n.getId(),
                n.getSite(),
                n.getReferenceId(),
                n.getLumenId(),
                n.getLumenUrl(),
                n.getAffectedUrl(),
                n.getClaimDateText(),
                n.getClaimant(),
                n.getClaimDescription(),
                n.getSourceAccount(),
                n.getSourceEmail(),
                n.getMailSubject(),
                n.getFakeScore(),
                n.getFakeReasons(),
                n.getRiskLevel(),
                n.getStatus(),
                n.getApprovalStatus(),
                n.getPreparedDefenseText(),
                n.getPreparedEmailSubject(),
                n.getPreparedEmailBody(),
                n.getAppealMethod(),
                n.getAppealedAt() != null ? Timestamp.from(n.getAppealedAt()) : null,
                n.getDeadlineAt() != null ? Timestamp.from(n.getDeadlineAt()) : null,
                n.getNotes(),
                n.getRawContentHash(),
                Timestamp.from(n.getCreatedAt()),
                Timestamp.from(n.getUpdatedAt())
        );
    }

    public List<DmcaNotice> findAll(String site, String status, String search) {
        StringBuilder sql = new StringBuilder("SELECT * FROM DmcaNotices WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (site != null && !site.isBlank() && !"ALL".equalsIgnoreCase(site)) {
            sql.append(" AND LOWER(site) = LOWER(?)");
            params.add(site.trim());
        }
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if ("PENDING_APPROVAL".equalsIgnoreCase(status)) {
                sql.append(" AND approvalStatus = 'PENDING_APPROVAL' AND status IN ('NEW', 'FAKE_FLAGGED')");
            } else if ("PENDING".equalsIgnoreCase(status)) {
                sql.append(" AND status IN ('NEW', 'FAKE_FLAGGED')");
            } else if ("OVERDUE".equalsIgnoreCase(status)) {
                sql.append(" AND status = 'APPEALED' AND deadlineAt IS NOT NULL AND deadlineAt < SYSUTCDATETIME()");
            } else {
                sql.append(" AND UPPER(status) = UPPER(?)");
                params.add(status.trim());
            }
        }
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim() + "%";
            sql.append(" AND (affectedUrl LIKE ? OR referenceId LIKE ? OR lumenId LIKE ? OR claimant LIKE ? OR claimDescription LIKE ?)");
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY createdAt DESC");
        return jdbcTemplate.query(sql.toString(), new DmcaNoticeRowMapper(), params.toArray());
    }

    public Optional<DmcaNotice> findById(UUID id) {
        if (id == null) return Optional.empty();
        try {
            DmcaNotice item = jdbcTemplate.queryForObject(
                    "SELECT * FROM DmcaNotices WHERE ID = ?",
                    new DmcaNoticeRowMapper(), id);
            return Optional.ofNullable(item);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public List<DmcaNotice> findByIds(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return Collections.emptyList();
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        String sql = "SELECT * FROM DmcaNotices WHERE ID IN (" + placeholders + ") ORDER BY createdAt DESC";
        return jdbcTemplate.query(sql, new DmcaNoticeRowMapper(), ids.toArray());
    }

    public void updateDraft(UUID id, String preparedDefenseText, String preparedEmailSubject, String preparedEmailBody) {
        String sql = """
                UPDATE DmcaNotices
                SET preparedDefenseText = ?,
                    preparedEmailSubject = ?,
                    preparedEmailBody = ?,
                    updatedAt = SYSUTCDATETIME()
                WHERE ID = ?
                """;
        jdbcTemplate.update(sql, preparedDefenseText, preparedEmailSubject, preparedEmailBody, id);
    }

    public void updateAppeal(UUID id, String approvalStatus, String status, String appealMethod,
                             Instant appealedAt, Instant deadlineAt, String notes) {
        String sql = """
                UPDATE DmcaNotices
                SET approvalStatus = ?,
                    status = ?,
                    appealMethod = ?,
                    appealedAt = ?,
                    deadlineAt = ?,
                    notes = CASE WHEN ? IS NOT NULL THEN ? ELSE notes END,
                    updatedAt = SYSUTCDATETIME()
                WHERE ID = ?
                """;
        jdbcTemplate.update(sql,
                approvalStatus,
                status,
                appealMethod,
                appealedAt != null ? Timestamp.from(appealedAt) : null,
                deadlineAt != null ? Timestamp.from(deadlineAt) : null,
                notes, notes, id);
    }

    public void updateStatus(UUID id, String status, String approvalStatus, String notes) {
        String sql = """
                UPDATE DmcaNotices
                SET status = ?,
                    approvalStatus = ?,
                    notes = CASE WHEN ? IS NOT NULL THEN ? ELSE notes END,
                    updatedAt = SYSUTCDATETIME()
                WHERE ID = ?
                """;
        jdbcTemplate.update(sql, status, approvalStatus, notes, notes, id);
    }

    public void deleteById(UUID id) {
        jdbcTemplate.update("DELETE FROM DmcaNotices WHERE ID = ?", id);
    }

    public Map<String, Object> getStats(String site) {
        StringBuilder where = new StringBuilder("WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (site != null && !site.isBlank() && !"ALL".equalsIgnoreCase(site)) {
            where.append(" AND LOWER(site) = LOWER(?)");
            params.add(site.trim());
        }
        String sql = "SELECT " +
                "COUNT(*) AS total, " +
                "SUM(CASE WHEN status IN ('NEW', 'FAKE_FLAGGED') THEN 1 ELSE 0 END) AS pendingCount, " +
                "SUM(CASE WHEN approvalStatus = 'PENDING_APPROVAL' AND status IN ('NEW', 'FAKE_FLAGGED') THEN 1 ELSE 0 END) AS pendingApprovalCount, " +
                "SUM(CASE WHEN fakeScore >= 50 THEN 1 ELSE 0 END) AS fakeCount, " +
                "SUM(CASE WHEN riskLevel = 'SAFE' AND status IN ('NEW', 'FAKE_FLAGGED') THEN 1 ELSE 0 END) AS safePendingCount, " +
                "SUM(CASE WHEN status = 'APPEALED' THEN 1 ELSE 0 END) AS appealedCount, " +
                "SUM(CASE WHEN status = 'REINSTATED' THEN 1 ELSE 0 END) AS reinstatedCount, " +
                "SUM(CASE WHEN status = 'APPEALED' AND deadlineAt IS NOT NULL AND deadlineAt < SYSUTCDATETIME() THEN 1 ELSE 0 END) AS overdueCount " +
                "FROM DmcaNotices " + where;

        return jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
            Map<String, Object> map = new HashMap<>();
            map.put("total", rs.getInt("total"));
            map.put("pendingCount", rs.getInt("pendingCount"));
            map.put("pendingApprovalCount", rs.getInt("pendingApprovalCount"));
            map.put("fakeCount", rs.getInt("fakeCount"));
            map.put("safePendingCount", rs.getInt("safePendingCount"));
            map.put("appealedCount", rs.getInt("appealedCount"));
            map.put("reinstatedCount", rs.getInt("reinstatedCount"));
            map.put("overdueCount", rs.getInt("overdueCount"));
            return map;
        }, params.toArray());
    }

    private static class DmcaNoticeRowMapper implements RowMapper<DmcaNotice> {
        @Override
        public DmcaNotice mapRow(ResultSet rs, int rowNum) throws SQLException {
            DmcaNotice n = new DmcaNotice();
            String idStr = rs.getString("ID");
            if (idStr != null) n.setId(UUID.fromString(idStr));
            n.setSite(rs.getString("site"));
            n.setReferenceId(rs.getString("referenceId"));
            n.setLumenId(rs.getString("lumenId"));
            n.setLumenUrl(rs.getString("lumenUrl"));
            n.setAffectedUrl(rs.getString("affectedUrl"));
            n.setClaimDateText(rs.getString("claimDateText"));
            n.setClaimant(rs.getString("claimant"));
            n.setClaimDescription(rs.getString("claimDescription"));
            n.setSourceAccount(rs.getString("sourceAccount"));
            n.setSourceEmail(rs.getString("sourceEmail"));
            n.setMailSubject(rs.getString("mailSubject"));
            n.setFakeScore(rs.getInt("fakeScore"));
            n.setFakeReasons(rs.getString("fakeReasons"));
            n.setRiskLevel(rs.getString("riskLevel"));
            n.setStatus(rs.getString("status"));
            n.setApprovalStatus(rs.getString("approvalStatus"));
            n.setPreparedDefenseText(rs.getString("preparedDefenseText"));
            n.setPreparedEmailSubject(rs.getString("preparedEmailSubject"));
            n.setPreparedEmailBody(rs.getString("preparedEmailBody"));
            n.setAppealMethod(rs.getString("appealMethod"));
            Timestamp appealed = rs.getTimestamp("appealedAt");
            if (appealed != null) n.setAppealedAt(appealed.toInstant());
            Timestamp deadline = rs.getTimestamp("deadlineAt");
            if (deadline != null) n.setDeadlineAt(deadline.toInstant());
            n.setNotes(rs.getString("notes"));
            n.setRawContentHash(rs.getString("rawContentHash"));
            Timestamp created = rs.getTimestamp("createdAt");
            if (created != null) n.setCreatedAt(created.toInstant());
            Timestamp updated = rs.getTimestamp("updatedAt");
            if (updated != null) n.setUpdatedAt(updated.toInstant());
            return n;
        }
    }
}
