package com.ses.whodatidols.service;

import com.ses.whodatidols.model.DmcaNotice;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DmcaParserService {

    public record LegalProfile(
            String fullName,
            String title,
            String address,
            String phone,
            String email,
            String country,
            String signature
    ) {
        public boolean isComplete() {
            return notBlank(fullName) && notBlank(address) && notBlank(phone) && notBlank(signature);
        }

        private static boolean notBlank(String s) {
            return s != null && !s.isBlank();
        }
    }

    private static final Pattern LUMEN_PATTERN = Pattern.compile(
            "https?://(?:www\\.)?lumendatabase\\.org/notices/(\\d+)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern REF_ID_PATTERN = Pattern.compile(
            "(?:referans kimliğini kullanın|reference\\s*(?:id|number))\\s*:\\s*([A-Za-z0-9-]+)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern REF_ID_FALLBACK_PATTERN = Pattern.compile(
            "\\b(\\d-\\d{10,}-\\d{6,})\\b"
    );

    private static final Pattern CLAIM_DATE_PATTERN = Pattern.compile(
            "(?:İddianın yapıldığı tarih|Date of claim)\\s*:\\s*(.+)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern CLAIMANT_PATTERN = Pattern.compile(
            "(?:Temsil edilen hak sahibi|Copyright holder(?:\\s*represented)?|Hak sahibi)\\s*:\\s*(.+)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern DESCRIPTION_PATTERN = Pattern.compile(
            "(?:İddianın açıklaması|Description of claim)\\s*:\\s*([\\s\\S]*?)(?=\\R\\s*(?:Message type\\s*:|Bu işlem e-postası|This action email|Google LLC|---------- Forwarded)|$)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern URL_PATTERN = Pattern.compile(
            "https?://[^\\s<>\"'\\])]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> SAFE_STATIC_PATHS = Set.of(
            "", "/", "/filmler", "/diziler", "/programlar", "/takvim", "/calendar",
            "/coming-soon", "/yakinda", "/bl-dizileri", "/favorites", "/profile",
            "/arama", "/search", "/hakkimizda", "/iletisim", "/gizlilik",
            "/kullanim-kosullari", "/giris", "/kayit"
    );

    private static final List<String> ABSURD_MEDIA_KEYWORDS = List.of(
            "apk", "lightroom", ".xmp", "xmp preset", "audiobook", "audible",
            "mp3", "graphic novel", "comic book", "cyber city chronicles",
            "stand-up", "comedy special", "e-book", "epub", "vst plugin",
            "software crack", "android app", "ios app", "photoshop", "roblox", "minecraft"
    );

    private static final List<String> TURKISH_UNRELATED_COMPANY_KEYWORDS = List.of(
            "tarım", "tarim", "hukuk", "danışmanlık", "danismanlik", "inşaat", "insaat",
            "tekstil", "otomotiv", "gıda", "gida", "nakliyat", "lojistik", "emlak",
            "sigorta", "mobilya", "turizm", "kuyumculuk", "medikal", "sağlık", "saglik"
    );

    public List<DmcaNotice> parseBulkText(String rawText, String defaultSite, String sourceAccount,
                                          String sourceEmail, String mailSubject) {
        if (rawText == null || rawText.isBlank()) {
            return Collections.emptyList();
        }
        List<String> blocks = splitRawEmails(rawText);
        List<DmcaNotice> parsed = new ArrayList<>();
        for (String block : blocks) {
            parsed.addAll(parseSingleEmailBlock(block, defaultSite, sourceAccount, sourceEmail, mailSubject));
        }
        return parsed;
    }

    public List<String> splitRawEmails(String rawText) {
        String normalized = rawText.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);
        List<String> blocks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean currentHasNoticeMarker = false;

        for (String rawLine : lines) {
            String line = stripQuotePrefix(rawLine);
            String lower = line.trim().toLowerCase(Locale.ROOT);

            boolean isStartBoundary =
                    lower.equals("telif hakkıyla korunan içeriklerle ilgili google'dan bildirim")
                            || lower.startsWith("notice of removal from google search")
                            || lower.startsWith("---------- forwarded message ---------")
                            || lower.contains("mülkünün sahibine,")
                            || lower.startsWith("to the owner of http");

            if (isStartBoundary && currentHasNoticeMarker && current.length() > 100) {
                blocks.add(current.toString().trim());
                current = new StringBuilder();
                currentHasNoticeMarker = false;
            }

            current.append(line).append("\n");

            if (lower.contains("lumendatabase.org/notices/")
                    || lower.contains("referans kimliğini kullanın")
                    || lower.contains("reference id:")
                    || lower.contains("orijinal hak talebinin")) {
                currentHasNoticeMarker = true;
            }
        }

        if (current.length() > 0 && !current.toString().isBlank()) {
            blocks.add(current.toString().trim());
        }
        return blocks;
    }

    private List<DmcaNotice> parseSingleEmailBlock(String text, String defaultSite, String sourceAccount,
                                                   String sourceEmail, String mailSubject) {
        if (text == null || text.isBlank()) {
            return Collections.emptyList();
        }

        String lumenId = null;
        String lumenUrl = null;
        Matcher lm = LUMEN_PATTERN.matcher(text);
        if (lm.find()) {
            lumenId = lm.group(1);
            lumenUrl = lm.group(0);
        }

        String referenceId = null;
        Matcher rm = REF_ID_PATTERN.matcher(text);
        if (rm.find()) {
            referenceId = rm.group(1).trim();
        } else {
            Matcher rfb = REF_ID_FALLBACK_PATTERN.matcher(text);
            if (rfb.find()) {
                referenceId = rfb.group(1).trim();
            }
        }

        String claimDateText = extractFirstGroup(CLAIM_DATE_PATTERN, text);
        String claimant = extractFirstGroup(CLAIMANT_PATTERN, text);
        String claimDescription = extractFirstGroup(DESCRIPTION_PATTERN, text);
        if (claimDescription != null) {
            claimDescription = claimDescription.replaceAll("\\s+", " ").trim();
        }

        List<String> affectedUrls = extractAffectedUrls(text);
        if (affectedUrls.isEmpty()) {
            return Collections.emptyList();
        }

        String hash = sha256(text);
        List<DmcaNotice> notices = new ArrayList<>();

        for (String affectedUrl : affectedUrls) {
            DmcaNotice notice = new DmcaNotice();
            notice.setSite(detectSite(affectedUrl, sourceAccount, defaultSite));
            notice.setReferenceId(referenceId);
            notice.setLumenId(lumenId);
            notice.setLumenUrl(lumenUrl);
            notice.setAffectedUrl(affectedUrl);
            notice.setClaimDateText(claimDateText);
            notice.setClaimant(claimant);
            notice.setClaimDescription(claimDescription);
            notice.setSourceAccount(sourceAccount != null && !sourceAccount.isBlank() ? sourceAccount : "manual");
            notice.setSourceEmail(sourceEmail != null && !sourceEmail.isBlank() ? sourceEmail : "manual");
            notice.setMailSubject(mailSubject);
            notice.setRawContentHash(hash);

            analyzeRiskAndFakeScore(notice, text);
            notices.add(notice);
        }

        return notices;
    }

    public List<String> extractAffectedUrls(String text) {
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        String[] lines = text.split("\n");
        boolean inAffectedSection = false;

        for (String line : lines) {
            String trimmed = line.trim();
            String lower = trimmed.toLowerCase(Locale.ROOT);

            if (lower.contains("bu işlemden etkilenen url'ler şunlardır")
                    || lower.contains("etkilenen url'ler şunlardır")
                    || lower.contains("the following urls were affected")
                    || lower.contains("affected urls:")) {
                inAffectedSection = true;
                collectSiteUrlsFromLine(trimmed, urls);
                continue;
            }

            if (inAffectedSection) {
                if (lower.startsWith("daha fazla yardıma")
                        || lower.startsWith("need more help")
                        || lower.startsWith("orijinal hak talebinin")
                        || lower.startsWith("original claim")) {
                    break;
                }
                collectSiteUrlsFromLine(trimmed, urls);
            }
        }

        // Fallback: if marker phrase differed, search any whodatidols/bldizi content URL
        if (urls.isEmpty()) {
            Matcher m = URL_PATTERN.matcher(text);
            while (m.find()) {
                String candidate = cleanTrailingPunctuation(m.group());
                String lower = candidate.toLowerCase(Locale.ROOT);
                if ((lower.contains("whodatidols.com/") || lower.contains("bldizi.com/"))
                        && !lower.equals("https://whodatidols.com/")
                        && !lower.equals("https://bldizi.com/")) {
                    urls.add(candidate);
                }
            }
        }

        return new ArrayList<>(urls);
    }

    private void collectSiteUrlsFromLine(String line, Set<String> urls) {
        Matcher m = URL_PATTERN.matcher(line);
        while (m.find()) {
            String candidate = cleanTrailingPunctuation(m.group());
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (!lower.contains("lumendatabase.org")
                    && !lower.contains("g.co/legal")
                    && !lower.contains("google.com")) {
                urls.add(candidate);
            }
        }
    }

    public void analyzeRiskAndFakeScore(DmcaNotice notice, String fullRawText) {
        String riskLevel = classifyRiskLevel(notice.getAffectedUrl());
        notice.setRiskLevel(riskLevel);

        int score = 0;
        List<String> reasons = new ArrayList<>();
        String descLower = notice.getClaimDescription() != null
                ? notice.getClaimDescription().toLowerCase(Locale.ROOT)
                : "";
        String claimantLower = notice.getClaimant() != null
                ? notice.getClaimant().toLowerCase(Locale.ROOT)
                : "";
        String rawLower = fullRawText != null ? fullRawText.toLowerCase(Locale.ROOT) : "";

        // 1. Absurd / unrelated digital product claim
        List<String> matchedMedia = new ArrayList<>();
        for (String kw : ABSURD_MEDIA_KEYWORDS) {
            if (descLower.contains(kw)) {
                matchedMedia.add(kw);
            }
        }
        if (!matchedMedia.isEmpty()) {
            score += 35;
            reasons.add("Dizi/film dışı ürün iddiası (" + String.join(", ", matchedMedia) + ")");
        }

        // 2. AI DMCA spam boilerplate signature
        boolean hasStatute = descLower.contains("17 u.s.c.") && descLower.contains("512");
        boolean hasBoilerplateDamage = descLower.contains("severe financial damage")
                || descLower.contains("good faith belief")
                || descLower.contains("penalty of perjury")
                || descLower.contains("proprietary");
        if (hasStatute && hasBoilerplateDamage) {
            score += 20;
            reasons.add("Yapay zeka / bot şablon metni (17 U.S.C. § 512 kalıbı)");
        }

        // 3. Unrelated Turkish company vs foreign persona mismatch
        boolean hasTurkishCompany = TURKISH_UNRELATED_COMPANY_KEYWORDS.stream().anyMatch(claimantLower::contains);
        boolean hasWesternOrAsianPersona = descLower.contains("i am ")
                && (descLower.contains("manager") || descLower.contains("director") || descLower.contains("representative"));
        if (hasTurkishCompany && hasWesternOrAsianPersona) {
            score += 25;
            reasons.add("Hak sahibi (" + notice.getClaimant() + ") ile açıklama kişisi uyuşmuyor");
        } else if (hasTurkishCompany) {
            score += 15;
            reasons.add("Medya ile ilgisiz hak sahibi adı (" + notice.getClaimant() + ")");
        }

        // 4. Safe catalog/non-video URL targeted
        if ("SAFE".equals(riskLevel)) {
            score += 20;
            reasons.add("Video barındırmayan katalog/liste sayfası hedeflenmiş");
        }

        // 5. WNC-594600 tag paired with spam markers
        if (rawLower.contains("wnc-594600") && score > 0) {
            score += 10;
            reasons.add("WNC-594600 toplu bildirim kodu");
        }

        score = Math.min(100, score);
        notice.setFakeScore(score);
        notice.setFakeReasons(reasons.isEmpty() ? "Standart bildirim" : String.join(" | ", reasons));
        notice.setStatus(score >= 50 ? "FAKE_FLAGGED" : "NEW");
    }

    public String classifyRiskLevel(String url) {
        if (url == null || url.isBlank()) return "SENSITIVE";
        String path = extractPath(url).toLowerCase(Locale.ROOT);
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        if (SAFE_STATIC_PATHS.contains(path)) {
            return "SAFE";
        }
        if (path.startsWith("/kategori/") || path.startsWith("/category/") || path.startsWith("/arsiv")) {
            return "SAFE";
        }
        return "SENSITIVE";
    }

    public String detectSite(String affectedUrl, String sourceAccount, String defaultSite) {
        if (affectedUrl != null && affectedUrl.toLowerCase(Locale.ROOT).contains("bldizi")) {
            return "bldizi";
        }
        if (affectedUrl != null && affectedUrl.toLowerCase(Locale.ROOT).contains("whodatidols")) {
            return "whodatidols";
        }
        if (sourceAccount != null && sourceAccount.toLowerCase(Locale.ROOT).contains("bldizi")) {
            return "bldizi";
        }
        if (defaultSite != null && !defaultSite.isBlank()) {
            return defaultSite.trim().toLowerCase(Locale.ROOT);
        }
        return "whodatidols";
    }

    public String buildWebFormDefenseText(DmcaNotice notice, LegalProfile profile) {
        String url = nullToDash(notice.getAffectedUrl());
        String refId = nullToDash(notice.getReferenceId());
        String claimant = nullToDash(notice.getClaimant());
        boolean isSafe = "SAFE".equalsIgnoreCase(notice.getRiskLevel());

        StringBuilder sb = new StringBuilder();
        sb.append("DMCA Counter-Notification / Fraudulent Notice Objection (Reference ID: ")
                .append(refId).append(")\n\n");
        sb.append("The reported URL (").append(url).append(") was removed by mistake or misidentification ")
                .append("due to a fabricated, automated DMCA claim filed in bad faith.\n\n");

        if (isSafe) {
            sb.append("1. No Infringing Video or Downloadable Files: The URL is a public informational/directory listing page. ")
                    .append("It does not host, stream, or distribute any full-length HD videos, MP4 downloads, APK installers, software presets, e-books, or audio files.\n");
        } else {
            sb.append("1. Misidentification & Fabricated Work Claim: The reported URL does not distribute or contain the work described in the complaint ")
                    .append("(e.g., no APK, graphic novel, Lightroom preset, audiobook, stand-up special, or other unrelated product claimed).\n");
        }

        sb.append("2. Fraudulent / Misrepresented Claimant: The listed rights holder (\"")
                .append(claimant)
                .append("\") and the fictional persona/product in the claim description have zero relation to the content of the reported page. ")
                .append("This submission is part of an abusive automated takedown attack containing material misrepresentations under 17 U.S.C. § 512(f).\n\n");

        sb.append("I swear, under penalty of perjury, that I have a good faith belief that the material was removed or disabled as a result of a mistake or misidentification of the material to be removed or disabled.\n\n");

        if (profile != null && profile.email() != null && !profile.email().isBlank()) {
            sb.append("Contact Email: ").append(profile.email()).append("\n");
        }
        return sb.toString();
    }

    public String buildStatutoryCounterNoticeSubject(DmcaNotice notice) {
        String ref = notice.getReferenceId() != null && !notice.getReferenceId().isBlank()
                ? notice.getReferenceId()
                : "Lumen-" + nullToDash(notice.getLumenId());
        return "DMCA Counter-Notification Pursuant to 17 U.S.C. § 512(g)(3) - Ref: " + ref;
    }

    public String buildStatutoryCounterNoticeEmailBody(DmcaNotice notice, LegalProfile profile) {
        String refId = nullToDash(notice.getReferenceId());
        String lumenUrl = nullToDash(notice.getLumenUrl());
        String url = nullToDash(notice.getAffectedUrl());
        String claimant = nullToDash(notice.getClaimant());
        String contactEmail = (profile != null && profile.email() != null && !profile.email().isBlank())
                ? profile.email()
                : ("bldizi".equalsIgnoreCase(notice.getSite()) ? "telif@bldizi.com" : "telif@whodatidols.com");

        StringBuilder sb = new StringBuilder();
        sb.append("To: Google Legal Support / Copyright Agent (dmca-agent@google.com)\n");
        sb.append("Subject Reference ID: ").append(refId).append("\n");
        if (!"-".equals(lumenUrl)) {
            sb.append("Lumen Database Notice: ").append(lumenUrl).append("\n");
        }
        sb.append("\nDear Google Copyright Team,\n\n");
        sb.append("Pursuant to 17 U.S.C. § 512(g)(3), this communication serves as a formal DMCA Counter-Notification ")
                .append("regarding the erroneous and fraudulent removal of the following URL from Google Search results:\n\n");

        sb.append("1. IDENTIFICATION OF REMOVED MATERIAL:\n");
        sb.append("   - Google Reference ID: ").append(refId).append("\n");
        sb.append("   - Affected URL: ").append(url).append("\n");
        sb.append("   - Claimed Rights Holder in Notice: ").append(claimant).append("\n\n");

        sb.append("2. BASIS FOR MISTAKE / MISIDENTIFICATION:\n");
        if ("SAFE".equalsIgnoreCase(notice.getRiskLevel())) {
            sb.append("   The affected URL is a public informational/directory page and does not host, stream, or distribute ")
                    .append("the unrelated product/file claimed in the notice, nor any downloadable MP4/APK/software/book files.\n");
        } else {
            sb.append("   The affected URL does not host, distribute, or infringe the fabricated/unrelated work described in the complaint.\n");
        }
        if (notice.getFakeReasons() != null && !notice.getFakeReasons().isBlank()) {
            sb.append("   Automated fraud indicators detected: ").append(notice.getFakeReasons()).append("\n");
        }
        sb.append("   This complaint appears to be an abusive automated takedown filing involving material misrepresentations (17 U.S.C. § 512(f)).\n\n");

        sb.append("3. GOOD-FAITH STATEMENT UNDER PENALTY OF PERJURY:\n");
        sb.append("   I swear, under penalty of perjury, that I have a good faith belief that the material referenced above ")
                .append("was removed or disabled as a result of a mistake or misidentification of the material to be removed or disabled.\n\n");

        sb.append("4. JURISDICTION CONSENT STATEMENT:\n");
        sb.append("   I consent to the jurisdiction of the Federal District Court for the judicial district in which my address is located ")
                .append("(or the Northern District of California if my address is outside of the United States), and I will accept ")
                .append("service of process from the person who provided notification under 17 U.S.C. § 512(c)(1)(C) or an agent of such person.\n\n");

        sb.append("5. CONTACT INFORMATION & ELECTRONIC SIGNATURE:\n");
        sb.append("   Name / Representative: ").append(profile != null ? nullToDash(profile.fullName()) : "-").append("\n");
        if (profile != null && profile.title() != null && !profile.title().isBlank()) {
            sb.append("   Title / Capacity: ").append(profile.title()).append("\n");
        }
        sb.append("   Physical Address: ").append(profile != null ? nullToDash(profile.address()) : "-").append("\n");
        if (profile != null && profile.country() != null && !profile.country().isBlank()) {
            sb.append("   Country: ").append(profile.country()).append("\n");
        }
        sb.append("   Phone Number: ").append(profile != null ? nullToDash(profile.phone()) : "-").append("\n");
        sb.append("   Email Address: ").append(contactEmail).append("\n");
        sb.append("   Signature: ").append(profile != null ? nullToDash(profile.signature()) : "-").append("\n");

        return sb.toString();
    }

    public String buildBulkAbuseReport(List<DmcaNotice> notices, String contactEmail) {
        StringBuilder sb = new StringBuilder();
        sb.append("Subject: Coordinated Fraudulent DMCA Takedown Abuse Report (Bot Attack / Material Misrepresentation)\n\n");
        sb.append("Dear Google Legal & Search Quality Team,\n\n");
        sb.append("We are reporting a coordinated wave of fraudulent DMCA takedown notices submitted against our domain(s) ")
                .append("using AI-generated boilerplate text, fabricated products (e.g., APK installers, Lightroom presets, audiobooks, ")
                .append("stand-up comedy specials, comic books), and randomly scraped unrelated Turkish corporate names.\n\n");
        sb.append("Summary of Fraudulent Notices (").append(notices.size()).append(" items):\n");
        sb.append("------------------------------------------------------------\n");

        int idx = 1;
        for (DmcaNotice n : notices) {
            sb.append(idx++).append(". Affected URL: ").append(nullToDash(n.getAffectedUrl())).append("\n");
            sb.append("   Reference ID: ").append(nullToDash(n.getReferenceId())).append("\n");
            sb.append("   LumenDB Link: ").append(nullToDash(n.getLumenUrl())).append("\n");
            sb.append("   Claimed Holder: ").append(nullToDash(n.getClaimant())).append("\n");
            sb.append("   Claim Date: ").append(nullToDash(n.getClaimDateText())).append("\n");
            if (n.getFakeReasons() != null && !n.getFakeReasons().isBlank()) {
                sb.append("   Mismatch Evidence: ").append(n.getFakeReasons()).append("\n");
            }
            if (n.getClaimDescription() != null && !n.getClaimDescription().isBlank()) {
                String shortDesc = n.getClaimDescription().length() > 260
                        ? n.getClaimDescription().substring(0, 257) + "..."
                        : n.getClaimDescription();
                sb.append("   Claim Excerpt: ").append(shortDesc).append("\n");
            }
            sb.append("\n");
        }

        sb.append("------------------------------------------------------------\n");
        sb.append("All listed notices exhibit clear bad-faith abuse of the DMCA process under 17 U.S.C. § 512(f) ")
                .append("and Google's Misuse of Legal Removal Forms policy. We kindly request manual review of the ")
                .append("submitter account(s) and restoration of affected URLs.\n\n");
        if (contactEmail != null && !contactEmail.isBlank()) {
            sb.append("Site Owner / Legal Contact: ").append(contactEmail).append("\n");
        }
        return sb.toString();
    }

    private String extractPath(String url) {
        try {
            int schemeIdx = url.indexOf("://");
            int pathStart = schemeIdx >= 0 ? url.indexOf('/', schemeIdx + 3) : url.indexOf('/');
            if (pathStart < 0) return "/";
            String path = url.substring(pathStart);
            int queryIdx = path.indexOf('?');
            if (queryIdx >= 0) path = path.substring(0, queryIdx);
            int fragIdx = path.indexOf('#');
            if (fragIdx >= 0) path = path.substring(0, fragIdx);
            return path.isEmpty() ? "/" : path;
        } catch (Exception e) {
            return "/";
        }
    }

    private String stripQuotePrefix(String line) {
        if (line == null) return "";
        String cleaned = line;
        while (cleaned.startsWith(">")) {
            cleaned = cleaned.substring(1);
            if (cleaned.startsWith(" ")) {
                cleaned = cleaned.substring(1);
            }
        }
        return cleaned;
    }

    private String extractFirstGroup(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        if (m.find()) {
            String val = m.group(1);
            return val != null ? val.trim() : null;
        }
        return null;
    }

    private String cleanTrailingPunctuation(String url) {
        String clean = url.trim();
        while (!clean.isEmpty() && (clean.endsWith(".") || clean.endsWith(",") || clean.endsWith(")") || clean.endsWith(";"))) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return clean;
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return String.valueOf(input.hashCode());
        }
    }

    private String nullToDash(String val) {
        return (val == null || val.isBlank()) ? "-" : val.trim();
    }
}
