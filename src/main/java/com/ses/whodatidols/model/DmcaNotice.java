package com.ses.whodatidols.model;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

public class DmcaNotice {
    private UUID id;
    private String site; // "whodatidols" or "bldizi"
    private String referenceId;
    private String lumenId;
    private String lumenUrl;
    private String affectedUrl;
    private String claimDateText;
    private String claimant;
    private String claimDescription;
    private String sourceAccount; // "whodatidols-telif", "bldizi-telif", "manual"
    private String sourceEmail;
    private String mailSubject;
    private int fakeScore;
    private String fakeReasons;
    private String riskLevel; // "SAFE" or "SENSITIVE"
    private String status; // "NEW", "FAKE_FLAGGED", "APPEALED", "ABUSE_REPORTED", "REINSTATED", "IGNORED"
    private String approvalStatus; // "PENDING_APPROVAL", "APPROVED_WEB", "APPROVED_EMAIL", "REJECTED"
    private String preparedDefenseText;
    private String preparedEmailSubject;
    private String preparedEmailBody;
    private String appealMethod; // "NONE", "WEB_FORM", "EMAIL_DMCA_AGENT"
    private Instant appealedAt;
    private Instant deadlineAt;
    private String notes;
    private String rawContentHash;
    private Instant createdAt;
    private Instant updatedAt;

    public DmcaNotice() {
        this.id = UUID.randomUUID();
        this.site = "whodatidols";
        this.riskLevel = "SENSITIVE";
        this.status = "NEW";
        this.approvalStatus = "PENDING_APPROVAL";
        this.appealMethod = "NONE";
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public static Instant addBusinessDays(Instant start, int businessDays) {
        LocalDate date = start.atZone(ZoneOffset.UTC).toLocalDate();
        int added = 0;
        while (added < businessDays) {
            date = date.plusDays(1);
            DayOfWeek dow = date.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                added++;
            }
        }
        return date.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    public Integer getRemainingBusinessDays() {
        if (deadlineAt == null) {
            return null;
        }
        LocalDate today = Instant.now().atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate end = deadlineAt.atZone(ZoneOffset.UTC).toLocalDate();
        if (!today.isBefore(end)) {
            return 0;
        }
        int remaining = 0;
        LocalDate cursor = today;
        while (cursor.isBefore(end)) {
            cursor = cursor.plusDays(1);
            DayOfWeek dow = cursor.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                remaining++;
            }
        }
        return remaining;
    }

    public boolean isDeadlineExpired() {
        return deadlineAt != null
                && "APPEALED".equalsIgnoreCase(status)
                && Instant.now().isAfter(deadlineAt);
    }

    public boolean isFakeSuspected() {
        return fakeScore >= 50;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getSite() {
        return site;
    }

    public void setSite(String site) {
        this.site = site;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public String getLumenId() {
        return lumenId;
    }

    public void setLumenId(String lumenId) {
        this.lumenId = lumenId;
    }

    public String getLumenUrl() {
        return lumenUrl;
    }

    public void setLumenUrl(String lumenUrl) {
        this.lumenUrl = lumenUrl;
    }

    public String getAffectedUrl() {
        return affectedUrl;
    }

    public void setAffectedUrl(String affectedUrl) {
        this.affectedUrl = affectedUrl;
    }

    public String getClaimDateText() {
        return claimDateText;
    }

    public void setClaimDateText(String claimDateText) {
        this.claimDateText = claimDateText;
    }

    public String getClaimant() {
        return claimant;
    }

    public void setClaimant(String claimant) {
        this.claimant = claimant;
    }

    public String getClaimDescription() {
        return claimDescription;
    }

    public void setClaimDescription(String claimDescription) {
        this.claimDescription = claimDescription;
    }

    public String getSourceAccount() {
        return sourceAccount;
    }

    public void setSourceAccount(String sourceAccount) {
        this.sourceAccount = sourceAccount;
    }

    public String getSourceEmail() {
        return sourceEmail;
    }

    public void setSourceEmail(String sourceEmail) {
        this.sourceEmail = sourceEmail;
    }

    public String getMailSubject() {
        return mailSubject;
    }

    public void setMailSubject(String mailSubject) {
        this.mailSubject = mailSubject;
    }

    public int getFakeScore() {
        return fakeScore;
    }

    public void setFakeScore(int fakeScore) {
        this.fakeScore = fakeScore;
    }

    public String getFakeReasons() {
        return fakeReasons;
    }

    public void setFakeReasons(String fakeReasons) {
        this.fakeReasons = fakeReasons;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAppealMethod() {
        return appealMethod;
    }

    public void setAppealMethod(String appealMethod) {
        this.appealMethod = appealMethod;
    }

    public Instant getAppealedAt() {
        return appealedAt;
    }

    public void setAppealedAt(Instant appealedAt) {
        this.appealedAt = appealedAt;
    }

    public Instant getDeadlineAt() {
        return deadlineAt;
    }

    public void setDeadlineAt(Instant deadlineAt) {
        this.deadlineAt = deadlineAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getRawContentHash() {
        return rawContentHash;
    }

    public void setRawContentHash(String rawContentHash) {
        this.rawContentHash = rawContentHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getApprovalStatus() {
        return approvalStatus;
    }

    public void setApprovalStatus(String approvalStatus) {
        this.approvalStatus = approvalStatus;
    }

    public String getPreparedDefenseText() {
        return preparedDefenseText;
    }

    public void setPreparedDefenseText(String preparedDefenseText) {
        this.preparedDefenseText = preparedDefenseText;
    }

    public String getPreparedEmailSubject() {
        return preparedEmailSubject;
    }

    public void setPreparedEmailSubject(String preparedEmailSubject) {
        this.preparedEmailSubject = preparedEmailSubject;
    }

    public String getPreparedEmailBody() {
        return preparedEmailBody;
    }

    public void setPreparedEmailBody(String preparedEmailBody) {
        this.preparedEmailBody = preparedEmailBody;
    }
}
