package com.ses.whodatidols.service;

import com.ses.whodatidols.viewmodel.MailAccountDto;
import com.ses.whodatidols.viewmodel.MailAttachmentDto;
import com.ses.whodatidols.viewmodel.MailDto;
import com.ses.whodatidols.viewmodel.MailFolderDto;
import com.ses.whodatidols.viewmodel.SendMailRequest;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

@Service
public class AdminMailService {

    private static final Logger logger = LoggerFactory.getLogger(AdminMailService.class);

    private static final String MAIL_HOST = "mail.whodatidols.com";
    private static final List<AccountInfo> ACCOUNTS = List.of(
            new AccountInfo("whodatidols", "destek@whodatidols.com", "Who Dat Idols - Destek", "MAIL_DESTEK_PASSWORD"),
            new AccountInfo("whodatidols-hesap", "hesap@whodatidols.com", "Who Dat Idols - Hesap", "MAIL_HESAP_PASSWORD"),
            new AccountInfo("whodatidols-telif", "telif@whodatidols.com", "Who Dat Idols - Telif", "MAIL_TELIF_PASSWORD"),
            new AccountInfo("bldizi", "destek@bldizi.com", "BL Dizi - Destek", "BLDIZI_DESTEK_PASSWORD"),
            new AccountInfo("bldizi-hesap", "hesap@bldizi.com", "BL Dizi - Hesap", "BLDIZI_HESAP_PASSWORD"),
            new AccountInfo("bldizi-telif", "telif@bldizi.com", "BL Dizi - Telif", "BLDIZI_TELIF_PASSWORD")
    );

    private final Environment environment;

    public AdminMailService(Environment environment) {
        this.environment = environment;
    }

    @Value("${mail.imap.port:993}")
    private int imapPort;

    @Value("${mail.imap.ssl.enable:true}")
    private boolean imapSsl;

    @Value("${mail.imap.connectiontimeout:8000}")
    private int connectionTimeout;

    @Value("${mail.imap.timeout:12000}")
    private int readTimeout;

    private record AccountInfo(String id, String email, String displayName, String passwordVariable) {}

