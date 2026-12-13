package com.ses.whodatidols.service;

import com.ses.whodatidols.model.DmcaNotice;
import com.ses.whodatidols.repository.DmcaNoticeRepository;
import com.ses.whodatidols.repository.SystemSettingRepository;
import com.ses.whodatidols.service.DmcaParserService.LegalProfile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class DmcaService {

    private static final Logger logger = LoggerFactory.getLogger(DmcaService.class);

    public static final String GOOGLE_DMCA_AGENT_EMAIL = "dmca-agent@google.com";
    public static final String GOOGLE_COUNTER_NOTICE_URL = "https://reportcontent.google.com/landing/counter_notice";

    private static final String KEY_LEGAL_NAME = "dmca_legal_name";
    private static final String KEY_LEGAL_TITLE = "dmca_legal_title";
    private static final String KEY_LEGAL_ADDRESS = "dmca_legal_address";
    private static final String KEY_LEGAL_PHONE = "dmca_legal_phone";
    private static final String KEY_LEGAL_EMAIL = "dmca_legal_email";
    private static final String KEY_LEGAL_COUNTRY = "dmca_legal_country";
    private static final String KEY_SIGNATURE = "dmca_signature";
    private static final String KEY_AUTO_SYNC = "dmca_auto_sync";
    private static final String KEY_LAST_SYNC_AT = "dmca_last_sync_at";
    private static final String KEY_LAST_SYNC_MSG = "dmca_last_sync_msg";

    private final DmcaNoticeRepository repository;
    private final DmcaParserService parserService;
    private final AdminMailService adminMailService;
    private final SystemSettingRepository settingRepository;
    private final AtomicBoolean syncing = new AtomicBoolean(false);

    public DmcaService(DmcaNoticeRepository repository,
                       DmcaParserService parserService,
                       AdminMailService adminMailService,
                       SystemSettingRepository settingRepository) {
        this.repository = repository;
        this.parserService = parserService;
        this.adminMailService = adminMailService;
        this.settingRepository = settingRepository;
    }

    public List<DmcaNotice> listNotices(String site, String status, String search) {
        List<DmcaNotice> list = repository.findAll(site, status, search);
        LegalProfile cachedProfile = null;
        for (DmcaNotice n : list) {
            if ("PENDING_APPROVAL".equalsIgnoreCase(n.getApprovalStatus())
                    && (n.getPreparedDefenseText() == null || n.getPreparedDefenseText().isBlank()
                    || n.getPreparedEmailBody() == null || n.getPreparedEmailBody().isBlank())) {
                if (cachedProfile == null) {
                    cachedProfile = getLegalProfile();
                }
                populateDrafts(n, cachedProfile);
                repository.updateDraft(n.getId(), n.getPreparedDefenseText(), n.getPreparedEmailSubject(), n.getPreparedEmailBody());
            }
        }
        return list;
    }

    public Map<String, Object> getStats(String site) {
        return repository.getStats(site);
    }

    public Optional<DmcaNotice> findById(UUID id) {
        return repository.findById(id);
    }

    private void populateDrafts(DmcaNotice notice, LegalProfile profile) {
        notice.setPreparedDefenseText(parserService.buildWebFormDefenseText(notice, profile));
        notice.setPreparedEmailSubject(parserService.buildStatutoryCounterNoticeSubject(notice));
        notice.setPreparedEmailBody(parserService.buildStatutoryCounterNoticeEmailBody(notice, profile));
        if (notice.getApprovalStatus() == null || notice.getApprovalStatus().isBlank()) {
            notice.setApprovalStatus("PENDING_APPROVAL");
        }
    }

    public DmcaNotice updateDraft(UUID id, String defenseText, String emailSubject, String emailBody) {
        DmcaNotice existing = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Telif bildirimi bulunamadı."));
        String finalDefense = defenseText != null ? defenseText : existing.getPreparedDefenseText();
        String finalSubject = (emailSubject != null && !emailSubject.isBlank())
                ? emailSubject.trim()
                : (existing.getPreparedEmailSubject() != null ? existing.getPreparedEmailSubject()
                : parserService.buildStatutoryCounterNoticeSubject(existing));
        String finalEmailBody = emailBody != null ? emailBody : existing.getPreparedEmailBody();
        repository.updateDraft(id, finalDefense, finalSubject, finalEmailBody);
        return repository.findById(id).orElse(existing);
    }

    public DmcaNotice refreshDraft(UUID id) {
        DmcaNotice existing = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Telif bildirimi bulunamadı."));
        LegalProfile profile = getLegalProfile();
        String def = parserService.buildWebFormDefenseText(existing, profile);
        String subj = parserService.buildStatutoryCounterNoticeSubject(existing);
        String body = parserService.buildStatutoryCounterNoticeEmailBody(existing, profile);
        repository.updateDraft(id, def, subj, body);
        return repository.findById(id).orElse(existing);
    }

    public void updateStatus(UUID id, String status, String notes) {
        DmcaNotice existing = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Telif bildirimi bulunamadı."));
        String cleanStatus = status != null ? status.trim().toUpperCase(Locale.ROOT) : existing.getStatus();
        if ("APPEALED".equals(cleanStatus) && existing.getAppealedAt() == null) {
            Instant now = Instant.now();
            repository.updateAppeal(id, "APPROVED_WEB", "APPEALED", "WEB_FORM",
                    now, DmcaNotice.addBusinessDays(now, 14), notes);
        } else {
            String approvalStatus = switch (cleanStatus) {
                case "IGNORED" -> "REJECTED";
                case "REINSTATED", "APPEALED", "ABUSE_REPORTED" ->
                        "PENDING_APPROVAL".equalsIgnoreCase(existing.getApprovalStatus()) ? "APPROVED_WEB" : existing.getApprovalStatus();
                default -> "PENDING_APPROVAL";
            };
            repository.updateStatus(id, cleanStatus, approvalStatus, notes);
        }
    }

    public void deleteNotice(UUID id) {
        repository.deleteById(id);
    }

    public Map<String, Object> importRawText(String rawText, String defaultSite) {
        List<DmcaNotice> parsed = parserService.parseBulkText(
                rawText, defaultSite, "manual", "manual", "Manuel İçe Aktarım");
        LegalProfile profile = getLegalProfile();
        int saved = 0;
        int duplicates = 0;
        List<DmcaNotice> savedList = new ArrayList<>();

        for (DmcaNotice notice : parsed) {
            if (repository.existsDuplicate(notice.getReferenceId(), notice.getLumenId(),
                    notice.getAffectedUrl(), notice.getRawContentHash())) {
                duplicates++;
                continue;
            }
            populateDrafts(notice, profile);
            repository.save(notice);
            savedList.add(notice);
            saved++;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("parsedCount", parsed.size());
        result.put("savedCount", saved);
        result.put("duplicateCount", duplicates);
        result.put("notices", savedList);
        return result;
    }

    @Scheduled(fixedDelay = 600000, initialDelay = 90000)
    public void scheduledMailboxSync() {
        if (!isAutoSyncEnabled()) {
            return;
        }
        if (!adminMailService.isAccountConfigured("whodatidols-telif")
                && !adminMailService.isAccountConfigured("bldizi-telif")) {
            return;
        }
        try {
            // Sadece yeni bildirimleri çeker, analiz eder ve ONAY BEKLEYEN taslakları hazırlar (asla otomatik göndermez)
            syncMailboxes();
        } catch (Exception e) {
            logger.warn("Zamanlanmış DMCA posta kutusu taraması sırasında hata: {}", e.getMessage());
        }
    }

    public Map<String, Object> syncMailboxes() {
        if (!syncing.compareAndSet(false, true)) {
            return Map.of(
                    "success", false,
                    "message", "Posta kutusu taraması zaten devam ediyor."
            );
        }
        try {
            List<String> targetAccounts = List.of("whodatidols-telif", "bldizi-telif");
            LegalProfile profile = getLegalProfile();
            int scannedMessages = 0;
            int parsedNotices = 0;
            int savedNotices = 0;
            int duplicateNotices = 0;
            List<String> warnings = new ArrayList<>();
            Map<String, Object> perAccount = new LinkedHashMap<>();

            for (String accountId : targetAccounts) {
                Map<String, Object> accStats = new HashMap<>();
                String defaultSite = accountId.startsWith("bldizi") ? "bldizi" : "whodatidols";
                String accountEmail = adminMailService.getAccountEmail(accountId);
                accStats.put("email", accountEmail);

                if (!adminMailService.isAccountConfigured(accountId)) {
                    accStats.put("configured", false);
                    accStats.put("status", "Parola ortam değişkeni tanımlı değil");
                    warnings.add(accountEmail + " parolası tanımlı değil.");
                    perAccount.put(accountId, accStats);
                    continue;
                }

                accStats.put("configured", true);
                try {
                    List<AdminMailService.ScannedMailMessage> candidates =
                            adminMailService.scanRecentDmcaCandidates(accountId, 60);
                    int accSaved = 0;
                    int accDup = 0;
                    scannedMessages += candidates.size();

                    for (AdminMailService.ScannedMailMessage msg : candidates) {
                        List<DmcaNotice> parsed = parserService.parseBulkText(
                                msg.plainText(),
                                defaultSite,
                                msg.accountId(),
                                msg.accountEmail(),
                                msg.subject()
                        );
                        parsedNotices += parsed.size();
                        for (DmcaNotice notice : parsed) {
                            if (repository.existsDuplicate(notice.getReferenceId(), notice.getLumenId(),
                                    notice.getAffectedUrl(), notice.getRawContentHash())) {
                                duplicateNotices++;
                                accDup++;
                                continue;
                            }
                            populateDrafts(notice, profile);
                            repository.save(notice);
                            savedNotices++;
                            accSaved++;
                        }
                    }

                    accStats.put("matchedEmails", candidates.size());
                    accStats.put("saved", accSaved);
                    accStats.put("duplicates", accDup);
                    accStats.put("status", "OK");
                } catch (Exception ex) {
                    logger.warn("[{}] DMCA IMAP taraması başarısız: {}", accountId, ex.getMessage());
                    accStats.put("status", "Hata: " + ex.getMessage());
                    warnings.add(accountEmail + ": " + ex.getMessage());
                }
                perAccount.put(accountId, accStats);
            }

            String summaryMsg = String.format(
                    "Tarandı: %d e-posta, %d yeni taslak onayınıza hazırlandı, %d mükerrer",
                    scannedMessages, savedNotices, duplicateNotices);
            settingRepository.setValue(KEY_LAST_SYNC_AT, Instant.now().toString());
            settingRepository.setValue(KEY_LAST_SYNC_MSG, summaryMsg);

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("scannedEmails", scannedMessages);
            result.put("parsedNotices", parsedNotices);
            result.put("savedNotices", savedNotices);
            result.put("duplicateNotices", duplicateNotices);
            result.put("warnings", warnings);
            result.put("accounts", perAccount);
            result.put("message", summaryMsg);
            return result;
        } finally {
            syncing.set(false);
        }
    }

    /**
     * Sistemin tüm bileşenlerini (MSSQL, Who Dat Idols & BL Dizi IMAP + SMTP bağlantıları, Yasal Profil, Onay Kilidi) canlı doğrular.
     */
    public Map<String, Object> runHealthCheck() {
        List<Map<String, Object>> checks = new ArrayList<>();

        // 1. Database check
        boolean dbOk = false;
        String dbDetail;
        try {
            Map<String, Object> stats = repository.getStats("ALL");
            dbOk = true;
            dbDetail = "Ortak MSSQL DmcaNotices tablosu aktif (" + stats.getOrDefault("total", 0) + " kayıt, "
                    + stats.getOrDefault("pendingApprovalCount", 0) + " onay bekleyen taslak).";
        } catch (Exception e) {
            dbDetail = "Veritabanı hatası: " + e.getMessage();
        }
        checks.add(Map.of(
                "key", "database",
                "title", "Ortak MSSQL Veritabanı (DmcaNotices)",
                "ok", dbOk,
                "severity", dbOk ? "OK" : "ERROR",
                "detail", dbDetail
        ));

        // 2. whodatidols-telif IMAP + SMTP
        Map<String, Object> wdiMail = adminMailService.testMailboxHealth("whodatidols-telif");
        boolean wdiOk = Boolean.TRUE.equals(wdiMail.get("imapOk")) && Boolean.TRUE.equals(wdiMail.get("smtpOk"));
        checks.add(Map.of(
                "key", "whodatidols-telif",
                "title", "Who Dat Idols Mail (telif@whodatidols.com)",
                "ok", wdiOk,
                "severity", wdiOk ? "OK" : (Boolean.TRUE.equals(wdiMail.get("configured")) ? "ERROR" : "WARN"),
                "detail", buildMailHealthSummary(wdiMail)
        ));

        // 3. bldizi-telif IMAP + SMTP
        Map<String, Object> blMail = adminMailService.testMailboxHealth("bldizi-telif");
        boolean blOk = Boolean.TRUE.equals(blMail.get("imapOk")) && Boolean.TRUE.equals(blMail.get("smtpOk"));
        checks.add(Map.of(
                "key", "bldizi-telif",
                "title", "BL Dizi Mail (telif@bldizi.com)",
                "ok", blOk,
                "severity", blOk ? "OK" : (Boolean.TRUE.equals(blMail.get("configured")) ? "ERROR" : "WARN"),
                "detail", buildMailHealthSummary(blMail)
        ));

        // 4. Legal profile check
        LegalProfile profile = getLegalProfile();
        boolean legalOk = profile.isComplete();
        checks.add(Map.of(
                "key", "legal_profile",
                "title", "512(g) Yasal Profil (Ad, Adres, Telefon, İmza)",
                "ok", legalOk,
                "severity", legalOk ? "OK" : "WARN",
                "detail", legalOk
                        ? "Doldurulmuş: " + profile.fullName() + " (" + profile.signature() + ")"
                        : "Web formu (g.co/legal) için zorunlu değil ancak e-posta ile 512(g) gönderimi için Yasal Bilgiler doldurulmalı."
        ));

        // 5. Approval gate lock
        checks.add(Map.of(
                "key", "approval_gate",
                "title", "Onay Mekanizması (Otomatik Gönderim Kilidi)",
                "ok", true,
                "severity", "OK",
                "detail", "Aktif: Gelen her telif için itiraz metni hazırlanır ve gönderim öncesi sizin onayınızı bekler."
        ));

        String overall;
        if (!dbOk) {
            overall = "ERROR";
        } else if (wdiOk && blOk && legalOk) {
            overall = "HEALTHY";
        } else {
            overall = "PARTIAL";
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("overallStatus", overall);
        result.put("checkedAt", Instant.now().toString());
        result.put("checks", checks);
        result.put("wdiMail", wdiMail);
        result.put("blMail", blMail);
        return result;
    }

    private String buildMailHealthSummary(Map<String, Object> mail) {
        if (!Boolean.TRUE.equals(mail.get("configured"))) {
            return String.valueOf(mail.getOrDefault("message", "Parola tanımlı değil."));
        }
        boolean imap = Boolean.TRUE.equals(mail.get("imapOk"));
        boolean smtp = Boolean.TRUE.equals(mail.get("smtpOk"));
        if (imap && smtp) {
            return String.format("IMAP: OK (Gelen: %s, Spam: %s) | SMTP (587): OK",
                    mail.getOrDefault("inboxCount", 0), mail.getOrDefault("spamCount", 0));
        }
        return String.valueOf(mail.getOrDefault("message", "Bağlantı sorunu"));
    }

    public Map<String, Object> prepareAppeal(UUID id) {
        DmcaNotice notice = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Telif bildirimi bulunamadı."));
        LegalProfile profile = getLegalProfile();

        String defenseText = (notice.getPreparedDefenseText() != null && !notice.getPreparedDefenseText().isBlank())
                ? notice.getPreparedDefenseText()
                : parserService.buildWebFormDefenseText(notice, profile);
        String emailSubject = (notice.getPreparedEmailSubject() != null && !notice.getPreparedEmailSubject().isBlank())
                ? notice.getPreparedEmailSubject()
                : parserService.buildStatutoryCounterNoticeSubject(notice);
        String emailBody = (notice.getPreparedEmailBody() != null && !notice.getPreparedEmailBody().isBlank())
                ? notice.getPreparedEmailBody()
                : parserService.buildStatutoryCounterNoticeEmailBody(notice, profile);

        Map<String, Object> map = new HashMap<>();
        map.put("success", true);
        map.put("notice", notice);
        map.put("referenceId", notice.getReferenceId());
        map.put("lumenUrl", notice.getLumenUrl());
        map.put("webFormUrl", GOOGLE_COUNTER_NOTICE_URL);
        map.put("defenseText", defenseText);
        map.put("emailTo", GOOGLE_DMCA_AGENT_EMAIL);
        map.put("emailSubject", emailSubject);
        map.put("emailBody", emailBody);
        map.put("legalProfileComplete", profile.isComplete());
        map.put("isSensitive", !"SAFE".equalsIgnoreCase(notice.getRiskLevel()));
        map.put("senderAccount", resolveSenderAccountForSite(notice.getSite()));
        return map;
    }

    public DmcaNotice sendEmailCounterNotice(UUID id, boolean allowSensitive, String customBody) {
        return sendEmailCounterNotice(id, allowSensitive, null, customBody);
    }

    public DmcaNotice sendEmailCounterNotice(UUID id, boolean allowSensitive, String customSubject, String customBody) {
        DmcaNotice notice = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Telif bildirimi bulunamadı."));

        if (!"SAFE".equalsIgnoreCase(notice.getRiskLevel()) && !allowSensitive) {
            throw new IllegalArgumentException(
                    "Bu URL video/bölüm sayfasıdır. Yasal risk onay kutusunu işaretlemeden 512(g) e-posta karşı bildirimi gönderilemez.");
        }

        LegalProfile profile = getLegalProfile();
        if (!profile.isComplete()) {
            throw new IllegalStateException(
                    "17 U.S.C. § 512(g)(3) gereği yasal itiraz göndermek için Ad/Ünvan, Adres, Telefon ve İmza ayarlarını doldurmalısınız.");
        }

        String senderAccount = resolveSenderAccountForSite(notice.getSite());
        if (!adminMailService.isAccountConfigured(senderAccount)) {
            throw new IllegalStateException(
                    "Gönderen posta kutusunun (" + adminMailService.getAccountEmail(senderAccount) + ") parolası sunucuda tanımlı değil.");
        }

        String replyTo = (profile.email() != null && !profile.email().isBlank())
                ? profile.email()
                : adminMailService.getAccountEmail(senderAccount);
        String subject = (customSubject != null && !customSubject.isBlank())
                ? customSubject.trim()
                : ((notice.getPreparedEmailSubject() != null && !notice.getPreparedEmailSubject().isBlank())
                ? notice.getPreparedEmailSubject()
                : parserService.buildStatutoryCounterNoticeSubject(notice));
        String body = (customBody != null && !customBody.isBlank())
                ? customBody.trim()
                : ((notice.getPreparedEmailBody() != null && !notice.getPreparedEmailBody().isBlank())
                ? notice.getPreparedEmailBody()
                : parserService.buildStatutoryCounterNoticeEmailBody(notice, profile));

        // Kullanıcının son onayladığı metni de sakla
        repository.updateDraft(id, notice.getPreparedDefenseText(), subject, body);

        adminMailService.sendSystemMail(senderAccount, GOOGLE_DMCA_AGENT_EMAIL, replyTo, subject, body);

        Instant now = Instant.now();
        Instant deadline = DmcaNotice.addBusinessDays(now, 14);
        String noteUpdate = (notice.getNotes() != null && !notice.getNotes().isBlank() ? notice.getNotes() + "\n" : "")
                + "[" + now + "] Admin onayıyla 512(g) Counter-Notice " + GOOGLE_DMCA_AGENT_EMAIL
                + " adresine gönderildi (" + adminMailService.getAccountEmail(senderAccount) + ").";

        repository.updateAppeal(id, "APPROVED_EMAIL", "APPEALED", "EMAIL_DMCA_AGENT", now, deadline, noteUpdate);
        return repository.findById(id).orElse(notice);
    }

    public DmcaNotice markWebFormAppealed(UUID id, String notes, String editedDefenseText) {
        DmcaNotice notice = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Telif bildirimi bulunamadı."));
        if (editedDefenseText != null && !editedDefenseText.isBlank()) {
            repository.updateDraft(id, editedDefenseText, notice.getPreparedEmailSubject(), notice.getPreparedEmailBody());
        }
        Instant now = Instant.now();
        Instant deadline = DmcaNotice.addBusinessDays(now, 14);
        String noteText = (notes != null && !notes.isBlank()) ? notes.trim()
                : (notice.getNotes() != null && !notice.getNotes().isBlank() ? notice.getNotes() + "\n" : "")
                + "[" + now + "] Admin onayıyla Google g.co/legal Web Formu üzerinden karşı bildirim yapıldı.";
        repository.updateAppeal(id, "APPROVED_WEB", "APPEALED", "WEB_FORM", now, deadline, noteText);
        return repository.findById(id).orElse(notice);
    }

    public Map<String, Object> generateBulkAbuseReport(List<UUID> ids, boolean markReported) {
        List<DmcaNotice> notices = (ids != null && !ids.isEmpty())
                ? repository.findByIds(ids)
                : repository.findAll("ALL", "PENDING", null);

        if (notices.isEmpty()) {
            throw new IllegalArgumentException("Rapor oluşturulacak bildirim bulunamadı.");
        }

        LegalProfile profile = getLegalProfile();
        String contact = (profile.email() != null && !profile.email().isBlank())
                ? profile.email()
                : "telif@whodatidols.com";

        String reportText = parserService.buildBulkAbuseReport(notices, contact);

        if (markReported) {
            Instant now = Instant.now();
            for (DmcaNotice n : notices) {
                if ("NEW".equalsIgnoreCase(n.getStatus()) || "FAKE_FLAGGED".equalsIgnoreCase(n.getStatus())) {
                    String note = (n.getNotes() != null && !n.getNotes().isBlank() ? n.getNotes() + "\n" : "")
                            + "[" + now + "] Toplu suistimal (Abuse) raporuna eklendi.";
                    repository.updateStatus(n.getId(), "ABUSE_REPORTED", "APPROVED_WEB", note);
                }
            }
        }

        Map<String, Object> map = new HashMap<>();
        map.put("success", true);
        map.put("count", notices.size());
        map.put("reportText", reportText);
        return map;
    }

    public LegalProfile getLegalProfile() {
        return new LegalProfile(
                nullToEmpty(settingRepository.getValue(KEY_LEGAL_NAME)),
                nullToEmpty(settingRepository.getValue(KEY_LEGAL_TITLE)),
                nullToEmpty(settingRepository.getValue(KEY_LEGAL_ADDRESS)),
                nullToEmpty(settingRepository.getValue(KEY_LEGAL_PHONE)),
                nullToEmpty(settingRepository.getValue(KEY_LEGAL_EMAIL)),
                defaultIfBlank(settingRepository.getValue(KEY_LEGAL_COUNTRY), "Turkey"),
                nullToEmpty(settingRepository.getValue(KEY_SIGNATURE))
        );
    }

    public Map<String, Object> getSettingsMap() {
        LegalProfile p = getLegalProfile();
        Map<String, Object> map = new HashMap<>();
        map.put("fullName", p.fullName());
        map.put("title", p.title());
        map.put("address", p.address());
        map.put("phone", p.phone());
        map.put("email", p.email());
        map.put("country", p.country());
        map.put("signature", p.signature());
        map.put("legalProfileComplete", p.isComplete());
        map.put("autoSyncEnabled", isAutoSyncEnabled());
        map.put("requireManualApproval", true);
        map.put("lastSyncAt", nullToEmpty(settingRepository.getValue(KEY_LAST_SYNC_AT)));
        map.put("lastSyncMsg", nullToEmpty(settingRepository.getValue(KEY_LAST_SYNC_MSG)));
        map.put("wdiMailboxConfigured", adminMailService.isAccountConfigured("whodatidols-telif"));
        map.put("bldiziMailboxConfigured", adminMailService.isAccountConfigured("bldizi-telif"));
        return map;
    }

    public Map<String, Object> saveSettings(Map<String, Object> payload) {
        if (payload == null) return getSettingsMap();

        settingRepository.setValue(KEY_LEGAL_NAME, str(payload.get("fullName")));
        settingRepository.setValue(KEY_LEGAL_TITLE, str(payload.get("title")));
        settingRepository.setValue(KEY_LEGAL_ADDRESS, str(payload.get("address")));
        settingRepository.setValue(KEY_LEGAL_PHONE, str(payload.get("phone")));
        settingRepository.setValue(KEY_LEGAL_EMAIL, str(payload.get("email")));
        settingRepository.setValue(KEY_LEGAL_COUNTRY, defaultIfBlank(str(payload.get("country")), "Turkey"));
        settingRepository.setValue(KEY_SIGNATURE, str(payload.get("signature")));

        if (payload.containsKey("autoSyncEnabled")) {
            settingRepository.setValue(KEY_AUTO_SYNC, String.valueOf(Boolean.parseBoolean(String.valueOf(payload.get("autoSyncEnabled")))));
        }

        // Onay bekleyen taslakları yeni yasal bilgilerle güncelle
        LegalProfile updatedProfile = getLegalProfile();
        List<DmcaNotice> pendingDrafts = repository.findAll("ALL", "PENDING_APPROVAL", null);
        for (DmcaNotice n : pendingDrafts) {
            repository.updateDraft(
                    n.getId(),
                    parserService.buildWebFormDefenseText(n, updatedProfile),
                    parserService.buildStatutoryCounterNoticeSubject(n),
                    parserService.buildStatutoryCounterNoticeEmailBody(n, updatedProfile)
            );
        }

        return getSettingsMap();
    }

    public boolean isAutoSyncEnabled() {
        String val = settingRepository.getValue(KEY_AUTO_SYNC);
        return val == null || !"false".equalsIgnoreCase(val.trim());
    }

    private String resolveSenderAccountForSite(String site) {
        if ("bldizi".equalsIgnoreCase(site)) {
            if (adminMailService.isAccountConfigured("bldizi-telif")) {
                return "bldizi-telif";
            }
        }
        if (adminMailService.isAccountConfigured("whodatidols-telif")) {
            return "whodatidols-telif";
        }
        return "bldizi".equalsIgnoreCase(site) ? "bldizi-telif" : "whodatidols-telif";
    }

    private String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    private String defaultIfBlank(String s, String def) {
        return (s != null && !s.isBlank()) ? s.trim() : def;
    }

    private String str(Object obj) {
        return obj != null ? String.valueOf(obj).trim() : "";
    }
}
