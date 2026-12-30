package com.ses.whodatidols.repository;

import com.ses.whodatidols.viewmodel.CommentViewModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class CommentRepository {
    private final JdbcTemplate jdbcTemplate;

    public CommentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        ensureSchema();
    }

    private void ensureSchema() {
        try {
            // Check if IsApproved column exists, if not add it
            String checkSql = "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = 'Comments' AND COLUMN_NAME = 'IsApproved'";
            Integer count = jdbcTemplate.queryForObject(checkSql, Integer.class);
            if (count != null && count == 0) {
                jdbcTemplate.execute("ALTER TABLE Comments ADD IsApproved BIT DEFAULT 0 NOT NULL");
                jdbcTemplate.execute("UPDATE Comments SET IsApproved = 1");
            }
            ensureCommentColumn("ModerationStatus", "NVARCHAR(32) NULL");
            ensureCommentColumn("ModerationReason", "NVARCHAR(64) NULL");
            ensureCommentColumn("AiNote", "NVARCHAR(500) NULL");
            ensureCommentColumn("ModerationConfidence", "FLOAT NULL");
            ensureCommentColumn("ModeratedAt", "DATETIME2 NULL");
            ensureCommentColumn("BldNotifyPending", "BIT NULL DEFAULT 0");
            ensureCommentColumn("ContentTitleSnapshot", "NVARCHAR(300) NULL");
            ensureCommentColumn("ContentSlugSnapshot", "NVARCHAR(300) NULL");
            jdbcTemplate.execute("""
                UPDATE Comments
                SET ModerationStatus = CASE WHEN IsApproved = 1 THEN 'APPROVED' ELSE 'PENDING_REVIEW' END
                WHERE ModerationStatus IS NULL
            """);
        } catch (Exception e) {
            System.err.println("Schema update failed: " + e.getMessage());
        }
    }

    private void ensureCommentColumn(String columnName, String columnDefinition) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = 'Comments' AND COLUMN_NAME = ?",
                Integer.class, columnName);
        if (cnt != null && cnt == 0) {
            jdbcTemplate.execute("ALTER TABLE Comments ADD [" + columnName + "] " + columnDefinition);
        }
    }

    public List<CommentViewModel> getComments(String idOrSlug, String cookie) {
        String sql = """
                    WITH TargetContent AS (
                        SELECT TRY_CAST(? AS UNIQUEIDENTIFIER) AS ID
                        UNION
                        SELECT ID FROM Upcoming WHERE Slug = ? OR Name = ?
                        UNION
                        SELECT ID FROM Series WHERE Slug = ? OR Name = ?
                        UNION
                        SELECT ID FROM Movie WHERE Slug = ? OR Name = ?
                        UNION
                        SELECT ID FROM Episode WHERE Slug = ? OR Name = ?
                    ),
                    RelatedIDs AS (
                        SELECT ID FROM TargetContent WHERE ID IS NOT NULL
                        UNION
                        -- For Movies: include linked Upcoming pre-release comments if any
                        SELECT u.ID FROM Upcoming u
                        JOIN Movie m ON m.ID IN (SELECT ID FROM TargetContent)
                        WHERE u.Name COLLATE Latin1_General_CI_AI = m.Name COLLATE Latin1_General_CI_AI
                           OR u.ReferenceId = m.ID
                        UNION
                        SELECT u.ReferenceId FROM Upcoming u JOIN TargetContent t ON u.ID = t.ID WHERE u.ReferenceId IS NOT NULL
                        UNION
                        SELECT m.ID FROM Movie m JOIN Upcoming u ON m.Name COLLATE Latin1_General_CI_AI = u.Name COLLATE Latin1_General_CI_AI JOIN TargetContent t ON u.ID = t.ID
                        UNION
                        -- For Series when queried directly (NOT when watching a specific episode): include linked Upcoming pre-release comments
                        SELECT u.ID FROM Upcoming u
                        JOIN Series s ON s.ID IN (SELECT ID FROM TargetContent)
                        WHERE (u.Name COLLATE Latin1_General_CI_AI = s.Name COLLATE Latin1_General_CI_AI
                           OR u.ReferenceId = s.ID)
                           AND NOT EXISTS (SELECT 1 FROM Episode ep WHERE ep.ID IN (SELECT ID FROM TargetContent))
                        UNION
                        SELECT s.ID FROM Series s 
                        JOIN Upcoming u ON s.Name COLLATE Latin1_General_CI_AI = u.Name COLLATE Latin1_General_CI_AI 
                        JOIN TargetContent t ON u.ID = t.ID
                        WHERE NOT EXISTS (SELECT 1 FROM Episode ep WHERE ep.ID IN (SELECT ID FROM TargetContent))
                    )
                    SELECT
                        c.ID, c.Text as comment, c.CreatedAt as date, c.Spoiler,
                        COALESCE(p.Nickname, c.Nickname) as nickname,
                        c.UserId as authorId,
                        c.LikeCount,
                        c.ParentId,
                        c.ContentId,
                        CASE WHEN cl.UserId IS NOT NULL THEN 1 ELSE 0 END as isLiked,
                        CASE WHEN c.UserId = p_me.ID THEN 1 ELSE 0 END as isAuthor,
                        c.IsApproved,
                        p.Role,
                        p.isVerified,
                        p.nickColor,
                        p.nickGlow
                    FROM Comments c
                    LEFT JOIN Person p ON c.UserId = p.ID
                    LEFT JOIN Person p_me ON p_me.ID = [dbo].[ResolveUserIdByCookie](TRY_CAST(? AS UNIQUEIDENTIFIER))
                    LEFT JOIN CommentLikes cl ON c.ID = cl.CommentId AND cl.UserId = p_me.ID
                    WHERE c.ContentId IN (SELECT ID FROM RelatedIDs) AND (c.IsApproved = 1 OR c.UserId = p_me.ID)
                    ORDER BY c.CreatedAt DESC
                """;

        List<CommentViewModel> allComments = jdbcTemplate.query(sql, new CommentRowMapper(),
                idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug,
                cookie);

        return buildCommentTree(allComments);
    }

    public List<CommentViewModel> getComments(UUID contentId, String cookie) {
        return getComments(contentId != null ? contentId.toString() : null, cookie);
    }

    private List<CommentViewModel> buildCommentTree(List<CommentViewModel> flatComments) {
        java.util.Map<UUID, CommentViewModel> map = new java.util.HashMap<>();
        List<CommentViewModel> roots = new java.util.ArrayList<>();

        // Initialize maps and reply lists
        for (CommentViewModel c : flatComments) {
            map.put(c.getId(), c);
            if (c.getReplies() == null) {
                c.setReplies(new java.util.ArrayList<>());
            }
        }

        // Build tree
        for (CommentViewModel c : flatComments) {
            if (c.getParentId() != null && map.containsKey(c.getParentId())) {
                map.get(c.getParentId()).getReplies().add(c);
            } else {
                roots.add(c);
            }
        }

        return roots;
    }

    public UUID addComment(String idOrSlug, String cookie, String text, boolean spoiler, UUID parentId) {
        return addCommentWithModeration(idOrSlug, cookie, text, spoiler, parentId,
                null, "PENDING_AI", "ANALYZING", null, null);
    }

    public UUID addCommentWithModeration(String idOrSlug,
                                         String cookie,
                                         String text,
                                         boolean spoiler,
                                         UUID parentId,
                                         Boolean forceApproved,
                                         String moderationStatus,
                                         String moderationReason,
                                         String aiNote,
                                         Double confidence) {
        UUID newCommentId = UUID.randomUUID();
        boolean approvedFlag = Boolean.TRUE.equals(forceApproved);
        String sql = """
                    INSERT INTO Comments (ID, ContentId, UserId, Text, Spoiler, Nickname, ParentId, IsApproved, CreatedAt,
                                          ModerationStatus, ModerationReason, AiNote, ModerationConfidence, ModeratedAt)
                    SELECT ?, COALESCE(
                        TRY_CAST(? AS UNIQUEIDENTIFIER),
                        (SELECT TOP 1 ID FROM Upcoming WHERE Slug = ? OR Name = ?),
                        (SELECT TOP 1 ID FROM Episode WHERE Slug = ? OR Name = ?),
                        (SELECT TOP 1 ID FROM Series WHERE Slug = ? OR Name = ?),
                        (SELECT TOP 1 ID FROM Movie WHERE Slug = ? OR Name = ?)
                    ), ID, ?, ?, Nickname, TRY_CAST(? AS UNIQUEIDENTIFIER),
                    CASE
                        WHEN ? = 1 THEN 1
                        WHEN Role IN ('ADMIN', 'SUPER_ADMIN', 'KURUCU', 'GELISTIRICI') THEN 1
                        ELSE 0
                    END,
                    ?,
                    CASE
                        WHEN Role IN ('ADMIN', 'SUPER_ADMIN', 'KURUCU', 'GELISTIRICI') THEN 'AUTO_APPROVED'
                        ELSE ?
                    END,
                    CASE
                        WHEN Role IN ('ADMIN', 'SUPER_ADMIN', 'KURUCU', 'GELISTIRICI') THEN 'TRUSTED_STAFF'
                        ELSE ?
                    END,
                    CASE
                        WHEN Role IN ('ADMIN', 'SUPER_ADMIN', 'KURUCU', 'GELISTIRICI') THEN N'Yetkili hesap yorumu otomatik onaylandı.'
                        ELSE ?
                    END,
                    CASE
                        WHEN Role IN ('ADMIN', 'SUPER_ADMIN', 'KURUCU', 'GELISTIRICI') THEN 1.0
                        ELSE ?
                    END,
                    CASE
                        WHEN Role IN ('ADMIN', 'SUPER_ADMIN', 'KURUCU', 'GELISTIRICI') OR ? = 1 OR ? = 'PENDING_REVIEW' THEN GETUTCDATE()
                        ELSE NULL
                    END
                    FROM Person WHERE ID = [dbo].[ResolveUserIdByCookie](TRY_CAST(? AS UNIQUEIDENTIFIER)) AND isBanned = 0
                """;
        int affected = jdbcTemplate.update(sql,
                newCommentId.toString(),
                idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug, idOrSlug,
                text,
                spoiler,
                parentId != null ? parentId.toString() : null,
                approvedFlag ? 1 : 0,
                java.sql.Timestamp.from(Instant.now()),
                moderationStatus,
                moderationReason,
                aiNote,
                confidence,
                approvedFlag ? 1 : 0,
                moderationStatus,
                cookie);

        if (affected == 0) {
            throw new RuntimeException("Unauthorized or Banned");
        }
        captureContentSnapshot(newCommentId);
        return newCommentId;
    }

    private void captureContentSnapshot(UUID commentId) {
        if (commentId == null) return;
        try {
            jdbcTemplate.update("""
                UPDATE c
                SET c.ContentTitleSnapshot = COALESCE(
                        m.Name,
                        s.Name,
                        CASE WHEN e.ID IS NOT NULL THEN
                            COALESCE((SELECT TOP 1 s2.Name FROM Series s2 WHERE s2.ID = e.SeriesId) + ' ', '')
                            + 'S' + CAST(e.SeasonNumber AS VARCHAR) + 'E' + CAST(e.EpisodeNumber AS VARCHAR)
                        ELSE NULL END,
                        u.Name
                    ),
                    c.ContentSlugSnapshot = COALESCE(m.Slug, e.Slug, s.Slug, u.Slug)
                FROM Comments c
                LEFT JOIN Movie m ON c.ContentId = m.ID
                LEFT JOIN Series s ON c.ContentId = s.ID
                LEFT JOIN Episode e ON c.ContentId = e.ID
                LEFT JOIN Upcoming u ON c.ContentId = u.ID
                WHERE c.ID = ?
            """, commentId.toString());
        } catch (Exception ignored) {
        }
    }

    public int migrateComments(UUID fromContentId, UUID toContentId) {
        if (fromContentId == null || toContentId == null || fromContentId.equals(toContentId)) {
            return 0;
        }
        int updated = jdbcTemplate.update(
                "UPDATE Comments SET ContentId = ? WHERE ContentId = ?",
                toContentId.toString(), fromContentId.toString());
        if (updated > 0) {
            try {
                jdbcTemplate.update("""
                    UPDATE c
                    SET c.ContentTitleSnapshot = COALESCE(
                            m.Name,
                            s.Name,
                            CASE WHEN e.ID IS NOT NULL THEN
                                COALESCE((SELECT TOP 1 s2.Name FROM Series s2 WHERE s2.ID = e.SeriesId) + ' ', '')
                                + 'S' + CAST(e.SeasonNumber AS VARCHAR) + 'E' + CAST(e.EpisodeNumber AS VARCHAR)
                            ELSE NULL END,
                            u.Name,
                            c.ContentTitleSnapshot
                        ),
                        c.ContentSlugSnapshot = COALESCE(m.Slug, e.Slug, s.Slug, u.Slug, c.ContentSlugSnapshot)
                    FROM Comments c
                    LEFT JOIN Movie m ON c.ContentId = m.ID
                    LEFT JOIN Series s ON c.ContentId = s.ID
                    LEFT JOIN Episode e ON c.ContentId = e.ID
                    LEFT JOIN Upcoming u ON c.ContentId = u.ID
                    WHERE c.ContentId = ?
                """, toContentId.toString());
            } catch (Exception ignored) {
            }
        }
        return updated;
    }

    public int reassignSingleComment(UUID commentId, UUID toContentId) {
        if (commentId == null || toContentId == null) {
            return 0;
        }
        int updated = jdbcTemplate.update(
                "UPDATE Comments SET ContentId = ? WHERE ID = ?",
                toContentId.toString(), commentId.toString());
        if (updated > 0) {
            captureContentSnapshot(commentId);
        }
        return updated;
    }

    public int deleteOrphanCommentsByContentId(UUID contentId) {
        if (contentId == null) return 0;
        Integer liveCount = jdbcTemplate.queryForObject("""
            SELECT (
                (SELECT COUNT(*) FROM Movie WHERE ID = ?) +
                (SELECT COUNT(*) FROM Series WHERE ID = ?) +
                (SELECT COUNT(*) FROM Episode WHERE ID = ?) +
                (SELECT COUNT(*) FROM Upcoming WHERE ID = ?)
            )
        """, Integer.class, contentId.toString(), contentId.toString(), contentId.toString(), contentId.toString());
        if (liveCount != null && liveCount > 0) {
            throw new IllegalStateException("Bu içerik silinmemiş; toplu yetim yorum silme yapılamaz.");
        }
        jdbcTemplate.update("DELETE FROM CommentLikes WHERE CommentId IN (SELECT ID FROM Comments WHERE ContentId = ?)", contentId.toString());
        return jdbcTemplate.update("DELETE FROM Comments WHERE ContentId = ?", contentId.toString());
    }

    public UUID addComment(UUID contentId, String cookie, String text, boolean spoiler, UUID parentId) {
        return addComment(contentId != null ? contentId.toString() : null, cookie, text, spoiler, parentId);
    }

    public List<CommentViewModel> getPendingComments() {
        String sql = """
                    SELECT
                        c.ID, c.Text as comment, c.CreatedAt as date, c.Spoiler,
                        COALESCE(p.Nickname, c.Nickname) as nickname,
                        c.UserId as authorId,
                        c.LikeCount,
                        c.ParentId,
                        c.ContentId,
                        0 as isLiked,
                        0 as isAuthor,
                        c.IsApproved,
                        COALESCE(m.Name, s.Name, CASE WHEN e.ID IS NOT NULL THEN COALESCE((SELECT TOP 1 s2.Name FROM Series s2 WHERE s2.ID = e.SeriesId) + ' ', COALESCE(e.name + ' ', '')) + 'S' + CAST(e.SeasonNumber AS VARCHAR) + 'E' + CAST(e.EpisodeNumber AS VARCHAR) ELSE NULL END, (u.Name + ' (Beklenen)'), c.ContentTitleSnapshot) as ContentName,
                        COALESCE(m.Slug, e.Slug, s.Slug, u.Slug, c.ContentSlugSnapshot, CAST(c.ContentId AS VARCHAR(36))) as ContentSlug,
                        CASE WHEN m.ID IS NULL AND s.ID IS NULL AND e.ID IS NULL AND u.ID IS NULL THEN 1 ELSE 0 END as IsOrphan,
                        c.ContentTitleSnapshot,
                        c.ContentSlugSnapshot,
                        p.Role,
                        p.isVerified,
                        c.ModerationStatus,
                        c.ModerationReason,
                        c.AiNote,
                        c.ModerationConfidence
                    FROM Comments c
                    LEFT JOIN Person p ON c.UserId = p.ID
                    LEFT JOIN Movie m ON c.ContentId = m.ID
                    LEFT JOIN Series s ON c.ContentId = s.ID
                    LEFT JOIN Episode e ON c.ContentId = e.ID
                    LEFT JOIN Upcoming u ON c.ContentId = u.ID
                    WHERE c.IsApproved = 0
                    ORDER BY c.CreatedAt ASC
                """;
        return jdbcTemplate.query(sql, new CommentRowMapper());
    }

    public List<CommentViewModel> getApprovedComments() {
        String sql = """
                    SELECT
                        c.ID, c.Text as comment, c.CreatedAt as date, c.Spoiler,
                        COALESCE(p.Nickname, c.Nickname) as nickname,
                        c.UserId as authorId,
                        c.LikeCount,
                        c.ParentId,
                        c.ContentId,
                        0 as isLiked,
                        0 as isAuthor,
                        c.IsApproved,
                        COALESCE(m.Name, s.Name, CASE WHEN e.ID IS NOT NULL THEN COALESCE((SELECT TOP 1 s2.Name FROM Series s2 WHERE s2.ID = e.SeriesId) + ' ', COALESCE(e.name + ' ', '')) + 'S' + CAST(e.SeasonNumber AS VARCHAR) + 'E' + CAST(e.EpisodeNumber AS VARCHAR) ELSE NULL END, (u.Name + ' (Beklenen)'), c.ContentTitleSnapshot) as ContentName,
                        COALESCE(m.Slug, e.Slug, s.Slug, u.Slug, c.ContentSlugSnapshot, CAST(c.ContentId AS VARCHAR(36))) as ContentSlug,
                        CASE WHEN m.ID IS NULL AND s.ID IS NULL AND e.ID IS NULL AND u.ID IS NULL THEN 1 ELSE 0 END as IsOrphan,
                        c.ContentTitleSnapshot,
                        c.ContentSlugSnapshot,
                        p.Role,
                        p.isVerified,
                        c.ModerationStatus,
                        c.ModerationReason,
                        c.AiNote,
                        c.ModerationConfidence
                    FROM Comments c
                    LEFT JOIN Person p ON c.UserId = p.ID
                    LEFT JOIN Movie m ON c.ContentId = m.ID
                    LEFT JOIN Series s ON c.ContentId = s.ID
                    LEFT JOIN Episode e ON c.ContentId = e.ID
                    LEFT JOIN Upcoming u ON c.ContentId = u.ID
                    WHERE c.IsApproved = 1
                    ORDER BY c.CreatedAt DESC
                """;
        return jdbcTemplate.query(sql, new CommentRowMapper());
    }

    public void approveComment(UUID commentId) {
        jdbcTemplate.update(
                "UPDATE Comments SET IsApproved = 1, ModerationStatus = 'APPROVED_BY_ADMIN', ModeratedAt = GETUTCDATE() WHERE ID = ?",
                commentId.toString());
    }

    public UUID getCommentAuthorId(UUID commentId) {
        try {
            String uid = jdbcTemplate.queryForObject(
                    "SELECT CAST(UserId AS NVARCHAR(36)) FROM Comments WHERE ID = ?",
                    String.class, commentId.toString());
            return uid != null ? UUID.fromString(uid) : null;
        } catch (Exception e) {
            return null;
        }
    }

    public java.util.Map<String, Object> findCommentSummary(UUID commentId) {
        if (commentId == null) return null;
        try {
            return jdbcTemplate.queryForMap("""
                    SELECT c.ID, c.ContentId, c.UserId, c.IsApproved,
                           COALESCE(p.Nickname, c.Nickname) AS Nickname,
                           c.ParentId
                    FROM Comments c
                    LEFT JOIN Person p ON c.UserId = p.ID
                    WHERE c.ID = ?
                    """, commentId.toString());
        } catch (Exception e) {
            return null;
        }
    }

    public UUID addAdminReply(UUID contentId,
                              UUID replierUserId,
                              String replierNickname,
                              String text,
                              boolean spoiler,
                              UUID parentId) {
        UUID replyId = UUID.randomUUID();
        String safeNickname = (replierNickname != null && !replierNickname.isBlank()) ? replierNickname.trim() : "Admin";
        jdbcTemplate.update("""
                INSERT INTO Comments (ID, ContentId, UserId, Text, Spoiler, Nickname, ParentId, IsApproved, CreatedAt,
                                      ModerationStatus, ModerationReason, AiNote, ModerationConfidence, ModeratedAt)
                VALUES (?, ?, ?, ?, ?, ?, ?, 1, ?, 'AUTO_APPROVED', 'TRUSTED_STAFF', N'Admin panelinden yanıtlandı.', 1.0, GETUTCDATE())
                """,
                replyId.toString(),
                contentId.toString(),
                replierUserId != null ? replierUserId.toString() : null,
                text,
                spoiler,
                safeNickname,
                parentId != null ? parentId.toString() : null,
                java.sql.Timestamp.from(Instant.now()));
        return replyId;
    }

    public java.util.Map<String, Object> getReplyNotificationData(UUID commentId) {
        if (commentId == null) return null;
        String sql = """
                SELECT
                    c.ID AS CommentId,
                    c.Text AS ReplyText,
                    c.UserId AS ReplierId,
                    COALESCE(p_replier.Nickname, c.Nickname) AS ReplierNickname,
                    c.ContentId,
                    parent.ID AS ParentCommentId,
                    parent.UserId AS ParentAuthorId,
                    p_parent.Nickname AS ParentAuthorNickname,
                    p_parent.isBanned AS ParentBanned,
                    COALESCE(
                        m.Name,
                        (CASE WHEN e.ID IS NOT NULL THEN
                            COALESCE((SELECT TOP 1 s2.Name FROM Series s2 WHERE s2.ID = e.SeriesId) + ' ', '')
                            + CAST(e.SeasonNumber AS VARCHAR) + '. Sezon ' + CAST(e.EpisodeNumber AS VARCHAR) + '. Bölüm'
                        ELSE NULL END),
                        s.Name,
                        u.Name,
                        'İçerik'
                    ) AS ContentName,
                    COALESCE(e.Slug, m.Slug, s.Slug, u.Slug, CAST(c.ContentId AS VARCHAR(36))) AS ContentSlug,
                    CASE WHEN (
                        EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = c.ContentId AND MC.CategoryID IN (52, 63))
                        OR EXISTS (SELECT 1 FROM Movie M2 WHERE M2.ID = c.ContentId AND (M2.MovieType IN ('BL', 'GL') OR M2.isBl = 1))
                        OR EXISTS (SELECT 1 FROM Episode E2 JOIN Series S2 ON S2.ID = E2.SeriesId WHERE E2.ID = c.ContentId AND (S2.SeriesType IN ('BL', 'GL') OR S2.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S2.ID AND SC.CategoryID IN (52, 63))))
                        OR EXISTS (SELECT 1 FROM Series S2 WHERE S2.ID = c.ContentId AND (S2.SeriesType IN ('BL', 'GL') OR S2.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S2.ID AND SC.CategoryID IN (52, 63))))
                        OR EXISTS (SELECT 1 FROM Upcoming U2 WHERE U2.ID = c.ContentId AND U2.isBl = 1)
                    ) THEN 1 ELSE 0 END AS IsBlContent
                FROM Comments c
                JOIN Comments parent ON c.ParentId = parent.ID
                LEFT JOIN Person p_replier ON c.UserId = p_replier.ID
                JOIN Person p_parent ON parent.UserId = p_parent.ID
                LEFT JOIN Movie m ON c.ContentId = m.ID
                LEFT JOIN Episode e ON c.ContentId = e.ID
                LEFT JOIN Series s ON c.ContentId = s.ID
                LEFT JOIN Upcoming u ON c.ContentId = u.ID
                WHERE c.ID = ? AND c.IsApproved = 1
                """;
        try {
            return jdbcTemplate.queryForMap(sql, commentId.toString());
        } catch (Exception e) {
            return null;
        }
    }

    public void markBldNotifyPending(UUID commentId) {
        if (commentId == null) return;
        try {
            jdbcTemplate.update("UPDATE Comments SET BldNotifyPending = 1 WHERE ID = ?", commentId.toString());
        } catch (Exception ignored) {
        }
    }

    public void rejectComment(UUID commentId) {
        String deleteLikesSql = """
                    WITH CommentTree AS (
                        SELECT ID FROM Comments WHERE ID = ?
                        UNION ALL
                        SELECT c.ID FROM Comments c
                        INNER JOIN CommentTree ct ON c.ParentId = ct.ID
                    )
                    DELETE FROM CommentLikes WHERE CommentId IN (SELECT ID FROM CommentTree)
                """;

        String deleteCommentsSql = """
                    WITH CommentTree AS (
                        SELECT ID FROM Comments WHERE ID = ?
                        UNION ALL
                        SELECT c.ID FROM Comments c
                        INNER JOIN CommentTree ct ON c.ParentId = ct.ID
                    )
                    DELETE FROM Comments WHERE ID IN (SELECT ID FROM CommentTree)
                """;

        jdbcTemplate.update(deleteLikesSql, commentId.toString());
        jdbcTemplate.update(deleteCommentsSql, commentId.toString());
    }

    public void likeComment(UUID commentId, String cookie) {
        String userSql = "SELECT ID FROM Person WHERE ID = [dbo].[ResolveUserIdByCookie](TRY_CAST(? AS UNIQUEIDENTIFIER)) AND isBanned = 0";
        try {
            UUID userId = jdbcTemplate.queryForObject(userSql, UUID.class, cookie);

            if (userId == null)
                throw new RuntimeException("Unauthorized or Banned");

            String checkSql = "SELECT COUNT(*) FROM CommentLikes WHERE CommentId = ? AND UserId = ?";
            Integer count = jdbcTemplate.queryForObject(checkSql, Integer.class, commentId.toString(),
                    userId.toString());

            if (count != null && count > 0) {
                jdbcTemplate.update("DELETE FROM CommentLikes WHERE CommentId = ? AND UserId = ?", commentId.toString(),
                        userId.toString());
                jdbcTemplate.update("UPDATE Comments SET LikeCount = LikeCount - 1 WHERE ID = ?", commentId.toString());
            } else {
                jdbcTemplate.update("INSERT INTO CommentLikes (CommentId, UserId) VALUES (?, ?)", commentId.toString(),
                        userId.toString());
                jdbcTemplate.update("UPDATE Comments SET LikeCount = LikeCount + 1 WHERE ID = ?", commentId.toString());
            }
        } catch (Exception e) {
        }
    }

    public String getUserRoleByCookie(String cookie) {
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT Role FROM Person WHERE ID = [dbo].[ResolveUserIdByCookie](TRY_CAST(? AS UNIQUEIDENTIFIER))",
                    String.class, cookie);
        } catch (Exception e) {
            return "USER";
        }
    }

    @org.springframework.transaction.annotation.Transactional
    public boolean deleteComment(UUID commentId, String cookie) {
        String role = getUserRoleByCookie(cookie);
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role) || "SUPER_ADMIN".equalsIgnoreCase(role);

        // Find comment owner
        String ownerSql = "SELECT UserId FROM Comments WHERE ID = ?";
        UUID ownerId;
        try {
            ownerId = UUID.fromString(jdbcTemplate.queryForObject(ownerSql, String.class, commentId.toString()));
        } catch (Exception e) {
            return false; // Comment not found
        }

        // Check ownership if not admin
        if (!isAdmin) {
            String requesterIdSql = "SELECT ID FROM Person WHERE ID = [dbo].[ResolveUserIdByCookie](TRY_CAST(? AS UNIQUEIDENTIFIER))";
            UUID requesterId;
            try {
                requesterId = UUID.fromString(jdbcTemplate.queryForObject(requesterIdSql, String.class, cookie));
            } catch (Exception e) {
                return false; // Requester not found or invalid cookie
            }

            if (!ownerId.equals(requesterId)) {
                return false; // Not the owner
            }
        }

        String deleteLikesSql = """
                    WITH CommentTree AS (
                        SELECT ID FROM Comments WHERE ID = ?
                        UNION ALL
                        SELECT c.ID FROM Comments c
                        INNER JOIN CommentTree ct ON c.ParentId = ct.ID
                    )
                    DELETE FROM CommentLikes WHERE CommentId IN (SELECT ID FROM CommentTree)
                """;

        String deleteCommentsSql = """
                    WITH CommentTree AS (
                        SELECT ID FROM Comments WHERE ID = ?
                        UNION ALL
                        SELECT c.ID FROM Comments c
                        INNER JOIN CommentTree ct ON c.ParentId = ct.ID
                    )
                    DELETE FROM Comments WHERE ID IN (SELECT ID FROM CommentTree)
                """;

        jdbcTemplate.update(deleteLikesSql, commentId.toString());
        int affectedRows = jdbcTemplate.update(deleteCommentsSql, commentId.toString());
        return affectedRows > 0;
    }

    private static class CommentRowMapper implements RowMapper<CommentViewModel> {
        @Override
        public CommentViewModel mapRow(@org.springframework.lang.NonNull ResultSet rs, int rowNum) throws SQLException {
            CommentViewModel vm = new CommentViewModel();
            vm.setId(UUID.fromString(rs.getString("ID")));
            vm.setNickname(rs.getString("nickname"));
            vm.setComment(rs.getString("comment"));
            vm.setSpoiler(rs.getBoolean("Spoiler"));
            vm.setLikeCount(rs.getInt("LikeCount"));
            vm.setLikedByCurrentUser(rs.getInt("isLiked") > 0);
            vm.setAuthor(rs.getInt("isAuthor") > 0);

            try {
                vm.setApproved(rs.getBoolean("IsApproved"));
            } catch (SQLException ignored) {
            }

            try {
                String authorIdStr = rs.getString("authorId");
                if (authorIdStr != null) {
                    vm.setAuthorId(UUID.fromString(authorIdStr));
                }
            } catch (SQLException e) {
            }

            try {
                String contentIdStr = rs.getString("ContentId");
                if (contentIdStr != null) {
                    vm.setContentId(UUID.fromString(contentIdStr));
                }
            } catch (SQLException e) {
            }

            try {
                String parentIdStr = rs.getString("ParentId");
                if (parentIdStr != null) {
                    vm.setParentId(UUID.fromString(parentIdStr));
                }
            } catch (SQLException e) {
            }

            try {
                String contentName = rs.getString("ContentName");
                if (contentName != null) {
                    vm.setContentName(contentName);
                }
            } catch (SQLException ignored) {
            }

            try {
                String contentSlug = rs.getString("ContentSlug");
                if (contentSlug != null) {
                    vm.setContentSlug(contentSlug);
                }
            } catch (SQLException ignored) {
            }

            try {
                String role = rs.getString("Role");
                if (role != null) {
                    vm.setRole(role);
                }
            } catch (SQLException ignored) {
            }

            try {
                vm.setVerified(rs.getBoolean("isVerified"));
            } catch (SQLException ignored) {
            }

            try {
                vm.setNickColor(rs.getString("nickColor"));
                vm.setNickGlow(rs.getString("nickGlow"));
            } catch (SQLException ignored) {
            }

            try {
                vm.setModerationStatus(rs.getString("ModerationStatus"));
            } catch (SQLException ignored) {
            }

            try {
                vm.setModerationReason(rs.getString("ModerationReason"));
            } catch (SQLException ignored) {
            }

            try {
                vm.setAiNote(rs.getString("AiNote"));
            } catch (SQLException ignored) {
            }

            try {
                Object confObj = rs.getObject("ModerationConfidence");
                if (confObj instanceof Number n) {
                    vm.setModerationConfidence(n.doubleValue());
                }
            } catch (SQLException ignored) {
            }

            try {
                java.sql.Timestamp ts = rs.getTimestamp("date");
                if (ts != null) {
                    vm.setDate(ts.toInstant());
                }
            } catch (SQLException ignored) {
            }

            try {
                vm.setOrphan(rs.getInt("IsOrphan") == 1);
            } catch (SQLException ignored) {
            }

            try {
                vm.setContentTitleSnapshot(rs.getString("ContentTitleSnapshot"));
                vm.setContentSlugSnapshot(rs.getString("ContentSlugSnapshot"));
            } catch (SQLException ignored) {
            }

            return vm;
        }
    }
}
