package com.ses.whodatidols.repository;

import com.ses.whodatidols.model.DeletedAccount;
import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.*;

@Repository
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class PersonRepository {

    private final JdbcTemplate jdbcTemplate;
    private final EmailService emailService;
    private static volatile boolean schemaEnsured = false;

    @Autowired
    public PersonRepository(JdbcTemplate jdbcTemplate, EmailService emailService) {
        this.jdbcTemplate = jdbcTemplate;
        this.emailService = emailService;
        ensureSchema();
    }

    // SQL sorguları
    private static final String CALL_VERIFY_GENERATE_CODE = "{call VerifyOrGenerateCode(?, ?, ?, ?)}";

    public static final int DEFAULT_RECOVERY_GRACE_DAYS = 3;
    public static final int RECOVERY_TOKEN_TTL_MINUTES = 10;

    private static final String VALIDATE_BY_NICKNAME = "SELECT COUNT(*) FROM [WhoDatIdols].[dbo].[Person] WHERE nickname = ? AND password = ? AND ISNULL(isDeleted, 0) = 0";

    private static final String VALIDATE_BY_EMAIL = "SELECT COUNT(*) FROM [WhoDatIdols].[dbo].[Person] WHERE email = ? AND password = ? AND ISNULL(isDeleted, 0) = 0";

    /**
     * Verifies if a user exists and generates a verification code
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> generateResetCode(String nicknameOrEmail) {
        try {
            // Generate a random 6-digit code
            String code = String.format("%06d", new java.util.Random().nextInt(1000000));

            Map<String, Object> result = jdbcTemplate.call(connection -> {
                var callableStatement = connection.prepareCall(CALL_VERIFY_GENERATE_CODE);
                callableStatement.setString(1, nicknameOrEmail);
                callableStatement.setString(2, null);
                callableStatement.setString(3, null);
                callableStatement.setString(4, code);
                return callableStatement;
            }, new ArrayList<SqlParameter>());

            if (result.containsKey("#result-set-1")) {
                List<Map<String, Object>> resultSet = (List<Map<String, Object>>) result.get("#result-set-1");
                if (!resultSet.isEmpty()) {
                    Map<String, Object> responseMap = resultSet.get(0);
                    boolean isSuccess = (boolean) responseMap.get("Result");

                    // If successful and email exists, send the verification code
                    if (isSuccess && responseMap.containsKey("Email")) {
                        String email = (String) responseMap.get("Email");
                        if (email != null && !email.isEmpty()) {
                            try {
                                // Send verification code via email
                                emailService.sendVerificationCode(email, code);
                            } catch (RuntimeException e) {
                                // Email sending failed, update response
                                Map<String, Object> emailFailure = new HashMap<>();
                                emailFailure.put("Result", false);
                                emailFailure.put("Message",
                                        "E-posta gönderimi başarısız oldu: " + e.getMessage());
                                return emailFailure;
                            }
                        }
                    }

                    // Create a clean response map without exposing the code
                    Map<String, Object> cleanResponse = new HashMap<>();
                    cleanResponse.put("Result", responseMap.get("Result"));
                    cleanResponse.put("Message", responseMap.get("Message"));
                    return cleanResponse;
                }
            }

            Map<String, Object> error = new HashMap<>();
            error.put("Result", false);
            error.put("Message", "Bir hata oluştu");
            return error;

        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("Result", false);
            error.put("Message", e.getMessage());
            return error;
        }
    }

    /**
     * Verifies the reset code
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> verifyResetCode(String nicknameOrEmail, String code) {
        try {
            Map<String, Object> result = jdbcTemplate.call(connection -> {
                var callableStatement = connection.prepareCall(CALL_VERIFY_GENERATE_CODE);
                callableStatement.setString(1, nicknameOrEmail);
                callableStatement.setString(2, code);
                callableStatement.setString(3, null);
                callableStatement.setString(4, null);
                return callableStatement;
            }, new ArrayList<SqlParameter>());

            if (result.containsKey("#result-set-1")) {
                List<Map<String, Object>> resultSet = (List<Map<String, Object>>) result.get("#result-set-1");
                if (!resultSet.isEmpty()) {
                    return resultSet.get(0);
                }
            }

            Map<String, Object> error = new HashMap<>();
            error.put("Result", false);
            error.put("Message", "Doğrulama başarısız");
            return error;

        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("Result", false);
            error.put("Message", e.getMessage());
            return error;
        }
    }

    /**
     * Resets the password using verification code
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> resetPassword(String nicknameOrEmail, String code, String newPassword) {
        try {
            Map<String, Object> result = jdbcTemplate.call(connection -> {
                var callableStatement = connection.prepareCall(CALL_VERIFY_GENERATE_CODE);
                callableStatement.setString(1, nicknameOrEmail);
                callableStatement.setString(2, code);
                callableStatement.setString(3, newPassword);
                callableStatement.setString(4, null);
                return callableStatement;
            }, new ArrayList<SqlParameter>());

            if (result.containsKey("#result-set-1")) {
                List<Map<String, Object>> resultSet = (List<Map<String, Object>>) result.get("#result-set-1");
                if (!resultSet.isEmpty()) {
                    return resultSet.get(0);
                }
            }

            Map<String, Object> error = new HashMap<>();
            error.put("Result", false);
            error.put("Message", "Şifre sıfırlama başarısız");
            return error;

        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("Result", false);
            error.put("Message", e.getMessage());
            return error;
        }
    }

    /**
     * Generates a code specifically for email verification
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> generateEmailVerificationCode(String nickname) {
        try {
            // Generate a random 6-digit code
            String code = String.format("%06d", new java.util.Random().nextInt(1000000));

            Map<String, Object> result = jdbcTemplate.call(connection -> {
                var callableStatement = connection.prepareCall(CALL_VERIFY_GENERATE_CODE);
                callableStatement.setString(1, nickname);
                callableStatement.setString(2, null);
                callableStatement.setString(3, null);
                callableStatement.setString(4, code);
                return callableStatement;
            }, new ArrayList<SqlParameter>());

            if (result.containsKey("#result-set-1")) {
                List<Map<String, Object>> resultSet = (List<Map<String, Object>>) result.get("#result-set-1");
                if (!resultSet.isEmpty()) {
                    Map<String, Object> responseMap = resultSet.get(0);
                    boolean isSuccess = (boolean) responseMap.get("Result");

                    // If successful and email exists, send the verification code
                    if (isSuccess && responseMap.containsKey("Email")) {
                        String email = (String) responseMap.get("Email");
                        if (email != null && !email.isEmpty()) {
                            try {
                                // Send verification code via email
                                emailService.sendVerificationCode(email, code);
                            } catch (RuntimeException e) {
                                // Email sending failed, update response
                                Map<String, Object> emailFailure = new HashMap<>();
                                emailFailure.put("Result", false);
                                emailFailure.put("Message", "E-posta gönderimi başarısız oldu: " + e.getMessage());
                                return emailFailure;
                            }
                        }
                    }

                    // Create a clean response map without exposing the code
                    Map<String, Object> cleanResponse = new HashMap<>();
                    cleanResponse.put("Result", responseMap.get("Result"));
                    cleanResponse.put("Message", responseMap.get("Message"));
                    cleanResponse.put("success", responseMap.get("Result")); // For UI
                    return cleanResponse;
                }
            }

            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", "Bir hata oluştu");
            return error;

        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", e.getMessage());
            return error;
        }
    }

    /**
     * Verifies the email verification code
     */
    public Map<String, Object> verifyEmailCode(String nickname, String code) {
        try {
            Map<String, Object> verifyResult = verifyResetCode(nickname, code);

            boolean isSuccess = false;
            if (verifyResult.containsKey("Result") && verifyResult.get("Result") instanceof Boolean) {
                isSuccess = (boolean) verifyResult.get("Result");
            }

            if (isSuccess) {
                // If code is valid, update the user to be verified
                jdbcTemplate.update("UPDATE [WhoDatIdols].[dbo].[Person] SET isVerified = 1 WHERE nickname = ?",
                        nickname);

                // Clear the verification code
                jdbcTemplate.update(
                        "DELETE FROM [WhoDatIdols].[dbo].[VerificationCode] WHERE ID = (SELECT ID FROM [WhoDatIdols].[dbo].[Person] WHERE nickname = ?)",
                        nickname);

                Map<String, Object> response = new HashMap<>();
                response.put("success", true);
                response.put("message", "Hesabınız başarıyla doğrulandı!");
                return response;
            } else {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "Geçersiz veya süresi dolmuş kod.");
                return response;
            }
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", e.getMessage());
            return error;
        }
    }

    public boolean validateCredentials(String usernameOrEmail, String password) {
        // Öncelikle nickname üzerinden kontrol et
        Integer nicknameMatch = jdbcTemplate.queryForObject(
                VALIDATE_BY_NICKNAME, Integer.class, usernameOrEmail, password);

        if (nicknameMatch != null && nicknameMatch > 0) {
            return true;
        }

        Integer emailMatch = jdbcTemplate.queryForObject(
                VALIDATE_BY_EMAIL, Integer.class, usernameOrEmail, password);

        return emailMatch != null && emailMatch > 0;
    }

    public Map<String, Object> loginUser(String usernameOrEmail, String password) {
        return loginUser(usernameOrEmail, password, "whodatidols");
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> loginUser(String usernameOrEmail, String password, String platform) {
        Map<String, Object> result;
        try {
            result = jdbcTemplate.call(connection -> {
                var callableStatement = connection.prepareCall("{call LoginAndSetCookie(?, ?, ?)}");
                callableStatement.setString(1, usernameOrEmail);
                callableStatement.setString(2, password);
                callableStatement.setString(3, platform != null ? platform : "whodatidols");
                return callableStatement;
            }, new ArrayList<SqlParameter>());
        } catch (Exception e) {
            if (e.getMessage() != null && (e.getMessage().contains("too many arguments") || e.getMessage().contains("8144"))) {
                result = jdbcTemplate.call(connection -> {
                    var callableStatement = connection.prepareCall("{call LoginAndSetCookie(?, ?)}");
                    callableStatement.setString(1, usernameOrEmail);
                    callableStatement.setString(2, password);
                    return callableStatement;
                }, new ArrayList<SqlParameter>());
            } else {
                throw e;
            }
        }

        Map<String, Object> response = new HashMap<>();
        if (result.containsKey("#result-set-1")) {
            List<Map<String, Object>> resultSet = (List<Map<String, Object>>) result.get("#result-set-1");
            if (!resultSet.isEmpty()) {
                Map<String, Object> row = resultSet.get(0);
                for (String key : row.keySet()) {
                    String lowerKey = key.toLowerCase();
                    Object value = row.get(key);
                    if (lowerKey.equals("result"))
                        response.put("success", value);
                    else if (lowerKey.equals("message"))
                        response.put("message", value);
                    else if (lowerKey.equals("nickname"))
                        response.put("nickname", value);
                    else if (lowerKey.equals("cookie"))
                        response.put("cookie", value);
                    else if (lowerKey.equals("isbanned"))
                        response.put("isBanned", value);
                    else if (lowerKey.equals("banreason"))
                        response.put("banReason", value);
                    else if (lowerKey.equals("isdeleted"))
                        response.put("isDeleted", value);
                    else if (lowerKey.equals("recoveryeligible"))
                        response.put("recoveryEligible", value);
                    else if (lowerKey.equals("remainingseconds"))
                        response.put("remainingSeconds", value);
                    else if (lowerKey.equals("recoverydeadline"))
                        response.put("recoveryDeadline", value);
                    else if (lowerKey.equals("userid"))
                        response.put("userId", value);
                    response.put(key, value);
                }

                Object isDeletedVal = response.get("isDeleted");
                boolean isDeleted = Boolean.TRUE.equals(isDeletedVal) ||
                        (isDeletedVal instanceof Number && ((Number) isDeletedVal).intValue() == 1) ||
                        "true".equalsIgnoreCase(String.valueOf(isDeletedVal));

                if (isDeleted) {
                    Object eligibleVal = response.get("recoveryEligible");
                    boolean recoveryEligible = Boolean.TRUE.equals(eligibleVal) ||
                            (eligibleVal instanceof Number && ((Number) eligibleVal).intValue() == 1) ||
                            "true".equalsIgnoreCase(String.valueOf(eligibleVal));

                    UUID deletedUserId = null;
                    if (response.get("userId") != null) {
                        try {
                            deletedUserId = UUID.fromString(response.get("userId").toString());
                        } catch (IllegalArgumentException ignored) {}
                    }

                    if (recoveryEligible && deletedUserId != null) {
                        long remainingSeconds = 0;
                        Object remObj = response.get("remainingSeconds");
                        if (remObj instanceof Number num) {
                            remainingSeconds = Math.max(0L, num.longValue());
                        }
                        UUID recoveryToken = issueRecoveryToken(deletedUserId);
                        response.put("success", false);
                        response.put("recoveryRequired", true);
                        response.put("accountDeleted", false);
                        response.put("recoveryToken", recoveryToken.toString());
                        response.put("remainingSeconds", remainingSeconds);
                        response.put("recoveryDeadline", Instant.now().plusSeconds(remainingSeconds).toString());
                    } else {
                        if (deletedUserId != null) {
                            try {
                                jdbcTemplate.update(
                                        "UPDATE [WhoDatIdols].[dbo].[DeletedAccounts] SET Status = 'DELETED', FinalizedAt = ISNULL(FinalizedAt, GETDATE()), RecoveryToken = NULL, RecoveryTokenExpiresAt = NULL WHERE UserId = ? AND Status = 'PENDING_DELETION'",
                                        deletedUserId);
                            } catch (Exception ignored) {}
                        }
                        response.put("success", false);
                        response.put("recoveryRequired", false);
                        response.put("accountDeleted", true);
                    }
                    response.remove("userId");
                    response.remove("UserId");
                    return response;
                }

                Object successVal = response.get("success");
                boolean isSuccess = Boolean.TRUE.equals(successVal) ||
                        (successVal instanceof Number && ((Number) successVal).intValue() == 1) ||
                        "true".equalsIgnoreCase(String.valueOf(successVal));
                Object cookieVal = response.get("cookie");
                if (isSuccess && cookieVal != null) {
                    try {
                        UUID token = UUID.fromString(cookieVal.toString());
                        UUID userId = findUserIdByCookie(cookieVal.toString());
                        if (userId != null) {
                            jdbcTemplate.update("""
                                IF NOT EXISTS (SELECT 1 FROM [WhoDatIdols].[dbo].[UserSession] WHERE Token = ?)
                                BEGIN
                                    INSERT INTO [WhoDatIdols].[dbo].[UserSession] ([UserId], [Token], [Platform], [CreatedAt], [LastActiveAt])
                                    VALUES (?, ?, ?, GETDATE(), GETDATE())
                                END
                            """, token, userId, token, platform != null ? platform : "whodatidols");
                        }
                    } catch (Exception ex) {
                        System.err.println("UserSession register error: " + ex.getMessage());
                    }
                }
            }
        }

        return response;
    }

    public Optional<Person> findById(UUID id) {
        if (id == null) return Optional.empty();
        ensureSchema();
        String sql = "SELECT ID, nickname, name, surname, email, password, isBanned, banReason, role, allowMessages, isVerified, bio, createdAt, showWatchHistory, showLists, showComments, showRequests, isProfilePublic, avatarFrame, profileTitle, frameColor, bannerTheme, bannerColor1, bannerColor2, nickColor, nickGlow, isDeleted, deletedAt, deletionScheduledFor FROM [WhoDatIdols].[dbo].[Person] WHERE ID = ?";
        return jdbcTemplate.query(sql, (rs) -> {
            if (rs.next()) {
                return Optional.of(mapFullPerson(rs));
            }
            return Optional.empty();
        }, id.toString());
    }

    public Optional<Person> findByNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) return Optional.empty();
        ensureSchema();
        String sql = "SELECT ID, nickname, name, surname, email, password, isBanned, banReason, role, allowMessages, isVerified, bio, createdAt, showWatchHistory, showLists, showComments, showRequests, isProfilePublic, avatarFrame, profileTitle, frameColor, bannerTheme, bannerColor1, bannerColor2, nickColor, nickGlow, isDeleted, deletedAt, deletionScheduledFor FROM [WhoDatIdols].[dbo].[Person] WHERE nickname = ?";
        return jdbcTemplate.query(sql, (rs) -> {
            if (rs.next()) {
                return Optional.of(mapFullPerson(rs));
            }
            return Optional.empty();
        }, nickname.trim());
    }

    public Optional<Person> findByNicknameOrEmail(String usernameOrEmail) {
        ensureSchema();
        String sql = "SELECT ID, nickname, name, surname, email, password, isBanned, banReason, role, allowMessages, isVerified, bio, createdAt, showWatchHistory, showLists, showComments, showRequests, isProfilePublic, avatarFrame, profileTitle, frameColor, bannerTheme, bannerColor1, bannerColor2, nickColor, nickGlow, isDeleted, deletedAt, deletionScheduledFor FROM [WhoDatIdols].[dbo].[Person] WHERE nickname = ? OR email = ?";
        return jdbcTemplate.query(sql, (rs) -> {
            if (rs.next()) {
                return Optional.of(mapFullPerson(rs));
            }
            return Optional.empty();
        }, usernameOrEmail, usernameOrEmail);
    }

    public Optional<Person> findPrimaryStaffAccount() {
        ensureSchema();
        String sql = """
                SELECT TOP 1 ID, nickname, name, surname, email, password, isBanned, banReason, role, allowMessages, isVerified, bio, createdAt, showWatchHistory, showLists, showComments, showRequests, isProfilePublic, avatarFrame, profileTitle, frameColor, bannerTheme, bannerColor1, bannerColor2, nickColor, nickGlow, isDeleted, deletedAt, deletionScheduledFor
                FROM [WhoDatIdols].[dbo].[Person]
                WHERE isBanned = 0 AND ISNULL(isDeleted, 0) = 0 AND role IN ('KURUCU', 'SUPER_ADMIN', 'ADMIN', 'GELISTIRICI')
                ORDER BY CASE role
                    WHEN 'KURUCU' THEN 1
                    WHEN 'SUPER_ADMIN' THEN 2
                    WHEN 'ADMIN' THEN 3
                    ELSE 4
                END, createdAt ASC
                """;
        return jdbcTemplate.query(sql, (rs) -> {
            if (rs.next()) {
                return Optional.of(mapFullPerson(rs));
            }
            return Optional.empty();
        });
    }

    private Person mapFullPerson(java.sql.ResultSet rs) throws java.sql.SQLException {
        Person p = new Person();
        p.setId(UUID.fromString(rs.getString("ID")));
        p.setNickname(rs.getString("nickname"));
        p.setName(rs.getString("name"));
        p.setSurname(rs.getString("surname"));
        p.setEmail(rs.getString("email"));
        p.setPassword(rs.getString("password"));
        p.setBanned(rs.getBoolean("isBanned"));
        p.setBanReason(rs.getString("banReason"));
        p.setRole(rs.getString("role"));
        p.setAllowMessages(rs.getBoolean("allowMessages"));
        p.setVerified(rs.getBoolean("isVerified"));
        p.setBio(rs.getString("bio"));
        java.sql.Timestamp createdTs = rs.getTimestamp("createdAt");
        if (createdTs != null) {
            p.setCreatedAt(createdTs.toInstant());
        }
        Object histObj = rs.getObject("showWatchHistory");
        p.setShowWatchHistory(histObj == null || rs.getBoolean("showWatchHistory"));
        Object listsObj = rs.getObject("showLists");
        p.setShowLists(listsObj == null || rs.getBoolean("showLists"));
        Object commentsObj = rs.getObject("showComments");
        p.setShowComments(commentsObj == null || rs.getBoolean("showComments"));
        Object reqObj = rs.getObject("showRequests");
        p.setShowRequests(reqObj == null || rs.getBoolean("showRequests"));
        Object pubObj = rs.getObject("isProfilePublic");
        p.setProfilePublic(pubObj == null || rs.getBoolean("isProfilePublic"));
        p.setAvatarFrame(rs.getString("avatarFrame"));
        p.setProfileTitle(rs.getString("profileTitle"));
        p.setFrameColor(rs.getString("frameColor"));
        p.setBannerTheme(rs.getString("bannerTheme"));
        p.setBannerColor1(rs.getString("bannerColor1"));
        p.setBannerColor2(rs.getString("bannerColor2"));
        p.setNickColor(rs.getString("nickColor"));
        p.setNickGlow(rs.getString("nickGlow"));
        try {
            Object delObj = rs.getObject("isDeleted");
            p.setDeleted(delObj != null && rs.getBoolean("isDeleted"));
            java.sql.Timestamp delTs = rs.getTimestamp("deletedAt");
            if (delTs != null) p.setDeletedAt(delTs.toInstant());
            java.sql.Timestamp schedTs = rs.getTimestamp("deletionScheduledFor");
            if (schedTs != null) p.setDeletionScheduledFor(schedTs.toInstant());
        } catch (Exception ignored) {}
        return p;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> registerUser(Person person) {
        return registerUser(person, "whodatidols");
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> registerUser(Person person, String platform) {
        Map<String, Object> result;
        try {
            result = jdbcTemplate.call(connection -> {
                var callableStatement = connection.prepareCall("{call RegisterUser(?, ?, ?, ?, ?, ?)}");
                callableStatement.setString(1, person.getNickname());
                callableStatement.setString(2, person.getName());
                callableStatement.setString(3, person.getSurname());
                callableStatement.setString(4, person.getEmail());
                callableStatement.setString(5, person.getPassword());
                callableStatement.setString(6, platform != null ? platform : "whodatidols");
                return callableStatement;
            }, new ArrayList<SqlParameter>());
        } catch (Exception e) {
            if (e.getMessage() != null && (e.getMessage().contains("too many arguments") || e.getMessage().contains("8144"))) {
                result = jdbcTemplate.call(connection -> {
                    var callableStatement = connection.prepareCall("{call RegisterUser(?, ?, ?, ?, ?)}");
                    callableStatement.setString(1, person.getNickname());
                    callableStatement.setString(2, person.getName());
                    callableStatement.setString(3, person.getSurname());
                    callableStatement.setString(4, person.getEmail());
                    callableStatement.setString(5, person.getPassword());
                    return callableStatement;
                }, new ArrayList<SqlParameter>());
            } else {
                throw e;
            }
        }

        Map<String, Object> response = new HashMap<>();
        if (result.containsKey("#result-set-1")) {
            List<Map<String, Object>> resultSet = (List<Map<String, Object>>) result.get("#result-set-1");
            if (!resultSet.isEmpty()) {
                Map<String, Object> row = resultSet.get(0);
                response.put("success", row.get("Result"));
                response.put("message", row.get("Message"));
                response.put("nickname", row.get("Nickname"));
                response.put("cookie", row.get("Cookie"));

                Object successVal = response.get("success");
                boolean isSuccess = Boolean.TRUE.equals(successVal) ||
                        (successVal instanceof Number && ((Number) successVal).intValue() == 1) ||
                        "true".equalsIgnoreCase(String.valueOf(successVal));
                Object cookieVal = response.get("cookie");
                if (isSuccess && cookieVal != null) {
                    try {
                        UUID token = UUID.fromString(cookieVal.toString());
                        UUID userId = findUserIdByCookie(cookieVal.toString());
                        if (userId != null) {
                            jdbcTemplate.update("""
                                IF NOT EXISTS (SELECT 1 FROM [WhoDatIdols].[dbo].[UserSession] WHERE Token = ?)
                                BEGIN
                                    INSERT INTO [WhoDatIdols].[dbo].[UserSession] ([UserId], [Token], [Platform], [CreatedAt], [LastActiveAt])
                                    VALUES (?, ?, ?, GETDATE(), GETDATE())
                                END
                            """, token, userId, token, platform != null ? platform : "whodatidols");
                        }
                    } catch (Exception ex) {
                        System.err.println("UserSession register error during registration: " + ex.getMessage());
                    }
                }
            }
        }

        return response;
    }

    public Map<String, Object> getUserInfoByCookie(String cookie) {
        ensureSchema();
        UUID cookieUuid = UUID.fromString(cookie);
        String sql = """
            SELECT TOP 1 P.ID, P.nickname, P.name, P.surname, P.email, P.isBanned, P.banReason, P.role, P.allowMessages, P.isVerified, P.bio, P.createdAt, P.showWatchHistory, P.showLists, P.showComments, P.showRequests, P.isProfilePublic, P.avatarFrame, P.profileTitle, P.frameColor, P.bannerTheme, P.bannerColor1, P.bannerColor2, P.nickColor, P.nickGlow 
            FROM [WhoDatIdols].[dbo].[Person] P 
            WHERE ISNULL(P.isDeleted, 0) = 0 AND (P.cookie = ? OR EXISTS (
                SELECT 1 FROM [WhoDatIdols].[dbo].[UserSession] US 
                WHERE US.UserId = P.ID AND US.Token = ?
            ))
        """;
        return jdbcTemplate.queryForMap(sql, cookieUuid, cookieUuid);
    }

    public UUID findUserIdByCookie(String cookie) {
        if (cookie == null || cookie.isBlank()) return null;
        try {
            UUID cookieUuid = UUID.fromString(cookie.trim());
            String sql = "SELECT [dbo].[ResolveUserIdByCookie](?)";
            String userIdStr = jdbcTemplate.queryForObject(sql, String.class, cookieUuid);
            return userIdStr != null ? UUID.fromString(userIdStr) : null;
        } catch (Exception e) {
            return null;
        }
    }

    public Map<String, Object> updatePasswordByCookie(String cookie, String newPassword) {
        String sql = "EXEC UpdatePasswordByCookie @cookie = ?, @password = ?";
        return jdbcTemplate.queryForMap(sql, UUID.fromString(cookie), newPassword);
    }

    public Map<String, Object> updateProfileByCookie(String cookie, String nickname, String name, String surname,
            String email) {
        String sql = "EXEC UpdateUserProfile @cookie = ?, @nickname = ?, @name = ?, @surname = ?, @email = ?";

        // Before updating, check if email changed
        try {
            Map<String, Object> currentUser = getUserInfoByCookie(cookie);
            String currentEmail = (String) currentUser.get("email");
            if (currentEmail != null && !currentEmail.equals(email)) {
                jdbcTemplate.update("UPDATE [WhoDatIdols].[dbo].[Person] SET isVerified = 0 WHERE ID = [dbo].[ResolveUserIdByCookie](?)",
                        UUID.fromString(cookie));
            }
        } catch (Exception e) {
            // Ignore error
        }

        return jdbcTemplate.queryForMap(sql, UUID.fromString(cookie), nickname, name, surname, email);
    }

    /**
     * Creates a short-lived SSO Ticket for cross-domain single sign-on.
     */
    @SuppressWarnings("unchecked")
    public String createSsoTicket(String cookie, String targetPlatform) {
        try {
            Map<String, Object> result = jdbcTemplate.call(connection -> {
                var callableStatement = connection.prepareCall("{call CreateSsoTicket(?, ?)}");
                callableStatement.setObject(1, UUID.fromString(cookie));
                callableStatement.setString(2, targetPlatform);
                return callableStatement;
            }, new ArrayList<SqlParameter>());

            if (result.containsKey("#result-set-1")) {
                List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("#result-set-1");
                if (!rows.isEmpty()) {
                    Map<String, Object> row = rows.get(0);
                    Object res = row.get("Result");
                    boolean success = Boolean.TRUE.equals(res) || (res instanceof Number && ((Number) res).intValue() == 1);
                    if (success && row.get("Ticket") != null) {
                        return row.get("Ticket").toString();
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("createSsoTicket error: " + e.getMessage());
        }
        return null;
    }

    /**
     * Consumes an SSO Ticket, creates a platform session and returns user info + new cookie.
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> consumeSsoTicket(String ticket, String platform) {
        Map<String, Object> response = new HashMap<>();
        try {
            Map<String, Object> result = jdbcTemplate.call(connection -> {
                var callableStatement = connection.prepareCall("{call ConsumeSsoTicket(?, ?)}");
                callableStatement.setObject(1, UUID.fromString(ticket));
                callableStatement.setString(2, platform != null ? platform : "whodatidols");
                return callableStatement;
            }, new ArrayList<SqlParameter>());

            if (result.containsKey("#result-set-1")) {
                List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("#result-set-1");
                if (!rows.isEmpty()) {
                    Map<String, Object> row = rows.get(0);
                    for (String key : row.keySet()) {
                        String lower = key.toLowerCase();
                        if (lower.equals("result")) response.put("success", row.get(key));
                        else if (lower.equals("message")) response.put("message", row.get(key));
                        else if (lower.equals("cookie")) response.put("cookie", row.get(key));
                        else if (lower.equals("nickname")) response.put("nickname", row.get(key));
                        else if (lower.equals("userid")) response.put("userId", row.get(key));
                        response.put(key, row.get(key));
                    }
                    return response;
                }
            }
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "SSO bilet işleme hatası: " + e.getMessage());
            return response;
        }
        response.put("success", false);
        response.put("message", "Geçersiz veya süresi dolmuş bilet");
        return response;
    }

    public List<Person> findAllUsers() {
        ensureSchema();
        String sql = "SELECT ID, nickname, name, surname, email, isBanned, banReason, role, allowMessages, isVerified FROM [WhoDatIdols].[dbo].[Person] WHERE ISNULL(isDeleted, 0) = 0 ORDER BY nickname ASC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Person p = new Person();
            p.setId(UUID.fromString(rs.getString("ID")));
            p.setNickname(rs.getString("nickname"));
            p.setName(rs.getString("name"));
            p.setSurname(rs.getString("surname"));
            p.setEmail(rs.getString("email"));
            p.setBanned(rs.getBoolean("isBanned"));
            p.setBanReason(rs.getString("banReason"));
            p.setRole(rs.getString("role"));
            p.setAllowMessages(rs.getBoolean("allowMessages"));
            p.setVerified(rs.getBoolean("isVerified"));
            return p;
        });
    }

    public void updateUserRole(UUID userId, String role) {
        String sql = "UPDATE [WhoDatIdols].[dbo].[Person] SET role = ? WHERE ID = ?";
        jdbcTemplate.update(sql, role, userId.toString());
    }

    public void deleteUser(UUID userId) {
        if (userId == null) return;
        softDeleteAccount(userId, "ADMIN", "Yönetici tarafından silindi", 0);
    }

    /**
     * Soft-deletes a user account without removing the row from [Person] and archives
     * a snapshot into [DeletedAccounts]. If graceDays > 0, the user can recover the
     * account by signing in within that window.
     */
    public Map<String, Object> softDeleteAccount(UUID userId, String deletedBy, String reason, int graceDays) {
        Map<String, Object> result = new HashMap<>();
        if (userId == null) {
            result.put("success", false);
            result.put("message", "Geçersiz kullanıcı.");
            return result;
        }
        ensureSchema();

        Optional<Person> personOpt = findById(userId);
        if (personOpt.isEmpty()) {
            result.put("success", false);
            result.put("message", "Kullanıcı bulunamadı.");
            return result;
        }

        Person person = personOpt.get();
        String actor = (deletedBy == null || deletedBy.isBlank()) ? "SELF" : deletedBy.trim().toUpperCase();
        String cleanReason = (reason == null || reason.isBlank()) ? null : reason.trim();
        if (cleanReason != null && cleanReason.length() > 500) {
            cleanReason = cleanReason.substring(0, 500);
        }

        int effectiveGraceDays = Math.max(0, graceDays);
        boolean isRecoverable = effectiveGraceDays > 0;
        String status = isRecoverable ? "PENDING_DELETION" : "DELETED";

        // 1. Revoke active sessions, SSO tickets and push delivery
        try { jdbcTemplate.update("DELETE FROM [WhoDatIdols].[dbo].[UserSession] WHERE UserId = ?", userId); } catch (Exception ignored) {}
        try { jdbcTemplate.update("DELETE FROM [WhoDatIdols].[dbo].[SsoTicket] WHERE UserId = ?", userId); } catch (Exception ignored) {}
        try { jdbcTemplate.update("DELETE FROM [WhoDatIdols].[dbo].[VerificationCode] WHERE ID = ?", userId); } catch (Exception ignored) {}
        try { jdbcTemplate.update("DELETE FROM [WhoDatIdols].[dbo].[PushSubscriptions] WHERE UserId = ?", userId); } catch (Exception ignored) {}
        try { jdbcTemplate.update("DELETE FROM [WhoDatIdols].[dbo].[PushOutbox] WHERE UserId = ?", userId); } catch (Exception ignored) {}

        // 2. Mark account soft-deleted in Person (row is NEVER removed)
        jdbcTemplate.update(
                "UPDATE [WhoDatIdols].[dbo].[Person] SET isDeleted = 1, deletedAt = GETDATE(), deletionScheduledFor = DATEADD(DAY, ?, GETDATE()), cookie = NULL WHERE ID = ?",
                effectiveGraceDays, userId.toString());

        // 3. Supersede any previous open deletion records for the same user
        jdbcTemplate.update(
                "UPDATE [WhoDatIdols].[dbo].[DeletedAccounts] SET RecoveryToken = NULL, RecoveryTokenExpiresAt = NULL WHERE UserId = ? AND Status = 'PENDING_DELETION'",
                userId);

        // 4. Archive snapshot into separate DeletedAccounts table
        java.sql.Timestamp originalCreatedTs = person.getCreatedAt() != null ? java.sql.Timestamp.from(person.getCreatedAt()) : null;
        jdbcTemplate.update("""
                INSERT INTO [WhoDatIdols].[dbo].[DeletedAccounts]
                    ([UserId], [Nickname], [Name], [Surname], [Email], [Role], [IsVerified], [IsBanned], [BanReason], [Bio],
                     [OriginalCreatedAt], [DeletedAt], [RecoveryDeadline], [FinalizedAt], [DeletedBy], [DeletedReason], [Status])
                VALUES
                    (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, GETDATE(), DATEADD(DAY, ?, GETDATE()),
                     CASE WHEN ? = 0 THEN GETDATE() ELSE NULL END, ?, ?, ?)
                """,
                userId,
                person.getNickname(),
                person.getName(),
                person.getSurname(),
                person.getEmail(),
                person.getRole(),
                person.isVerified() ? 1 : 0,
                person.isBanned() ? 1 : 0,
                person.getBanReason(),
                person.getBio(),
                originalCreatedTs,
                effectiveGraceDays,
                effectiveGraceDays,
                actor,
                cleanReason,
                status);

        result.put("success", true);
        result.put("graceDays", effectiveGraceDays);
        result.put("recoveryDeadline", Instant.now().plusSeconds(effectiveGraceDays * 86400L).toString());
        result.put("message", isRecoverable
                ? "Hesabınız silinme sürecine alındı ve silinen hesaplar arşivine kaydedildi. " + effectiveGraceDays + " gün içinde tekrar giriş yaparak hesabınızı kurtarabilirsiniz."
                : "Hesap silinen hesaplar arşivine taşındı.");
        return result;
    }

    private UUID issueRecoveryToken(UUID userId) {
        ensureSchema();
        UUID token = UUID.randomUUID();

        int updated = jdbcTemplate.update("""
                UPDATE [WhoDatIdols].[dbo].[DeletedAccounts]
                SET RecoveryToken = ?, RecoveryTokenExpiresAt = DATEADD(MINUTE, ?, GETDATE())
                WHERE ID = (
                    SELECT TOP 1 ID FROM [WhoDatIdols].[dbo].[DeletedAccounts]
                    WHERE UserId = ? AND Status = 'PENDING_DELETION'
                    ORDER BY DeletedAt DESC
                )
                """, token, RECOVERY_TOKEN_TTL_MINUTES, userId);

        // Defensive backfill if a Person row was marked deleted without a DeletedAccounts entry
        if (updated == 0) {
            findById(userId).ifPresent(person -> {
                java.sql.Timestamp originalCreatedTs = person.getCreatedAt() != null ? java.sql.Timestamp.from(person.getCreatedAt()) : null;
                java.sql.Timestamp deletedTs = person.getDeletedAt() != null ? java.sql.Timestamp.from(person.getDeletedAt()) : new java.sql.Timestamp(System.currentTimeMillis());
                java.sql.Timestamp deadlineTs = person.getDeletionScheduledFor() != null ? java.sql.Timestamp.from(person.getDeletionScheduledFor()) : new java.sql.Timestamp(System.currentTimeMillis() + DEFAULT_RECOVERY_GRACE_DAYS * 86400_000L);
                jdbcTemplate.update("""
                        INSERT INTO [WhoDatIdols].[dbo].[DeletedAccounts]
                            ([UserId], [Nickname], [Name], [Surname], [Email], [Role], [IsVerified], [IsBanned], [BanReason], [Bio],
                             [OriginalCreatedAt], [DeletedAt], [RecoveryDeadline], [DeletedBy], [Status], [RecoveryToken], [RecoveryTokenExpiresAt])
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'SELF', 'PENDING_DELETION', ?, DATEADD(MINUTE, ?, GETDATE()))
                        """,
                        userId, person.getNickname(), person.getName(), person.getSurname(), person.getEmail(),
                        person.getRole(), person.isVerified() ? 1 : 0, person.isBanned() ? 1 : 0, person.getBanReason(),
                        person.getBio(), originalCreatedTs, deletedTs, deadlineTs, token, RECOVERY_TOKEN_TTL_MINUTES);
            });
        }
        return token;
    }

    public Map<String, Object> recoverAccountByToken(String recoveryTokenStr, String platform) {
        Map<String, Object> response = new HashMap<>();
        if (recoveryTokenStr == null || recoveryTokenStr.isBlank()) {
            response.put("success", false);
            response.put("message", "Kurtarma anahtarı eksik.");
            return response;
        }
        UUID recoveryToken;
        try {
            recoveryToken = UUID.fromString(recoveryTokenStr.trim());
        } catch (IllegalArgumentException e) {
            response.put("success", false);
            response.put("message", "Geçersiz kurtarma anahtarı.");
            return response;
        }

        ensureSchema();

        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT TOP 1 DA.ID AS RecordId, DA.UserId, P.nickname, ISNULL(P.isBanned, 0) AS isBanned, P.banReason,
                       ISNULL(P.isDeleted, 0) AS isDeleted
                FROM [WhoDatIdols].[dbo].[DeletedAccounts] DA
                INNER JOIN [WhoDatIdols].[dbo].[Person] P ON P.ID = DA.UserId
                WHERE DA.RecoveryToken = ?
                  AND DA.Status = 'PENDING_DELETION'
                  AND DA.RecoveryTokenExpiresAt >= GETDATE()
                  AND DA.RecoveryDeadline >= GETDATE()
                  AND P.deletionScheduledFor >= GETDATE()
                """, recoveryToken);

        if (rows.isEmpty()) {
            response.put("success", false);
            response.put("message", "Kurtarma süresi dolmuş veya geçersiz. Lütfen tekrar giriş yapmayı deneyin.");
            return response;
        }

        Map<String, Object> row = rows.get(0);
        UUID recordId = UUID.fromString(row.get("RecordId").toString());
        UUID userId = UUID.fromString(row.get("UserId").toString());
        String nickname = row.get("nickname") != null ? row.get("nickname").toString() : "";
        Object bannedObj = row.get("isBanned");
        boolean isBanned = Boolean.TRUE.equals(bannedObj) || (bannedObj instanceof Number n && n.intValue() == 1);

        if (isBanned) {
            jdbcTemplate.update(
                    "UPDATE [WhoDatIdols].[dbo].[DeletedAccounts] SET RecoveryToken = NULL, RecoveryTokenExpiresAt = NULL WHERE ID = ?",
                    recordId);
            response.put("success", false);
            response.put("isBanned", true);
            response.put("banReason", row.get("banReason"));
            response.put("message", row.get("banReason") != null ? row.get("banReason").toString() : "Hesabınız askıya alınmıştır.");
            return response;
        }

        UUID newCookie = UUID.randomUUID();
        jdbcTemplate.update(
                "UPDATE [WhoDatIdols].[dbo].[Person] SET isDeleted = 0, deletedAt = NULL, deletionScheduledFor = NULL, cookie = ? WHERE ID = ?",
                newCookie, userId.toString());

        jdbcTemplate.update(
                "UPDATE [WhoDatIdols].[dbo].[DeletedAccounts] SET Status = 'RESTORED', RestoredAt = GETDATE(), RestoredBy = 'SELF', RecoveryToken = NULL, RecoveryTokenExpiresAt = NULL WHERE ID = ?",
                recordId);

        jdbcTemplate.update("""
                INSERT INTO [WhoDatIdols].[dbo].[UserSession] ([UserId], [Token], [Platform], [CreatedAt], [LastActiveAt])
                VALUES (?, ?, ?, GETDATE(), GETDATE())
                """, userId, newCookie, platform != null ? platform : "whodatidols");

        response.put("success", true);
        response.put("nickname", nickname);
        response.put("cookie", newCookie.toString());
        response.put("message", "Hesabınız başarıyla kurtarıldı! Tekrar hoş geldiniz.");
        return response;
    }

    public Map<String, Object> adminRestoreAccount(UUID userId, String restoredBy) {
        Map<String, Object> response = new HashMap<>();
        if (userId == null) {
            response.put("success", false);
            response.put("message", "Geçersiz kullanıcı.");
            return response;
        }
        ensureSchema();

        int updatedPerson = jdbcTemplate.update(
                "UPDATE [WhoDatIdols].[dbo].[Person] SET isDeleted = 0, deletedAt = NULL, deletionScheduledFor = NULL WHERE ID = ?",
                userId.toString());
        if (updatedPerson == 0) {
            response.put("success", false);
            response.put("message", "Kullanıcı veritabanında bulunamadı.");
            return response;
        }

        jdbcTemplate.update("""
                UPDATE [WhoDatIdols].[dbo].[DeletedAccounts]
                SET Status = 'RESTORED', RestoredAt = GETDATE(), RestoredBy = ?, RecoveryToken = NULL, RecoveryTokenExpiresAt = NULL
                WHERE UserId = ? AND Status IN ('PENDING_DELETION', 'DELETED')
                """, (restoredBy == null || restoredBy.isBlank()) ? "ADMIN" : restoredBy.trim(), userId);

        response.put("success", true);
        response.put("message", "Hesap başarıyla geri yüklendi.");
        return response;
    }

    public List<DeletedAccount> findAllDeletedAccounts() {
        ensureSchema();
        finalizeExpiredDeletedAccounts();
        String sql = """
                SELECT DA.ID, DA.UserId, DA.Nickname, DA.Name, DA.Surname, DA.Email, DA.Role, DA.IsVerified, DA.IsBanned,
                       DA.BanReason, DA.Bio, DA.OriginalCreatedAt, DA.DeletedAt, DA.RecoveryDeadline, DA.FinalizedAt,
                       DA.RestoredAt, DA.DeletedBy, DA.DeletedReason, DA.Status, DA.RestoredBy,
                       CASE WHEN DA.Status = 'PENDING_DELETION' AND DA.RecoveryDeadline >= GETDATE() THEN 1 ELSE 0 END AS Recoverable
                FROM [WhoDatIdols].[dbo].[DeletedAccounts] DA
                ORDER BY DA.DeletedAt DESC
                """;
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            DeletedAccount d = new DeletedAccount();
            d.setId(UUID.fromString(rs.getString("ID")));
            d.setUserId(UUID.fromString(rs.getString("UserId")));
            d.setNickname(rs.getString("Nickname"));
            d.setName(rs.getString("Name"));
            d.setSurname(rs.getString("Surname"));
            d.setEmail(rs.getString("Email"));
            d.setRole(rs.getString("Role"));
            d.setVerified(rs.getBoolean("IsVerified"));
            d.setBanned(rs.getBoolean("IsBanned"));
            d.setBanReason(rs.getString("BanReason"));
            d.setBio(rs.getString("Bio"));
            java.sql.Timestamp origTs = rs.getTimestamp("OriginalCreatedAt");
            if (origTs != null) d.setOriginalCreatedAt(origTs.toInstant());
            java.sql.Timestamp delTs = rs.getTimestamp("DeletedAt");
            if (delTs != null) d.setDeletedAt(delTs.toInstant());
            java.sql.Timestamp recTs = rs.getTimestamp("RecoveryDeadline");
            if (recTs != null) d.setRecoveryDeadline(recTs.toInstant());
            java.sql.Timestamp finTs = rs.getTimestamp("FinalizedAt");
            if (finTs != null) d.setFinalizedAt(finTs.toInstant());
            java.sql.Timestamp resTs = rs.getTimestamp("RestoredAt");
            if (resTs != null) d.setRestoredAt(resTs.toInstant());
            d.setDeletedBy(rs.getString("DeletedBy"));
            d.setDeletedReason(rs.getString("DeletedReason"));
            d.setStatus(rs.getString("Status"));
            d.setRestoredBy(rs.getString("RestoredBy"));
            d.setRecoverable(rs.getBoolean("Recoverable"));
            return d;
        });
    }

    /**
     * Marks expired self-deleted accounts as permanently moved to DeletedAccounts (Status='DELETED')
     * while keeping the rows intact in both [Person] and [DeletedAccounts].
     */
    public int finalizeExpiredDeletedAccounts() {
        ensureSchema();
        return jdbcTemplate.update("""
                UPDATE [WhoDatIdols].[dbo].[DeletedAccounts]
                SET Status = 'DELETED', FinalizedAt = ISNULL(FinalizedAt, GETDATE()), RecoveryToken = NULL, RecoveryTokenExpiresAt = NULL
                WHERE Status = 'PENDING_DELETION' AND RecoveryDeadline < GETDATE()
                """);
    }

    public void toggleUserBanStatus(UUID userId, boolean ban, String reason) {
        String sql = "UPDATE [WhoDatIdols].[dbo].[Person] SET isBanned = ?, banReason = ? " +
                (ban ? ", cookie = NULL " : "") +
                "WHERE ID = ?";
        jdbcTemplate.update(sql, ban ? 1 : 0, reason, userId.toString());
        if (ban) {
            jdbcTemplate.update("DELETE FROM [WhoDatIdols].[dbo].[UserSession] WHERE UserId = ?", userId);
        }
    }

    public void ensureSchema() {
        if (schemaEnsured) return;
        synchronized (PersonRepository.class) {
            if (schemaEnsured) return;
            try {
            // Columns on Person
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'role') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD role NVARCHAR(50) DEFAULT 'USER'");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'allowMessages') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD allowMessages BIT DEFAULT 1");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'isVerified') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD isVerified BIT DEFAULT 0");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'bio') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD bio NVARCHAR(500) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'createdAt') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD createdAt DATETIME DEFAULT GETDATE()");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'showWatchHistory') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD showWatchHistory BIT DEFAULT 1");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'showLists') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD showLists BIT DEFAULT 1");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'showComments') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD showComments BIT DEFAULT 1");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'showRequests') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD showRequests BIT DEFAULT 1");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'isProfilePublic') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD isProfilePublic BIT DEFAULT 1");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'avatarFrame') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD avatarFrame NVARCHAR(64) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'profileTitle') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD profileTitle NVARCHAR(64) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'frameColor') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD frameColor NVARCHAR(16) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'bannerTheme') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD bannerTheme NVARCHAR(64) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'bannerColor1') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD bannerColor1 NVARCHAR(16) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'bannerColor2') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD bannerColor2 NVARCHAR(16) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'nickColor') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD nickColor NVARCHAR(16) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'nickGlow') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD nickGlow NVARCHAR(16) NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'isDeleted') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD isDeleted BIT DEFAULT 0");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'deletedAt') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD deletedAt DATETIME NULL");
            executeSqlWithRetry(
                    "IF NOT EXISTS (SELECT * FROM sys.columns WHERE object_id = OBJECT_ID('[WhoDatIdols].[dbo].[Person]') AND name = 'deletionScheduledFor') ALTER TABLE [WhoDatIdols].[dbo].[Person] ADD deletionScheduledFor DATETIME NULL");

            // DeletedAccounts archive table
            executeSqlWithRetry("""
                IF NOT EXISTS (SELECT * FROM sysobjects WHERE name='DeletedAccounts' AND xtype='U')
                BEGIN
                    CREATE TABLE [dbo].[DeletedAccounts] (
                        [ID] UNIQUEIDENTIFIER NOT NULL DEFAULT NEWID() PRIMARY KEY,
                        [UserId] UNIQUEIDENTIFIER NOT NULL,
                        [Nickname] NVARCHAR(100) NULL,
                        [Name] NVARCHAR(100) NULL,
                        [Surname] NVARCHAR(100) NULL,
                        [Email] NVARCHAR(255) NULL,
                        [Role] NVARCHAR(50) NULL,
                        [IsVerified] BIT NOT NULL DEFAULT 0,
                        [IsBanned] BIT NOT NULL DEFAULT 0,
                        [BanReason] NVARCHAR(500) NULL,
                        [Bio] NVARCHAR(500) NULL,
                        [OriginalCreatedAt] DATETIME NULL,
                        [DeletedAt] DATETIME NOT NULL DEFAULT GETDATE(),
                        [RecoveryDeadline] DATETIME NOT NULL,
                        [FinalizedAt] DATETIME NULL,
                        [RestoredAt] DATETIME NULL,
                        [DeletedBy] NVARCHAR(50) NOT NULL DEFAULT 'SELF',
                        [DeletedReason] NVARCHAR(500) NULL,
                        [Status] NVARCHAR(32) NOT NULL DEFAULT 'PENDING_DELETION',
                        [RecoveryToken] UNIQUEIDENTIFIER NULL,
                        [RecoveryTokenExpiresAt] DATETIME NULL,
                        [RestoredBy] NVARCHAR(50) NULL
                    );
                    CREATE NONCLUSTERED INDEX [IX_DeletedAccounts_UserId] ON [dbo].[DeletedAccounts]([UserId]);
                    CREATE NONCLUSTERED INDEX [IX_DeletedAccounts_Status] ON [dbo].[DeletedAccounts]([Status]);
                    CREATE NONCLUSTERED INDEX [IX_DeletedAccounts_RecoveryToken] ON [dbo].[DeletedAccounts]([RecoveryToken]);
                END
            """);

            // UserSession table
            executeSqlWithRetry("""
                IF NOT EXISTS (SELECT * FROM sysobjects WHERE name='UserSession' AND xtype='U')
                BEGIN
                    CREATE TABLE [dbo].[UserSession] (
                        [ID] UNIQUEIDENTIFIER NOT NULL DEFAULT NEWID() PRIMARY KEY,
                        [UserId] UNIQUEIDENTIFIER NOT NULL,
                        [Token] UNIQUEIDENTIFIER NOT NULL,
                        [Platform] NVARCHAR(50) NULL DEFAULT 'whodatidols',
                        [CreatedAt] DATETIME NOT NULL DEFAULT GETDATE(),
                        [LastActiveAt] DATETIME NOT NULL DEFAULT GETDATE(),
                        CONSTRAINT [FK_UserSession_Person] FOREIGN KEY ([UserId]) REFERENCES [dbo].[Person]([ID]) ON DELETE CASCADE
                    );
                    CREATE UNIQUE NONCLUSTERED INDEX [IX_UserSession_Token] ON [dbo].[UserSession]([Token]);
                    CREATE NONCLUSTERED INDEX [IX_UserSession_UserId] ON [dbo].[UserSession]([UserId]);
                END
            """);

            // SsoTicket table
            executeSqlWithRetry("""
                IF NOT EXISTS (SELECT * FROM sysobjects WHERE name='SsoTicket' AND xtype='U')
                BEGIN
                    CREATE TABLE [dbo].[SsoTicket] (
                        [Ticket] UNIQUEIDENTIFIER NOT NULL PRIMARY KEY,
                        [UserId] UNIQUEIDENTIFIER NOT NULL,
                        [TargetPlatform] NVARCHAR(50) NULL,
                        [ExpiresAt] DATETIME NOT NULL,
                        [CreatedAt] DATETIME NOT NULL DEFAULT GETDATE(),
                        CONSTRAINT [FK_SsoTicket_Person] FOREIGN KEY ([UserId]) REFERENCES [dbo].[Person]([ID]) ON DELETE CASCADE
                    );
                    CREATE NONCLUSTERED INDEX [IX_SsoTicket_ExpiresAt] ON [dbo].[SsoTicket]([ExpiresAt]);
                END
            """);

            // ResolveUserIdByCookie function
            executeSqlWithRetry("""
                CREATE OR ALTER FUNCTION [dbo].[ResolveUserIdByCookie](@cookie UNIQUEIDENTIFIER)
                RETURNS UNIQUEIDENTIFIER
                AS
                BEGIN
                    IF @cookie IS NULL RETURN NULL;
                    DECLARE @UserId UNIQUEIDENTIFIER;

                    SELECT TOP 1 @UserId = ID FROM [dbo].[Person] WHERE cookie = @cookie AND ISNULL(isDeleted, 0) = 0;

                    IF @UserId IS NULL
                    BEGIN
                        SELECT TOP 1 @UserId = US.UserId
                        FROM [dbo].[UserSession] US
                        INNER JOIN [dbo].[Person] P ON P.ID = US.UserId
                        WHERE US.Token = @cookie AND ISNULL(P.isDeleted, 0) = 0;
                    END

                    RETURN @UserId;
                END;
            """);

            // CreateSsoTicket Procedure
            executeSqlWithRetry("""
                CREATE OR ALTER PROCEDURE [dbo].[CreateSsoTicket]
                    @Cookie UNIQUEIDENTIFIER,
                    @TargetPlatform NVARCHAR(50) = NULL
                AS
                BEGIN
                    SET NOCOUNT ON;
                    DECLARE @UserId UNIQUEIDENTIFIER = [dbo].[ResolveUserIdByCookie](@Cookie);

                    IF @UserId IS NULL
                    BEGIN
                        SELECT CAST(0 AS BIT) AS Result, 'Gecersiz oturum' AS Message, NULL AS Ticket;
                        RETURN;
                    END

                    DECLARE @Ticket UNIQUEIDENTIFIER = NEWID();
                    INSERT INTO [dbo].[SsoTicket] ([Ticket], [UserId], [TargetPlatform], [ExpiresAt], [CreatedAt])
                    VALUES (@Ticket, @UserId, @TargetPlatform, DATEADD(SECOND, 120, GETDATE()), GETDATE());

                    DELETE FROM [dbo].[SsoTicket] WHERE ExpiresAt < GETDATE();

                    SELECT CAST(1 AS BIT) AS Result, 'Bilet olusturuldu' AS Message, @Ticket AS Ticket;
                END;
            """);

            // ConsumeSsoTicket Procedure
            executeSqlWithRetry("""
                CREATE OR ALTER PROCEDURE [dbo].[ConsumeSsoTicket]
                    @Ticket UNIQUEIDENTIFIER,
                    @Platform NVARCHAR(50) = 'whodatidols'
                AS
                BEGIN
                    SET NOCOUNT ON;
                    DECLARE @UserId UNIQUEIDENTIFIER, @TargetPlatform NVARCHAR(50);

                    SELECT @UserId = UserId, @TargetPlatform = TargetPlatform
                    FROM [dbo].[SsoTicket]
                    WHERE Ticket = @Ticket AND ExpiresAt >= GETDATE();

                    IF @UserId IS NULL
                    BEGIN
                        SELECT CAST(0 AS BIT) AS Result, 'Gecersiz veya suresi dolmus SSO bileti' AS Message, NULL AS Nickname, NULL AS Cookie;
                        RETURN;
                    END

                    DELETE FROM [dbo].[SsoTicket] WHERE Ticket = @Ticket;

                    DECLARE @Nickname NVARCHAR(50), @IsBanned BIT, @BanReason NVARCHAR(500), @IsDeleted BIT;
                    SELECT @Nickname = Nickname, @IsBanned = ISNULL(isBanned, 0), @BanReason = banReason, @IsDeleted = ISNULL(isDeleted, 0)
                    FROM [dbo].[Person] WHERE ID = @UserId;

                    IF @IsDeleted = 1
                    BEGIN
                        SELECT CAST(0 AS BIT) AS Result, 'Bu hesap silinme sürecinde veya silinmiştir' AS Message, NULL AS Nickname, NULL AS Cookie;
                        RETURN;
                    END

                    IF @IsBanned = 1
                    BEGIN
                        SELECT CAST(0 AS BIT) AS Result, ISNULL(@BanReason, 'Hesabiniz askiya alinmistir') AS Message, NULL AS Nickname, NULL AS Cookie;
                        RETURN;
                    END

                    DECLARE @NewToken UNIQUEIDENTIFIER = NEWID();
                    INSERT INTO [dbo].[UserSession] ([UserId], [Token], [Platform], [CreatedAt], [LastActiveAt])
                    VALUES (@UserId, @NewToken, ISNULL(@Platform, 'whodatidols'), GETDATE(), GETDATE());

                    SELECT CAST(1 AS BIT) AS Result, 'SSO giris basarili' AS Message, @Nickname AS Nickname, @NewToken AS Cookie, @UserId AS UserId;
                END;
            """);

            // LoginAndSetCookie Procedure (Multi-Session & Multi-Platform Support)
            executeSqlWithRetry("""
                CREATE OR ALTER PROCEDURE [dbo].[LoginAndSetCookie]
                    @UsernameOrEmail NVARCHAR(255),
                    @Password NVARCHAR(255),
                    @Platform NVARCHAR(50) = 'whodatidols'
                AS
                BEGIN
                    SET NOCOUNT ON;
                    DECLARE @UserId UNIQUEIDENTIFIER, @Nickname NVARCHAR(50), @NewCookie UNIQUEIDENTIFIER, @IsBanned BIT, @BanReason NVARCHAR(500), @IsDeleted BIT, @DeletionScheduledFor DATETIME;

                    SELECT @UserId = ID, @Nickname = Nickname, @IsBanned = ISNULL(isBanned, 0), @BanReason = banReason,
                           @IsDeleted = ISNULL(isDeleted, 0), @DeletionScheduledFor = deletionScheduledFor
                    FROM [dbo].[Person]
                    WHERE (Email = @UsernameOrEmail OR Nickname = @UsernameOrEmail) AND Password = @Password;

                    IF @UserId IS NOT NULL
                    BEGIN
                        IF @IsDeleted = 1
                        BEGIN
                            IF @DeletionScheduledFor IS NOT NULL AND @DeletionScheduledFor >= GETDATE()
                            BEGIN
                                SELECT CAST(0 AS BIT) as Result,
                                       N'Hesabınız silinme sürecinde. 3 gün içinde giriş yaparak kurtarabilirsiniz.' as Message,
                                       @Nickname as Nickname,
                                       @UserId as UserId,
                                       CAST(1 AS BIT) as IsDeleted,
                                       CAST(1 AS BIT) as RecoveryEligible,
                                       DATEDIFF(SECOND, GETDATE(), @DeletionScheduledFor) as RemainingSeconds,
                                       @DeletionScheduledFor as RecoveryDeadline;
                                RETURN;
                            END
                            ELSE
                            BEGIN
                                SELECT CAST(0 AS BIT) as Result,
                                       N'Bu hesabın 3 günlük kurtarma süresi dolmuştur. Hesap silinen hesaplara taşınmıştır.' as Message,
                                       @Nickname as Nickname,
                                       @UserId as UserId,
                                       CAST(1 AS BIT) as IsDeleted,
                                       CAST(0 AS BIT) as RecoveryEligible,
                                       0 as RemainingSeconds,
                                       @DeletionScheduledFor as RecoveryDeadline;
                                RETURN;
                            END
                        END

                        IF @IsBanned = 1
                        BEGIN
                            SELECT CAST(0 AS BIT) as Result, ISNULL(@BanReason, 'Hesabiniz askiya alinmistir') as Message;
                            RETURN;
                        END

                        SET @NewCookie = NEWID();

                        INSERT INTO [dbo].[UserSession] ([UserId], [Token], [Platform], [CreatedAt], [LastActiveAt])
                        VALUES (@UserId, @NewCookie, ISNULL(@Platform, 'whodatidols'), GETDATE(), GETDATE());

                        UPDATE [dbo].[Person] SET cookie = @NewCookie WHERE ID = @UserId;

                        DELETE FROM [dbo].[UserSession]
                        WHERE UserId = @UserId AND LastActiveAt < DATEADD(DAY, -30, GETDATE());

                        SELECT CAST(1 AS BIT) as Result, 'Giris basarili' as Message, @Nickname as Nickname, @NewCookie as Cookie;
                    END
                    ELSE
                        SELECT CAST(0 AS BIT) as Result, 'Hatali kullanici adi veya sifre' as Message;
                END;
            """);

            // RegisterUser Procedure (Multi-Platform Support)
            executeSqlWithRetry("""
                CREATE OR ALTER PROCEDURE [dbo].[RegisterUser]
                    @Nickname NVARCHAR(50),
                    @Name NVARCHAR(100),
                    @Surname NVARCHAR(100),
                    @Email NVARCHAR(255),
                    @Password NVARCHAR(255),
                    @Platform NVARCHAR(50) = 'whodatidols'
                AS
                BEGIN
                    SET NOCOUNT ON;
                    IF EXISTS (SELECT 1 FROM [dbo].[Person] WHERE Nickname = @Nickname OR Email = @Email)
                    BEGIN
                        SELECT CAST(0 AS BIT) as Result, 'Kullanici adi veya E-posta zaten kullanimda.' as Message;
                        RETURN;
                    END
                    
                    DECLARE @UserId UNIQUEIDENTIFIER = NEWID();
                    DECLARE @NewCookie UNIQUEIDENTIFIER = NEWID();

                    INSERT INTO [dbo].[Person] (ID, Nickname, Name, Surname, Email, Password, cookie, role, isVerified, isBanned, allowMessages)
                    VALUES (@UserId, @Nickname, @Name, @Surname, @Email, @Password, @NewCookie, 'USER', 0, 0, 1);

                    INSERT INTO [dbo].[UserSession] ([UserId], [Token], [Platform], [CreatedAt], [LastActiveAt])
                    VALUES (@UserId, @NewCookie, ISNULL(@Platform, 'whodatidols'), GETDATE(), GETDATE());
                    
                    SELECT CAST(1 AS BIT) as Result, 'Kayit basarili.' as Message, @Nickname as Nickname, @NewCookie as Cookie;
                END;
            """);

            // Ensure existing users have defaults set correctly
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET allowMessages = 1 WHERE allowMessages IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET isBanned = 0 WHERE isBanned IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET role = 'USER' WHERE role IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET isVerified = 0 WHERE isVerified IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET createdAt = GETDATE() WHERE createdAt IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET showWatchHistory = 1 WHERE showWatchHistory IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET showLists = 1 WHERE showLists IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET showComments = 1 WHERE showComments IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET showRequests = 1 WHERE showRequests IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET isProfilePublic = 1 WHERE isProfilePublic IS NULL");
            executeSqlWithRetry("UPDATE [WhoDatIdols].[dbo].[Person] SET isDeleted = 0 WHERE isDeleted IS NULL");
            schemaEnsured = true;
        } catch (Exception e) {
            System.err.println("PersonRepository ensureSchema error: " + e.getMessage());
        }
        }
    }

    private void executeSqlWithRetry(String sql) {
        int maxRetries = 3;
        for (int i = 0; i < maxRetries; i++) {
            try {
                jdbcTemplate.execute(sql);
                return;
            } catch (Exception e) {
                if (i == maxRetries - 1) {
                    throw e;
                }
                try {
                    Thread.sleep(250);
                } catch (InterruptedException ignored) {}
            }
        }
    }

    public void logoutUser(String cookie) {
        if (cookie == null || cookie.isBlank()) return;
        try {
            ensureSchema();
            UUID token = UUID.fromString(cookie.trim());
            jdbcTemplate.update("DELETE FROM [WhoDatIdols].[dbo].[UserSession] WHERE Token = ?", token);
            jdbcTemplate.update("UPDATE [WhoDatIdols].[dbo].[Person] SET cookie = NULL WHERE cookie = ?", token);
        } catch (Exception e) {
            System.err.println("Logout user error: " + e.getMessage());
        }
    }

    public void updateAllowMessages(UUID userId, boolean allow) {
        ensureSchema();
        String sql = "UPDATE [WhoDatIdols].[dbo].[Person] SET allowMessages = ? WHERE ID = ?";
        jdbcTemplate.update(sql, allow ? 1 : 0, userId.toString());
    }

    public void updateAllowMessagesByCookie(String cookie, boolean allow) {
        ensureSchema();
        String sql = "UPDATE [WhoDatIdols].[dbo].[Person] SET allowMessages = ? WHERE ID = [dbo].[ResolveUserIdByCookie](?)";
        jdbcTemplate.update(sql, allow ? 1 : 0, UUID.fromString(cookie));
    }

    public void updateBio(UUID userId, String bio) {
        ensureSchema();
        String sql = "UPDATE [WhoDatIdols].[dbo].[Person] SET bio = ? WHERE ID = ?";
        jdbcTemplate.update(sql, bio, userId.toString());
    }

    public void updatePrivacySettings(UUID userId, boolean isProfilePublic, boolean showWatchHistory, boolean showLists,
            boolean showComments, boolean showRequests) {
        ensureSchema();
        String sql = "UPDATE [WhoDatIdols].[dbo].[Person] SET isProfilePublic = ?, showWatchHistory = ?, showLists = ?, showComments = ?, showRequests = ? WHERE ID = ?";
        jdbcTemplate.update(sql, isProfilePublic ? 1 : 0, showWatchHistory ? 1 : 0, showLists ? 1 : 0,
                showComments ? 1 : 0, showRequests ? 1 : 0, userId.toString());
    }

    public void updateCosmetics(UUID userId, String avatarFrame, String profileTitle) {
        ensureSchema();
        String sql = "UPDATE [WhoDatIdols].[dbo].[Person] SET avatarFrame = ?, profileTitle = ? WHERE ID = ?";
        jdbcTemplate.update(sql, avatarFrame, profileTitle, userId.toString());
    }

    public void updateCosmetics(UUID userId,
                                String avatarFrame,
                                String profileTitle,
                                String frameColor,
                                String bannerTheme,
                                String bannerColor1,
                                String bannerColor2,
                                String nickColor,
                                String nickGlow) {
        ensureSchema();
        String sql = "UPDATE [WhoDatIdols].[dbo].[Person] SET avatarFrame = ?, profileTitle = ?, frameColor = ?, bannerTheme = ?, bannerColor1 = ?, bannerColor2 = ?, nickColor = ?, nickGlow = ? WHERE ID = ?";
        jdbcTemplate.update(sql, avatarFrame, profileTitle, frameColor, bannerTheme, bannerColor1, bannerColor2, nickColor, nickGlow, userId.toString());
    }

    public List<Person> searchUsersForMessaging(String query, String excludeNickname) {
        ensureSchema();
        String sql = "SELECT ID, nickname, name, surname, role, isVerified FROM [WhoDatIdols].[dbo].[Person] " +
                "WHERE (nickname LIKE ? OR name LIKE ? OR surname LIKE ?) " +
                "AND (allowMessages = 1 OR allowMessages IS NULL) " +
                "AND (isBanned = 0 OR isBanned IS NULL) " +
                "AND (isDeleted = 0 OR isDeleted IS NULL) " +
                "AND nickname != ? " +
                "ORDER BY nickname ASC";
        String searchPattern = "%" + query + "%";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Person p = new Person();
            p.setId(UUID.fromString(rs.getString("ID")));
            p.setNickname(rs.getString("nickname"));
            p.setName(rs.getString("name"));
            p.setSurname(rs.getString("surname"));
            p.setRole(rs.getString("role"));
            p.setVerified(rs.getBoolean("isVerified"));
            return p;
        }, searchPattern, searchPattern, searchPattern, excludeNickname);
    }
}
