package com.ses.whodatidols.service;

import com.ses.whodatidols.repository.AccountLinkRepository;
import com.ses.whodatidols.repository.AccountLinkRepository.AccessLogEntry;
import com.ses.whodatidols.repository.AccountLinkRepository.LinkDecision;
import com.ses.whodatidols.repository.BannedIpRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.util.ClientAccessHelper;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

@Service
public class AccountLinkService {

    private static final int DEFAULT_LOOKBACK_DAYS = 180;
    private static final long ACTIVITY_THROTTLE_MS = 30L * 60L * 1000L; // 30 min
    private static final int MAX_THROTTLE_CACHE = 20_000;
    private static final Set<String> PROTECTED_ROLES = Set.of("SUPER_ADMIN", "KURUCU", "GELISTIRICI");

    private final AccountLinkRepository accountLinkRepository;
    private final PersonRepository personRepository;
    private final BannedIpRepository bannedIpRepository;

    private final ConcurrentHashMap<String, Long> activityThrottle = new ConcurrentHashMap<>();
    private final ExecutorService executor = new ThreadPoolExecutor(
            1, 1,
            0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(512),
            r -> {
                Thread t = new Thread(r, "account-link-writer");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.DiscardOldestPolicy()
    );

    @Autowired
    public AccountLinkService(AccountLinkRepository accountLinkRepository,
                              PersonRepository personRepository,
                              BannedIpRepository bannedIpRepository) {
        this.accountLinkRepository = accountLinkRepository;
        this.personRepository = personRepository;
        this.bannedIpRepository = bannedIpRepository;
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    public void recordAuthEvent(HttpServletRequest request,
                                HttpServletResponse response,
                                Object userIdHint,
                                String cookieVal,
                                String platform,
                                String eventType) {
        if (request == null) return;
        String ip = ClientAccessHelper.extractClientIp(request);
        if (!ClientAccessHelper.isTrackableIp(ip)) return;

        String deviceToken = ClientAccessHelper.getOrCreateDeviceToken(request, response);
        String ua = request.getHeader("User-Agent");
        String uaHash = ClientAccessHelper.hashUserAgent(ua);
        String summary = ClientAccessHelper.summarizeUserAgent(ua);
        UUID parsedHint = tryParseUuid(userIdHint);

        enqueueWrite(parsedHint, cookieVal, ip, platform, eventType, uaHash, summary, deviceToken);
    }

    public void recordActivity(HttpServletRequest request, UUID userId, String platform) {
        if (request == null || userId == null) return;
        String ip = ClientAccessHelper.extractClientIp(request);
        if (!ClientAccessHelper.isTrackableIp(ip)) return;

        String deviceToken = ClientAccessHelper.readDeviceToken(request);
        String ua = request.getHeader("User-Agent");
        String uaHash = ClientAccessHelper.hashUserAgent(ua);
        String throttleKey = userId + "|" + ip + "|" + platform + "|" + uaHash + "|" + deviceToken;

        long now = System.currentTimeMillis();
        Long last = activityThrottle.get(throttleKey);
        if (last != null && (now - last) < ACTIVITY_THROTTLE_MS) {
            return;
        }
        if (activityThrottle.size() > MAX_THROTTLE_CACHE) {
            activityThrottle.entrySet().removeIf(e -> (now - e.getValue()) > ACTIVITY_THROTTLE_MS);
            if (activityThrottle.size() > MAX_THROTTLE_CACHE) {
                activityThrottle.clear();
            }
        }
        activityThrottle.put(throttleKey, now);

        String summary = ClientAccessHelper.summarizeUserAgent(ua);
        enqueueWrite(userId, null, ip, platform, "ACTIVITY", uaHash, summary, deviceToken);
    }

    private void enqueueWrite(UUID userIdHint,
                              String cookieVal,
                              String ip,
                              String platform,
                              String eventType,
                              String uaHash,
                              String summary,
                              String deviceToken) {
        try {
            executor.execute(() -> {
                try {
                    UUID userId = userIdHint;
                    if (userId == null && cookieVal != null && !cookieVal.isBlank()) {
                        userId = personRepository.findUserIdByCookie(cookieVal.trim());
                    }
                    if (userId != null) {
                        accountLinkRepository.recordAccess(userId, ip, platform, eventType, uaHash, summary, deviceToken);
                    }
                } catch (Exception e) {
                    System.err.println("AccountLink write warning: " + e.getMessage());
                }
            });
        } catch (RejectedExecutionException ignored) {
        }
    }

    public Map<String, Object> getPairsReport(String minLevel,
                                              boolean includeDismissed,
                                              boolean onlyWithBanned,
                                              String search) {
        List<AccessLogEntry> logs = accountLinkRepository.findAllAccessLogs(DEFAULT_LOOKBACK_DAYS);
        Map<String, LinkDecision> decisions = accountLinkRepository.findAllDecisions();
        List<Map<String, Object>> allPairs = evaluateAllPairs(logs, decisions);

        Set<UUID> trackedUsers = logs.stream().map(AccessLogEntry::userId).collect(Collectors.toSet());
        long highRiskCount = 0;
        long bannedWithActiveCount = 0;
        long flaggedCount = 0;

        for (Map<String, Object> pair : allPairs) {
            String decision = String.valueOf(pair.get("decisionStatus"));
            if ("DISMISSED".equals(decision)) continue;
            flaggedCount++;
            if ("HIGH".equals(pair.get("riskLevel"))) highRiskCount++;
            if (Boolean.TRUE.equals(pair.get("hasBannedAndActive"))) bannedWithActiveCount++;
        }

        String levelFilter = (minLevel == null ? "ALL" : minLevel.trim().toUpperCase());
        String q = (search == null ? "" : search.trim().toLowerCase());

        List<Map<String, Object>> filtered = allPairs.stream()
                .filter(p -> includeDismissed || !"DISMISSED".equals(p.get("decisionStatus")))
                .filter(p -> {
                    if ("HIGH".equals(levelFilter)) return "HIGH".equals(p.get("riskLevel"));
                    if ("MEDIUM".equals(levelFilter)) return "HIGH".equals(p.get("riskLevel")) || "MEDIUM".equals(p.get("riskLevel"));
                    return true;
                })
                .filter(p -> !onlyWithBanned || Boolean.TRUE.equals(p.get("hasBanned")))
                .filter(p -> q.isEmpty() || matchesSearch(p, q))
                .toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("trackedUsers", trackedUsers.size());
        summary.put("totalFlaggedPairs", flaggedCount);
        summary.put("highRiskPairs", highRiskCount);
        summary.put("bannedWithActiveLinked", bannedWithActiveCount);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("pairs", filtered);
        result.put("lookbackDays", DEFAULT_LOOKBACK_DAYS);
        return result;
    }

    public Map<String, Map<String, Object>> getUserSummaryCounts() {
        List<AccessLogEntry> logs = accountLinkRepository.findAllAccessLogs(DEFAULT_LOOKBACK_DAYS);
        Map<String, LinkDecision> decisions = accountLinkRepository.findAllDecisions();
        List<Map<String, Object>> allPairs = evaluateAllPairs(logs, decisions);

        Map<String, Map<String, Object>> counts = new HashMap<>();
        for (Map<String, Object> pair : allPairs) {
            if ("DISMISSED".equals(pair.get("decisionStatus"))) continue;
            @SuppressWarnings("unchecked")
            Map<String, Object> a = (Map<String, Object>) pair.get("accountA");
            @SuppressWarnings("unchecked")
            Map<String, Object> b = (Map<String, Object>) pair.get("accountB");
            String idA = String.valueOf(a.get("userId"));
            String idB = String.valueOf(b.get("userId"));
            boolean high = "HIGH".equals(pair.get("riskLevel"));
            boolean bBanned = Boolean.TRUE.equals(b.get("isBanned"));
            boolean aBanned = Boolean.TRUE.equals(a.get("isBanned"));

            incrementUserSummary(counts, idA, high, bBanned);
            incrementUserSummary(counts, idB, high, aBanned);
        }
        return counts;
    }

    public Map<String, Object> getUserDetail(UUID userId) {
        List<AccessLogEntry> allLogs = accountLinkRepository.findAllAccessLogs(DEFAULT_LOOKBACK_DAYS);
        Map<String, LinkDecision> decisions = accountLinkRepository.findAllDecisions();
        List<Map<String, Object>> allPairs = evaluateAllPairs(allLogs, decisions);

        String targetId = userId.toString().toLowerCase();
        List<Map<String, Object>> relatedAccounts = new ArrayList<>();
        Set<String> sharedIpsForUser = new LinkedHashSet<>();

        for (Map<String, Object> pair : allPairs) {
            @SuppressWarnings("unchecked")
            Map<String, Object> a = (Map<String, Object>) pair.get("accountA");
            @SuppressWarnings("unchecked")
            Map<String, Object> b = (Map<String, Object>) pair.get("accountB");
            String idA = String.valueOf(a.get("userId")).toLowerCase();
            String idB = String.valueOf(b.get("userId")).toLowerCase();

            Map<String, Object> other = null;
            if (idA.equals(targetId)) other = b;
            else if (idB.equals(targetId)) other = a;
            if (other == null) continue;

            @SuppressWarnings("unchecked")
            List<String> pairIps = (List<String>) pair.get("sharedIps");
            if (pairIps != null) {
                sharedIpsForUser.addAll(pairIps);
            }

            Map<String, Object> rel = new LinkedHashMap<>();
            rel.put("user", other);
            rel.put("score", pair.get("score"));
            rel.put("riskLevel", pair.get("riskLevel"));
            rel.put("reasons", pair.get("reasons"));
            rel.put("sharedIps", pair.get("sharedIps"));
            rel.put("sameDevice", pair.get("sameDevice"));
            rel.put("sameUserAgent", pair.get("sameUserAgent"));
            rel.put("cgnatWarning", pair.get("cgnatWarning"));
            rel.put("platforms", pair.get("platforms"));
            rel.put("lastSeenAt", pair.get("lastSeenAt"));
            rel.put("decisionStatus", pair.get("decisionStatus"));
            rel.put("decisionNote", pair.get("decisionNote"));
            rel.put("isProtectedRole", isProtectedRole(String.valueOf(other.get("role"))));
            relatedAccounts.add(rel);
        }

        List<Map<String, Object>> accessHistory = accountLinkRepository.findAccessLogsByUser(userId).stream()
                .map(entry -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("ipAddress", entry.ipAddress());
                    row.put("platform", entry.platform());
                    row.put("eventType", entry.eventType());
                    row.put("deviceSummary", entry.deviceSummary());
                    row.put("hasDeviceToken", entry.deviceToken() != null && !entry.deviceToken().isEmpty());
                    row.put("firstSeenAt", entry.firstSeenAt());
                    row.put("lastSeenAt", entry.lastSeenAt());
                    row.put("hitCount", entry.hitCount());
                    return row;
                })
                .toList();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("userId", userId.toString());
        response.put("relatedAccounts", relatedAccounts);
        response.put("sharedIps", new ArrayList<>(sharedIpsForUser));
        response.put("accessHistory", accessHistory);
        return response;
    }

    public Map<String, Object> banLinkedAccounts(List<UUID> userIds,
                                                 UUID primaryUserId,
                                                 String reason,
                                                 boolean banSharedIps,
                                                 List<String> sharedIps) {
        String safeReason = (reason == null || reason.isBlank()) ? "İlişkili hesap / kural ihlali" : reason.trim();
        Set<UUID> targets = new LinkedHashSet<>();
        if (primaryUserId != null) targets.add(primaryUserId);
        if (userIds != null) targets.addAll(userIds);

        List<String> banned = new ArrayList<>();
        List<Map<String, String>> skipped = new ArrayList<>();

        Map<UUID, com.ses.whodatidols.model.Person> allUsers = new HashMap<>();
        for (var p : personRepository.findAllUsers()) {
            allUsers.put(p.getId(), p);
        }

        for (UUID uid : targets) {
            var person = allUsers.get(uid);
            String role = person != null ? person.getRole() : null;
            boolean isCollateral = primaryUserId != null && !uid.equals(primaryUserId);
            if (isCollateral && isProtectedRole(role)) {
                skipped.add(Map.of(
                        "userId", uid.toString(),
                        "nickname", person != null ? String.valueOf(person.getNickname()) : uid.toString(),
                        "reason", "Yetkili rol (" + role + ") toplu yasaklamadan korundu."
                ));
                continue;
            }
            personRepository.toggleUserBanStatus(uid, true, safeReason);
            banned.add(person != null && person.getNickname() != null ? person.getNickname() : uid.toString());
        }

        List<String> bannedIps = new ArrayList<>();
        if (banSharedIps && sharedIps != null) {
            for (String rawIp : sharedIps) {
                String ip = ClientAccessHelper.normalizeIp(rawIp);
                if (ClientAccessHelper.isTrackableIp(ip)) {
                    bannedIpRepository.save(ip, "İlişkili hesap yasağı: " + safeReason);
                    bannedIps.add(ip);
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("bannedAccounts", banned);
        result.put("bannedIps", bannedIps);
        result.put("skipped", skipped);
        return result;
    }

    /**
     * Pure evaluation engine over access logs & manual decisions (unit-testable).
     */
    public List<Map<String, Object>> evaluateAllPairs(List<AccessLogEntry> logs,
                                                      Map<String, LinkDecision> decisions) {
        if (logs == null || logs.isEmpty()) {
            return List.of();
        }

        Map<UUID, AccessLogEntry> latestByUser = new HashMap<>();
        Map<String, Set<UUID>> usersByIp = new HashMap<>();
        Map<String, Set<UUID>> usersByDevice = new HashMap<>();
        Map<UUID, List<AccessLogEntry>> logsByUser = new HashMap<>();

        for (AccessLogEntry e : logs) {
            logsByUser.computeIfAbsent(e.userId(), k -> new ArrayList<>()).add(e);
            AccessLogEntry prev = latestByUser.get(e.userId());
            if (prev == null || isAfter(e.lastSeenAt(), prev.lastSeenAt())) {
                latestByUser.put(e.userId(), e);
            }
            if (ClientAccessHelper.isTrackableIp(e.ipAddress())) {
                usersByIp.computeIfAbsent(e.ipAddress(), k -> new HashSet<>()).add(e.userId());
            }
            if (e.deviceToken() != null && !e.deviceToken().isBlank()) {
                usersByDevice.computeIfAbsent(e.deviceToken(), k -> new HashSet<>()).add(e.userId());
            }
        }

        Set<String> candidatePairKeys = new HashSet<>();
        Map<String, Set<String>> sharedIpsByPair = new HashMap<>();
        Map<String, Set<String>> sharedDevicesByPair = new HashMap<>();

        for (Map.Entry<String, Set<UUID>> entry : usersByIp.entrySet()) {
            List<UUID> users = new ArrayList<>(entry.getValue());
            if (users.size() < 2) continue;
            // Avoid O(n^2) blowup on massive carrier IPs (> 40 distinct users)
            if (users.size() > 40) continue;
            for (int i = 0; i < users.size(); i++) {
                for (int j = i + 1; j < users.size(); j++) {
                    String pk = AccountLinkRepository.pairKey(users.get(i), users.get(j));
                    candidatePairKeys.add(pk);
                    sharedIpsByPair.computeIfAbsent(pk, k -> new LinkedHashSet<>()).add(entry.getKey());
                }
            }
        }

        for (Map.Entry<String, Set<UUID>> entry : usersByDevice.entrySet()) {
            List<UUID> users = new ArrayList<>(entry.getValue());
            if (users.size() < 2) continue;
            for (int i = 0; i < users.size(); i++) {
                for (int j = i + 1; j < users.size(); j++) {
                    String pk = AccountLinkRepository.pairKey(users.get(i), users.get(j));
                    candidatePairKeys.add(pk);
                    sharedDevicesByPair.computeIfAbsent(pk, k -> new LinkedHashSet<>()).add(entry.getKey());
                }
            }
        }

        List<Map<String, Object>> results = new ArrayList<>();
        for (String pk : candidatePairKeys) {
            String[] split = pk.split("\\|");
            UUID idA = UUID.fromString(split[0]);
            UUID idB = UUID.fromString(split[1]);
            AccessLogEntry profileA = latestByUser.get(idA);
            AccessLogEntry profileB = latestByUser.get(idB);
            if (profileA == null || profileB == null) continue;

            Set<String> sharedIps = sharedIpsByPair.getOrDefault(pk, Set.of());
            Set<String> sharedDevices = sharedDevicesByPair.getOrDefault(pk, Set.of());
            List<AccessLogEntry> logsA = logsByUser.getOrDefault(idA, List.of());
            List<AccessLogEntry> logsB = logsByUser.getOrDefault(idB, List.of());

            Map<String, Object> pair = scorePair(
                    pk, profileA, profileB, logsA, logsB, sharedIps, sharedDevices, usersByIp,
                    decisions != null ? decisions.get(pk) : null);
            results.add(pair);
        }

        results.sort((p1, p2) -> {
            // 1. Non-dismissed before dismissed
            int d1 = "DISMISSED".equals(p1.get("decisionStatus")) ? 1 : 0;
            int d2 = "DISMISSED".equals(p2.get("decisionStatus")) ? 1 : 0;
            if (d1 != d2) return Integer.compare(d1, d2);
            // 2. Banned + active alt account at very top
            int ba1 = Boolean.TRUE.equals(p1.get("hasBannedAndActive")) ? 0 : 1;
            int ba2 = Boolean.TRUE.equals(p2.get("hasBannedAndActive")) ? 0 : 1;
            if (ba1 != ba2) return Integer.compare(ba1, ba2);
            // 3. Score descending
            int sCmp = Integer.compare((int) p2.get("score"), (int) p1.get("score"));
            if (sCmp != 0) return sCmp;
            // 4. Most recent activity first
            Instant t1 = (Instant) p1.get("lastSeenAt");
            Instant t2 = (Instant) p2.get("lastSeenAt");
            if (t1 == null && t2 == null) return 0;
            if (t1 == null) return 1;
            if (t2 == null) return -1;
            return t2.compareTo(t1);
        });

        return results;
    }

    private Map<String, Object> scorePair(String pairKey,
                                          AccessLogEntry profileA,
                                          AccessLogEntry profileB,
                                          List<AccessLogEntry> logsA,
                                          List<AccessLogEntry> logsB,
                                          Set<String> sharedIps,
                                          Set<String> sharedDevices,
                                          Map<String, Set<UUID>> usersByIp,
                                          LinkDecision decision) {
        int score = 0;
        List<String> reasons = new ArrayList<>();
        boolean sameDevice = !sharedDevices.isEmpty();
        boolean sameUserAgent = false;
        boolean cgnatWarning = false;
        int minUsersOnSharedIp = Integer.MAX_VALUE;
        long minTimeDeltaHours = Long.MAX_VALUE;
        Set<String> platforms = new TreeSet<>();
        Instant lastSeen = null;

        if (sameDevice) {
            score += 70;
            reasons.add("Aynı cihaz/tarayıcı çerezi");
        }

        int ipPoints = 0;
        for (String ip : sharedIps) {
            int density = usersByIp.getOrDefault(ip, Set.of()).size();
            minUsersOnSharedIp = Math.min(minUsersOnSharedIp, density);
            if (density <= 2) {
                ipPoints += 40;
            } else if (density <= 5) {
                ipPoints += 30;
            } else {
                ipPoints += 15;
                cgnatWarning = true;
            }

            List<AccessLogEntry> aOnIp = logsA.stream().filter(l -> ip.equals(l.ipAddress())).toList();
            List<AccessLogEntry> bOnIp = logsB.stream().filter(l -> ip.equals(l.ipAddress())).toList();
            for (AccessLogEntry ea : aOnIp) {
                platforms.add(ea.platform());
                lastSeen = maxInstant(lastSeen, ea.lastSeenAt());
                for (AccessLogEntry eb : bOnIp) {
                    platforms.add(eb.platform());
                    lastSeen = maxInstant(lastSeen, eb.lastSeenAt());
                    if (!ea.userAgentHash().isEmpty() && ea.userAgentHash().equals(eb.userAgentHash())) {
                        sameUserAgent = true;
                    }
                    if (ea.lastSeenAt() != null && eb.lastSeenAt() != null) {
                        long hours = Math.abs(Duration.between(ea.lastSeenAt(), eb.lastSeenAt()).toHours());
                        minTimeDeltaHours = Math.min(minTimeDeltaHours, hours);
                    }
                }
            }
        }

        if (!sharedIps.isEmpty()) {
            score += Math.min(60, ipPoints);
            if (sharedIps.size() == 1) {
                reasons.add("Ortak IP (" + sharedIps.iterator().next() + ")");
            } else {
                reasons.add(sharedIps.size() + " ortak IP");
            }
        }

        if (sameDevice && sharedIps.isEmpty()) {
            for (AccessLogEntry e : logsA) {
                if (sharedDevices.contains(e.deviceToken())) {
                    platforms.add(e.platform());
                    lastSeen = maxInstant(lastSeen, e.lastSeenAt());
                }
            }
            for (AccessLogEntry e : logsB) {
                if (sharedDevices.contains(e.deviceToken())) {
                    platforms.add(e.platform());
                    lastSeen = maxInstant(lastSeen, e.lastSeenAt());
                }
            }
        }

        if (sameUserAgent && !sharedIps.isEmpty()) {
            score += 25;
            reasons.add("Aynı tarayıcı/işletim sistemi");
        }
        if (minTimeDeltaHours <= 24) {
            score += 15;
            reasons.add("24 saat içinde ortak erişim");
        } else if (minTimeDeltaHours <= 168) {
            score += 8;
            reasons.add("7 gün içinde ortak erişim");
        }
        if (cgnatWarning) {
            reasons.add("Çoklu kullanıcı IP'si (CGNAT/Ortak Wi-Fi olabilir)");
        }
        if (platforms.size() >= 2) {
            reasons.add("WDI + BLDizi çapraz eşleşme");
        }

        score = Math.min(100, score);
        String riskLevel;
        if (sameDevice || score >= 65) riskLevel = "HIGH";
        else if (score >= 35) riskLevel = "MEDIUM";
        else riskLevel = "LOW";

        boolean hasBanned = profileA.isBanned() || profileB.isBanned();
        boolean hasBannedAndActive = (profileA.isBanned() && !profileB.isBanned() && !profileB.isDeleted())
                || (profileB.isBanned() && !profileA.isBanned() && !profileA.isDeleted());

        Map<String, Object> pair = new LinkedHashMap<>();
        pair.put("pairKey", pairKey);
        pair.put("accountA", toAccountSummary(profileA));
        pair.put("accountB", toAccountSummary(profileB));
        pair.put("score", score);
        pair.put("riskLevel", riskLevel);
        pair.put("reasons", reasons);
        pair.put("sharedIps", new ArrayList<>(sharedIps));
        pair.put("sharedIpMaxUsers", minUsersOnSharedIp == Integer.MAX_VALUE ? 0 : minUsersOnSharedIp);
        pair.put("sameDevice", sameDevice);
        pair.put("sameUserAgent", sameUserAgent);
        pair.put("cgnatWarning", cgnatWarning);
        pair.put("platforms", new ArrayList<>(platforms));
        pair.put("lastSeenAt", lastSeen);
        pair.put("hasBanned", hasBanned);
        pair.put("hasBannedAndActive", hasBannedAndActive);
        pair.put("decisionStatus", decision != null ? decision.status() : "OPEN");
        pair.put("decisionNote", decision != null ? decision.note() : "");
        pair.put("decidedBy", decision != null ? decision.decidedBy() : "");
        pair.put("decidedAt", decision != null ? decision.decidedAt() : null);
        return pair;
    }

    private Map<String, Object> toAccountSummary(AccessLogEntry e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", e.userId().toString());
        m.put("nickname", e.nickname());
        m.put("email", e.email());
        m.put("fullName", e.fullName());
        m.put("role", e.role());
        m.put("isBanned", e.isBanned());
        m.put("banReason", e.banReason());
        m.put("isDeleted", e.isDeleted());
        m.put("lastIp", e.ipAddress());
        m.put("lastDevice", e.deviceSummary());
        return m;
    }

    private void incrementUserSummary(Map<String, Map<String, Object>> counts, String userId, boolean high, boolean otherBanned) {
        Map<String, Object> entry = counts.computeIfAbsent(userId, k -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("count", 0);
            m.put("highRisk", false);
            m.put("hasBannedLink", false);
            return m;
        });
        entry.put("count", ((int) entry.get("count")) + 1);
        if (high) entry.put("highRisk", true);
        if (otherBanned) entry.put("hasBannedLink", true);
    }

    private boolean matchesSearch(Map<String, Object> pair, String q) {
        @SuppressWarnings("unchecked")
        Map<String, Object> a = (Map<String, Object>) pair.get("accountA");
        @SuppressWarnings("unchecked")
        Map<String, Object> b = (Map<String, Object>) pair.get("accountB");
        @SuppressWarnings("unchecked")
        List<String> ips = (List<String>) pair.get("sharedIps");
        return containsIgnoreCase(a.get("nickname"), q)
                || containsIgnoreCase(a.get("email"), q)
                || containsIgnoreCase(b.get("nickname"), q)
                || containsIgnoreCase(b.get("email"), q)
                || (ips != null && ips.stream().anyMatch(ip -> ip.toLowerCase().contains(q)));
    }

    private boolean containsIgnoreCase(Object value, String lowerQuery) {
        return value != null && value.toString().toLowerCase().contains(lowerQuery);
    }

    private boolean isProtectedRole(String role) {
        return role != null && PROTECTED_ROLES.contains(role.trim().toUpperCase());
    }

    private UUID tryParseUuid(Object hint) {
        if (hint == null) return null;
        if (hint instanceof UUID u) return u;
        try {
            return UUID.fromString(hint.toString().trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean isAfter(Instant a, Instant b) {
        if (a == null) return false;
        if (b == null) return true;
        return a.isAfter(b);
    }

    private Instant maxInstant(Instant a, Instant b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }
}