    private String passwordFor(AccountInfo account) {
        String password = environment.getProperty(account.passwordVariable);
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Seçilen posta kutusunun parolası yapılandırılmamış.");
        }
        return password;
    }

    private AccountInfo resolveAccount(String accountKey, HttpServletRequest request) {
        String serverName = request == null ? "" : request.getServerName();
        String defaultId = serverName != null && serverName.toLowerCase(Locale.ROOT).contains("bldizi")
                ? "bldizi" : "whodatidols";
        String key = accountKey == null || accountKey.isBlank() ? defaultId : accountKey.trim();
        return ACCOUNTS.stream()
                .filter(account -> account.id.equalsIgnoreCase(key))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Geçersiz posta kutusu."));
    }

    public List<MailAccountDto> getAccounts(String currentAccount, HttpServletRequest request) {
        AccountInfo active = resolveAccount(currentAccount, request);
        return ACCOUNTS.stream()
                .map(account -> new MailAccountDto(account.id, account.email, account.displayName,
                        MAIL_HOST, MAIL_HOST, account.equals(active)))
                .toList();
    }

    private Properties createImapProperties() {
        Properties props = new Properties();
        props.put("mail.store.protocol", "imaps");
        props.put("mail.imaps.host", MAIL_HOST);
        props.put("mail.imaps.port", String.valueOf(imapPort));
        props.put("mail.imaps.ssl.enable", String.valueOf(imapSsl));
        props.put("mail.imaps.ssl.trust", "*");
        props.put("mail.imaps.connectiontimeout", String.valueOf(connectionTimeout));
        props.put("mail.imaps.timeout", String.valueOf(readTimeout));
        props.put("mail.imaps.partialfetch", "false");
        return props;
    }

    private Store openStore(AccountInfo acc) throws MessagingException {
        String mailPassword = passwordFor(acc);
        Session session = Session.getInstance(createImapProperties(), null);
        Store store = session.getStore("imaps");
        store.connect(MAIL_HOST, imapPort, acc.email, mailPassword);
        return store;
    }

    public record ScannedMailMessage(
            String accountId,
            String accountEmail,
            String folderName,
            long uid,
            String subject,
            String from,
            Date sentDate,
            String plainText
    ) {}

    public boolean isAccountConfigured(String accountId) {
        if (accountId == null || accountId.isBlank()) return false;
        return ACCOUNTS.stream()
                .filter(a -> a.id.equalsIgnoreCase(accountId.trim()))
                .findFirst()
                .map(a -> {
                    String pw = environment.getProperty(a.passwordVariable);
                    return pw != null && !pw.isBlank();
                })
                .orElse(false);
    }

    public String getAccountEmail(String accountId) {
        if (accountId == null || accountId.isBlank()) return "";
        return ACCOUNTS.stream()
                .filter(a -> a.id.equalsIgnoreCase(accountId.trim()))
                .findFirst()
                .map(AccountInfo::email)
                .orElse("");
    }

    /**
     * Belirtilen posta kutusunun INBOX ve Spam/Junk klasörlerindeki son mailleri tarar ve olası DMCA bildirimlerini döner.
     */
    public List<ScannedMailMessage> scanRecentDmcaCandidates(String accountId, int maxPerFolder) {
        AccountInfo acc = resolveAccount(accountId, null);
        List<ScannedMailMessage> candidates = new ArrayList<>();
        Store store = null;
        try {
            store = openStore(acc);
            List<Folder> targetFolders = new ArrayList<>();
            Folder inbox = store.getFolder("INBOX");
            if (inbox != null && inbox.exists()) {
                targetFolders.add(inbox);
            }
            Folder spam = findSpamFolder(store);
            if (spam != null && spam.exists() && !spam.getFullName().equalsIgnoreCase("INBOX")) {
                targetFolders.add(spam);
            }

            int limit = Math.max(1, Math.min(maxPerFolder, 100));
            for (Folder folder : targetFolders) {
                try {
                    if ((folder.getType() & Folder.HOLDS_MESSAGES) == 0) continue;
                    folder.open(Folder.READ_ONLY);
                    int total = folder.getMessageCount();
                    if (total <= 0) {
                        closeFolderSilently(folder);
                        continue;
                    }
                    int start = Math.max(1, total - limit + 1);
                    Message[] messages = folder.getMessages(start, total);
                    FetchProfile fp = new FetchProfile();
                    fp.add(FetchProfile.Item.ENVELOPE);
                    if (folder instanceof UIDFolder) {
                        fp.add(UIDFolder.FetchProfileItem.UID);
                    }
                    folder.fetch(messages, fp);

                    for (int i = messages.length - 1; i >= 0; i--) {
                        Message msg = messages[i];
                        try {
                            String subject = msg.getSubject() != null ? msg.getSubject() : "";
                            String from = formatAddresses(msg.getFrom());
                            String plainText = MailMessageContent.read(msg, true).plainText();
                            if (looksLikeDmcaNotice(subject, from, plainText)) {
                                long uid = (folder instanceof UIDFolder uf) ? uf.getUID(msg) : msg.getMessageNumber();
                                Date date = msg.getSentDate() != null ? msg.getSentDate() : msg.getReceivedDate();
                                candidates.add(new ScannedMailMessage(
                                        acc.id, acc.email, folder.getFullName(), uid, subject, from, date, plainText));
                            }
                        } catch (Exception msgEx) {
                            logger.debug("[{}] Mesaj taranırken atlandı: {}", acc.id, msgEx.getMessage());
                        }
                    }
                } catch (Exception folderEx) {
                    logger.warn("[{}] Klasör taranamadı ({}): {}", acc.id, folder.getFullName(), folderEx.getMessage());
                } finally {
                    closeFolderSilently(folder);
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Posta kutusu taranamadı (" + acc.email + "): " + e.getMessage(), e);
        } finally {
            closeStoreSilently(store);
        }
        return candidates;
    }

    private boolean looksLikeDmcaNotice(String subject, String from, String plainText) {
        String combined = ((subject != null ? subject : "") + "\n"
                + (from != null ? from : "") + "\n"
                + (plainText != null ? plainText : "")).toLowerCase(Locale.ROOT);
        return combined.contains("lumendatabase.org/notices/")
                || combined.contains("wnc-594600")
                || combined.contains("sc-noreply@google.com")
                || combined.contains("g.co/legal")
                || combined.contains("telif hakkıyla korunan içeriklerle ilgili")
                || combined.contains("notice of removal from google search")
                || (combined.contains("17 u.s.c.") && combined.contains("referans kimli"));
    }

    /**
     * Belirtilen posta kutusunun IMAP ve SMTP kimlik doğrulama / bağlantı sağlığını test eder (e-posta göndermez).
     */
    public Map<String, Object> testMailboxHealth(String accountId) {
        Map<String, Object> res = new LinkedHashMap<>();
        AccountInfo acc = ACCOUNTS.stream()
                .filter(a -> a.id.equalsIgnoreCase(accountId == null ? "" : accountId.trim()))
                .findFirst()
                .orElse(null);

        if (acc == null) {
            res.put("accountId", accountId);
            res.put("configured", false);
            res.put("imapOk", false);
            res.put("smtpOk", false);
            res.put("message", "Geçersiz posta kutusu anahtarı.");
            return res;
        }

        res.put("accountId", acc.id);
        res.put("email", acc.email);
        res.put("passwordVar", acc.passwordVariable);

        String pw = environment.getProperty(acc.passwordVariable);
        if (pw == null || pw.isBlank()) {
            res.put("configured", false);
            res.put("imapOk", false);
            res.put("smtpOk", false);
            res.put("inboxCount", 0);
            res.put("spamCount", 0);
            res.put("message", acc.passwordVariable + " ortam değişkeni tanımlı değil.");
            return res;
        }
        res.put("configured", true);

        boolean imapOk = false;
        int inboxCount = 0;
        int spamCount = 0;
        StringBuilder errMsg = new StringBuilder();
        Store store = null;
        try {
            store = openStore(acc);
            Folder inbox = store.getFolder("INBOX");
            if (inbox != null && inbox.exists()) {
                inbox.open(Folder.READ_ONLY);
                inboxCount = inbox.getMessageCount();
                closeFolderSilently(inbox);
            }
            Folder spam = findSpamFolder(store);
            if (spam != null && spam.exists()) {
                spam.open(Folder.READ_ONLY);
                spamCount = spam.getMessageCount();
                closeFolderSilently(spam);
            }
            imapOk = true;
        } catch (Exception e) {
            errMsg.append("IMAP hatası: ").append(e.getMessage());
        } finally {
            closeStoreSilently(store);
        }

        boolean smtpOk = false;
        Transport transport = null;
        try {
            JavaMailSenderImpl sender = (JavaMailSenderImpl) createMailSenderForAccount(acc);
            Session session = Session.getInstance(sender.getJavaMailProperties());
            transport = session.getTransport("smtp");
            transport.connect(MAIL_HOST, 587, acc.email, pw);
            smtpOk = true;
        } catch (Exception e) {
            if (errMsg.length() > 0) errMsg.append(" | ");
            errMsg.append("SMTP hatası: ").append(e.getMessage());
        } finally {
            if (transport != null && transport.isConnected()) {
                try {
                    transport.close();
                } catch (Exception ignored) {}
            }
        }

        res.put("imapOk", imapOk);
        res.put("smtpOk", smtpOk);
        res.put("inboxCount", inboxCount);
        res.put("spamCount", spamCount);
        res.put("message", (imapOk && smtpOk)
                ? "IMAP ve SMTP bağlantısı sağlıklı."
                : errMsg.toString());
        return res;
    }

    /**
     * Standart mail klasörlerini listeler ve okunmamış sayılarını döner
     */
    public List<MailFolderDto> getFolders(String accountKey, HttpServletRequest request) {
        AccountInfo acc = resolveAccount(accountKey, request);
        List<MailFolderDto> folderDtos = new ArrayList<>();
        Store store = null;
        try {
            store = openStore(acc);
            Folder defaultFolder = store.getDefaultFolder();
            Folder[] serverFolders = defaultFolder.list("*");

            Map<String, Folder> folderMap = new HashMap<>();
            for (Folder f : serverFolders) {
                folderMap.put(f.getFullName().toLowerCase(Locale.ROOT), f);
            }

            // Standart klasör eşlemeleri
            addFolderIfExists(folderDtos, folderMap, "inbox", "INBOX", "Gelen Kutusu", "fa-inbox");
            addFolderIfExists(folderDtos, folderMap, "sent", "Sent", "Gönderilenler", "fa-paper-plane");
            addFolderIfExists(folderDtos, folderMap, "junk", "Spam", "Spam / İstenmeyen", "fa-shield-halflf");
            addFolderIfExists(folderDtos, folderMap, "trash", "Trash", "Çöp Kutusu", "fa-trash");

            if (folderDtos.isEmpty()) {
                Folder inbox = store.getFolder("INBOX");
                if (inbox.exists()) {
                    inbox.open(Folder.READ_ONLY);
                    folderDtos.add(new MailFolderDto("INBOX", "INBOX", "Gelen Kutusu", "fa-inbox",
                            inbox.getUnreadMessageCount(), inbox.getMessageCount()));
                    inbox.close(false);
                }
            }

        } catch (Exception e) {
            logger.warn("[{}] IMAP klasörleri listelenirken hata: {}", acc.id, e.getMessage());
            folderDtos.add(new MailFolderDto("INBOX", "INBOX", "Gelen Kutusu", "fa-inbox", 0, 0));
            folderDtos.add(new MailFolderDto("Sent", "Sent", "Gönderilenler", "fa-paper-plane", 0, 0));
            folderDtos.add(new MailFolderDto("Spam", "Spam", "Spam / İstenmeyen", "fa-shield-halflf", 0, 0));
            folderDtos.add(new MailFolderDto("Trash", "Trash", "Çöp Kutusu", "fa-trash", 0, 0));
        } finally {
            closeStoreSilently(store);
        }
        return folderDtos;
    }

    private void addFolderIfExists(List<MailFolderDto> list, Map<String, Folder> map,
                                   String searchKey, String folderId, String displayName, String icon) {
        Folder matched = null;
        for (Map.Entry<String, Folder> entry : map.entrySet()) {
            String name = entry.getKey();
            if (name.equals(searchKey) || name.endsWith("." + searchKey) || name.contains(searchKey)) {
                matched = entry.getValue();
                break;
            }
        }
        if (matched != null) {
            try {
                int unread = 0;
                int total = 0;
                if ((matched.getType() & Folder.HOLDS_MESSAGES) != 0) {
                    matched.open(Folder.READ_ONLY);
                    unread = matched.getUnreadMessageCount();
                    total = matched.getMessageCount();
                    matched.close(false);
                }
                list.add(new MailFolderDto(matched.getFullName(), matched.getName(), displayName, icon, unread, total));
            } catch (Exception ignored) {
                list.add(new MailFolderDto(matched.getFullName(), matched.getName(), displayName, icon, 0, 0));
            }
        } else if (folderId.equalsIgnoreCase("INBOX")) {
            list.add(new MailFolderDto("INBOX", "INBOX", "Gelen Kutusu", icon, 0, 0));
        }
    }

    /**
     * Belirtilen klasördeki mailleri sayfalı ve optimize şekilde çeker
     */
    public Map<String, Object> getMessages(String accountKey, String folderName, int page, int size, HttpServletRequest request) {
        AccountInfo acc = resolveAccount(accountKey, request);
        Map<String, Object> result = new HashMap<>();
        List<MailDto> mailDtos = new ArrayList<>();
        Store store = null;
        Folder folder = null;

        if (page < 0) page = 0;
        if (size <= 0 || size > 100) size = 20;

        try {
            store = openStore(acc);
            folder = resolveFolder(store, folderName);
            folder.open(Folder.READ_ONLY);

            int totalMessages = folder.getMessageCount();
            int unreadCount = folder.getUnreadMessageCount();

            result.put("account", acc.id);
            result.put("accountEmail", acc.email);
            result.put("total", totalMessages);
            result.put("unread", unreadCount);
            result.put("page", page);
            result.put("size", size);
            result.put("totalPages", (int) Math.ceil((double) totalMessages / size));

            if (totalMessages > 0) {
                int end = totalMessages - (page * size);
                int start = Math.max(1, end - size + 1);

                if (end >= 1 && start <= totalMessages) {
                    Message[] messages = folder.getMessages(start, end);

                    FetchProfile fp = new FetchProfile();
                    fp.add(FetchProfile.Item.ENVELOPE);
                    fp.add(FetchProfile.Item.FLAGS);
                    fp.add(FetchProfile.Item.CONTENT_INFO);
                    if (folder instanceof UIDFolder) {
                        fp.add(UIDFolder.FetchProfileItem.UID);
                    }
                    folder.fetch(messages, fp);

                    SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");

                    for (int i = messages.length - 1; i >= 0; i--) {
                        Message msg = messages[i];
                        MailDto dto = new MailDto();
                        if (folder instanceof UIDFolder uidFolder) {
                            dto.setUid(uidFolder.getUID(msg));
                        } else {
                            dto.setUid(msg.getMessageNumber());
                        }
                        dto.setMessageNumber(msg.getMessageNumber());
                        dto.setSubject(msg.getSubject() != null ? msg.getSubject() : "(Konusuz)");
                        dto.setFrom(formatAddresses(msg.getFrom()));
                        dto.setTo(formatAddresses(msg.getRecipients(Message.RecipientType.TO)));

                        Date date = msg.getSentDate() != null ? msg.getSentDate() : msg.getReceivedDate();
                        dto.setSentDate(date);
                        dto.setFormattedDate(date != null ? sdf.format(date) : "-");
                        dto.setRead(msg.isSet(Flags.Flag.SEEN));
                        dto.setFolder(folder.getFullName());

                        dto.setSnippet(extractSnippet(msg));
                        mailDtos.add(dto);
                    }
                }
            }

            result.put("messages", mailDtos);
            result.put("success", true);

        } catch (Exception e) {
            logger.error("[{}] E-postalar çekilirken hata: {}", acc.id, e.getMessage());
            result.put("success", false);
            result.put("message", "E-postalar alınamadı: " + e.getMessage());
            result.put("messages", Collections.emptyList());
            result.put("total", 0);
            result.put("totalPages", 0);
            result.put("account", acc.id);
            result.put("accountEmail", acc.email);
        } finally {
            closeFolderSilently(folder);
            closeStoreSilently(store);
        }

        return result;
    }

    /**
     * E-posta detayını ve sanitize edilmiş gövdesini getirir
     */
    public MailDto getMessageDetail(String accountKey, String folderName, long uid, HttpServletRequest request) {
        AccountInfo acc = resolveAccount(accountKey, request);
        Store store = null;
        Folder folder = null;
        try {
            store = openStore(acc);
            folder = resolveFolder(store, folderName);
            folder.open(Folder.READ_WRITE);

            Message msg = findMessage(folder, uid);

            if (!msg.isSet(Flags.Flag.SEEN)) {
                msg.setFlag(Flags.Flag.SEEN, true);
            }

            MailDto dto = new MailDto();
            dto.setUid(uid);
            dto.setMessageNumber(msg.getMessageNumber());
            dto.setSubject(msg.getSubject() != null ? msg.getSubject() : "(Konusuz)");
            dto.setFrom(formatAddresses(msg.getFrom()));
            dto.setTo(formatAddresses(msg.getRecipients(Message.RecipientType.TO)));

            SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");
            Date date = msg.getSentDate() != null ? msg.getSentDate() : msg.getReceivedDate();
            dto.setSentDate(date);
            dto.setFormattedDate(date != null ? sdf.format(date) : "-");
            dto.setRead(true);
            dto.setFolder(folder.getFullName());

            MailMessageContent content = MailMessageContent.read(msg, true);
            MailMessageContent.Preview preview = content.preview();
            var attachments = content.attachments().stream().map(MailMessageContent.Attachment::metadata).toList();
            dto.setHtmlContent(preview.html());
            dto.setPlainTextContent(preview.plainText());
            dto.setHasRemoteImages(preview.hasRemoteImages());
            dto.setHasAttachments(!attachments.isEmpty());
            dto.setAttachmentNames(attachments.stream().map(MailAttachmentDto::name).toList());
            dto.setAttachments(attachments);

            return dto;

        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            logger.error("[{}] E-posta detayı alınırken hata: {}", acc.id, e.getMessage());
            throw new RuntimeException("E-posta detayı alınamadı: " + e.getMessage(), e);
        } finally {
            closeFolderSilently(folder);
            closeStoreSilently(store);
        }
    }

    public void downloadAttachment(String accountKey, String folderName, long uid, String attachmentId,
            HttpServletRequest request, HttpServletResponse response) throws MessagingException, IOException {
        AccountInfo account = resolveAccount(accountKey, request);
        Store store = null;
        Folder folder = null;
        try {
            store = openStore(account);
            folder = resolveFolder(store, folderName);
            folder.open(Folder.READ_ONLY);
            var attachment = MailMessageContent.read(findMessage(folder, uid), false).attachments().stream()
                    .filter(candidate -> candidate.metadata().id().equals(attachmentId))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "E-posta eki bulunamadı."));

            try (var input = attachment.part().getInputStream()) {
                response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
                response.setHeader("Content-Disposition",
                        ContentDisposition.attachment().filename(attachment.metadata().name(), StandardCharsets.UTF_8)
                                .build().toString());
                response.setHeader("Cache-Control", "private, no-store");
                response.setHeader("X-Content-Type-Options", "nosniff");
                input.transferTo(response.getOutputStream());
            }
        } finally {
            closeFolderSilently(folder);
            closeStoreSilently(store);
        }
    }

    private Message findMessage(Folder folder, long uid) throws MessagingException {
        Message message = uid > 0 ? getMessageByUid(folder, uid) : null;
        if (message == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "E-posta bulunamadı.");
        }
        return message;
    }

    /**
     * Seçilen hesap üzerinden e-posta gönderir ve IMAP Sent klasörüne kaydeder
     */
    public void sendMail(SendMailRequest request, HttpServletRequest httpRequest) {
        if (request.getTo() == null || request.getTo().isBlank()) {
            throw new IllegalArgumentException("Alıcı e-posta adresi boş olamaz.");
        }
        if (request.getSubject() == null || request.getSubject().isBlank()) {
            throw new IllegalArgumentException("E-posta konusu boş olamaz.");
        }

        AccountInfo acc = resolveAccount(request.getAccount(), httpRequest);

        try {
            JavaMailSender sender = createMailSenderForAccount(acc);
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(new InternetAddress(acc.email, acc.displayName));

            String[] toAddresses = request.getTo().split("[,;]");
            for (int i = 0; i < toAddresses.length; i++) {
                toAddresses[i] = toAddresses[i].trim();
            }
            helper.setTo(toAddresses);

            if (request.getCc() != null && !request.getCc().isBlank()) {
                helper.setCc(request.getCc().split("[,;]"));
            }
            if (request.getBcc() != null && !request.getBcc().isBlank()) {
                helper.setBcc(request.getBcc().split("[,;]"));
            }

            helper.setSubject(request.getSubject());
            helper.setText(request.getBody(), request.isHtml());
            helper.setSentDate(new Date());

            // 1. SMTP ile gönder
            sender.send(message);
            logger.info("[{}] E-posta başarıyla gönderildi: Kime={}", acc.id, request.getTo());

            // 2. Sent klasörüne kaydet
            saveToSentFolderSilently(acc, message);

        } catch (Exception e) {
            logger.error("[{}] E-posta gönderim hatası: {}", acc.id, e.getMessage(), e);
            throw new RuntimeException("E-posta gönderilemedi: " + e.getMessage(), e);
        }
    }

    public void sendSystemMail(String accountId, String to, String replyTo, String subject, String body) {
        if (to == null || to.isBlank()) {
            throw new IllegalArgumentException("Alıcı e-posta adresi boş olamaz.");
        }
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("E-posta konusu boş olamaz.");
        }
        AccountInfo acc = resolveAccount(accountId, null);
        try {
            JavaMailSender sender = createMailSenderForAccount(acc);
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(new InternetAddress(acc.email, acc.displayName));
            helper.setTo(to.trim());
            if (replyTo != null && !replyTo.isBlank()) {
                helper.setReplyTo(replyTo.trim());
            }
            helper.setSubject(subject);
            helper.setText(body != null ? body : "", false);
            helper.setSentDate(new Date());

            sender.send(message);
            logger.info("[{}] Sistem e-postası gönderildi: Kime={}", acc.id, to);
            saveToSentFolderSilently(acc, message);
        } catch (Exception e) {
            logger.error("[{}] Sistem e-postası gönderilemedi: {}", acc.id, e.getMessage(), e);
            throw new RuntimeException("E-posta gönderilemedi: " + e.getMessage(), e);
        }
    }

    private JavaMailSender createMailSenderForAccount(AccountInfo acc) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(MAIL_HOST);
        sender.setPort(587);
        sender.setUsername(acc.email);
        sender.setPassword(passwordFor(acc));
        sender.setDefaultEncoding("UTF-8");

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.ssl.checkserveridentity", "true");
        props.put("mail.smtp.connectiontimeout", "5000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        return sender;
    }

    /**
     * E-postayı siler / çöpe taşır
     */
    public void deleteMessage(String accountKey, String folderName, long uid, HttpServletRequest request) {
        AccountInfo acc = resolveAccount(accountKey, request);
        Store store = null;
        Folder folder = null;
        try {
            store = openStore(acc);
            folder = resolveFolder(store, folderName);
            folder.open(Folder.READ_WRITE);

            Message msg = getMessageByUid(folder, uid);
            if (msg == null) throw new IllegalArgumentException("E-posta bulunamadı.");

            if (isTrashFolder(folderName)) {
                msg.setFlag(Flags.Flag.DELETED, true);
            } else {
                Folder trashFolder = findTrashFolder(store);
                if (trashFolder != null && trashFolder.exists()) {
                    trashFolder.open(Folder.READ_WRITE);
                    folder.copyMessages(new Message[]{msg}, trashFolder);
                    trashFolder.close(false);
                    msg.setFlag(Flags.Flag.DELETED, true);
                } else {
                    msg.setFlag(Flags.Flag.DELETED, true);
                }
            }
        } catch (Exception e) {
            logger.error("[{}] Mesaj silinemedi: {}", acc.id, e.getMessage());
            throw new RuntimeException("Silme işlemi başarısız: " + e.getMessage(), e);
        } finally {
            closeFolderSilently(folder, true);
            closeStoreSilently(store);
        }
    }

    /**
     * E-postayı spama taşır
     */
    public void moveToSpam(String accountKey, String folderName, long uid, HttpServletRequest request) {
        AccountInfo acc = resolveAccount(accountKey, request);
        Store store = null;
        Folder folder = null;
        try {
            store = openStore(acc);
            folder = resolveFolder(store, folderName);
            folder.open(Folder.READ_WRITE);

            Message msg = getMessageByUid(folder, uid);
            if (msg == null) throw new IllegalArgumentException("E-posta bulunamadı.");

            Folder spamFolder = findSpamFolder(store);
            if (spamFolder != null && spamFolder.exists()) {
                spamFolder.open(Folder.READ_WRITE);
                folder.copyMessages(new Message[]{msg}, spamFolder);
                spamFolder.close(false);
                msg.setFlag(Flags.Flag.DELETED, true);
            } else {
                throw new IllegalStateException("Spam/Junk klasörü bulunamadı.");
            }
        } catch (Exception e) {
            logger.error("[{}] Mesaj spama taşınamadı: {}", acc.id, e.getMessage());
            throw new RuntimeException("Spam işlemi başarısız: " + e.getMessage(), e);
        } finally {
            closeFolderSilently(folder, true);
            closeStoreSilently(store);
        }
    }

    /**
     * E-posta okundu durumunu günceller
     */
    public void markAsRead(String accountKey, String folderName, long uid, boolean read, HttpServletRequest request) {
        AccountInfo acc = resolveAccount(accountKey, request);
        Store store = null;
        Folder folder = null;
        try {
            store = openStore(acc);
            folder = resolveFolder(store, folderName);
            folder.open(Folder.READ_WRITE);

            Message msg = getMessageByUid(folder, uid);
            if (msg != null) {
                msg.setFlag(Flags.Flag.SEEN, read);
            }
        } catch (Exception e) {
            logger.error("[{}] Okundu durumu güncellenemedi: {}", acc.id, e.getMessage());
            throw new RuntimeException("Durum güncellenemedi: " + e.getMessage(), e);
        } finally {
            closeFolderSilently(folder);
            closeStoreSilently(store);
        }
    }

    // --- YARDIMCI METODLAR ---

    private Message getMessageByUid(Folder folder, long uid) throws MessagingException {
        if (folder instanceof UIDFolder uidFolder) {
            return uidFolder.getMessageByUID(uid);
        }
        if (uid <= Integer.MAX_VALUE) {
            return folder.getMessage((int) uid);
        }
        return null;
    }

    private Folder resolveFolder(Store store, String folderName) throws MessagingException {
        if (folderName == null || folderName.isBlank() || folderName.equalsIgnoreCase("inbox")) {
            return store.getFolder("INBOX");
        }
        Folder f = store.getFolder(folderName);
        if (!f.exists()) {
            Folder[] all = store.getDefaultFolder().list("*");
            for (Folder item : all) {
                if (item.getName().equalsIgnoreCase(folderName) || item.getFullName().equalsIgnoreCase(folderName)) {
                    return item;
                }
            }
        }
        return f;
    }

    private Folder findTrashFolder(Store store) throws MessagingException {
        Folder[] all = store.getDefaultFolder().list("*");
        for (Folder f : all) {
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (n.contains("trash") || n.contains("silinen") || n.contains("deleted")) {
                return f;
            }
        }
        return null;
    }

    private Folder findSpamFolder(Store store) throws MessagingException {
        Folder[] all = store.getDefaultFolder().list("*");
        for (Folder f : all) {
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (n.contains("spam") || n.contains("junk") || n.contains("önemsiz")) {
                return f;
            }
        }
        return null;
    }

    private boolean isTrashFolder(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.contains("trash") || lower.contains("deleted") || lower.contains("silinen");
    }

    private void saveToSentFolderSilently(AccountInfo acc, MimeMessage message) {
        Store store = null;
        Folder sentFolder = null;
        try {
            store = openStore(acc);
            Folder[] all = store.getDefaultFolder().list("*");
            for (Folder f : all) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (n.contains("sent") || n.contains("gönderil")) {
                    sentFolder = f;
                    break;
                }
            }
            if (sentFolder != null && sentFolder.exists()) {
                sentFolder.open(Folder.READ_WRITE);
                message.setFlag(Flags.Flag.SEEN, true);
                sentFolder.appendMessages(new Message[]{message});
            }
        } catch (Exception ex) {
            logger.debug("[{}] Gönderilen e-posta Sent klasörüne kopyalanamadı: {}", acc.id, ex.getMessage());
        } finally {
            closeFolderSilently(sentFolder);
            closeStoreSilently(store);
        }
    }

    private String formatAddresses(Address[] addresses) {
        if (addresses == null || addresses.length == 0) return "-";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < addresses.length; i++) {
            if (i > 0) sb.append(", ");
            Address addr = addresses[i];
            if (addr instanceof InternetAddress ia) {
                if (ia.getPersonal() != null && !ia.getPersonal().isBlank()) {
                    sb.append(ia.getPersonal()).append(" <").append(ia.getAddress()).append(">");
                } else {
                    sb.append(ia.getAddress());
                }
            } else {
                sb.append(addr.toString());
            }
        }
        return sb.toString();
    }

    private String extractSnippet(Message msg) {
        try {
            String text = MailMessageContent.read(msg, true).plainText().replaceAll("\\s+", " ").trim();
            return text.length() > 120 ? text.substring(0, 117) + "..." : text;
        } catch (IOException | MessagingException ignored) {
            return "";
        }
    }

    private void closeFolderSilently(Folder folder) {
        closeFolderSilently(folder, false);
    }

    private void closeFolderSilently(Folder folder, boolean expunge) {
        if (folder != null && folder.isOpen()) {
            try {
                folder.close(expunge);
            } catch (Exception ignored) {}
        }
    }

    private void closeStoreSilently(Store store) {
        if (store != null && store.isConnected()) {
            try {
                store.close();
            } catch (Exception ignored) {}
        }
    }
}
