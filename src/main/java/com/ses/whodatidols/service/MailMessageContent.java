package com.ses.whodatidols.service;

import com.ses.whodatidols.viewmodel.MailAttachmentDto;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.ContentType;
import org.jsoup.Jsoup;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class MailMessageContent {
    private static final int MAX_INLINE_IMAGE = 2 * 1024 * 1024;
    private static final int MAX_INLINE_TOTAL = 6 * 1024 * 1024;
    private static final Set<String> INLINE_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp", "image/bmp", "image/avif");
    private static final Pattern REMOTE_STYLE_IMAGE = Pattern.compile(
            "url\\(\\s*['\"]?(?:https:)?//", Pattern.CASE_INSENSITIVE);

    private static final Safelist MAIL_HTML = Safelist.relaxed()
            .addTags("style", "center", "font", "hr", "thead", "tfoot", "colgroup", "col")
            .addAttributes(":all", "class", "id", "style", "dir", "align", "valign", "bgcolor")
            .addAttributes("table", "width", "border", "cellpadding", "cellspacing")
            .addAttributes("td", "width", "height")
            .addAttributes("th", "width", "height")
            .addAttributes("font", "face", "size", "color")
            .addAttributes("a", "title")
            .addAttributes("img", "title")
            .addProtocols("a", "href", "http", "https", "mailto")
            .removeProtocols("a", "href", "ftp")
            .removeProtocols("img", "src", "http", "https")
            .addEnforcedAttribute("a", "target", "_blank")
            .addEnforcedAttribute("a", "rel", "noopener noreferrer");

    private String plainText;
    private String html;
    private final List<Attachment> attachments = new ArrayList<>();

    record Attachment(MailAttachmentDto metadata, Part part, String contentId) {}

    record Preview(String html, String plainText, boolean hasRemoteImages) {}

    static MailMessageContent read(Part part, boolean readText) throws MessagingException, IOException {
        MailMessageContent content = new MailMessageContent();
        content.collect(part, "0", 0, readText, true, false);
        return content;
    }

    List<Attachment> attachments() {
        return attachments;
    }

    String plainText() {
        return plainText != null && !plainText.isBlank() ? plainText
                : html != null ? Jsoup.parse(html).text() : "";
    }

    Preview preview() throws MessagingException, IOException {
        if (html == null || html.isBlank()) {
            Document document = Document.createShell("");
            if (plainText == null || plainText.isBlank()) {
                document.body().appendElement("p").text("E-posta içeriği boş.");
            } else {
                document.body().appendElement("pre").addClass("message-text").text(plainText);
            }
            return new Preview(document.body().outerHtml(), plainText(), false);
        }

        Document source = Jsoup.parse(html);
        source.select("script, iframe, object, embed, applet, form, template, svg, math").remove();
        Document clean = new Cleaner(MAIL_HTML).clean(source);
        // Keep the original stylesheet order inside the sandboxed preview.
        for (Element style : source.head().getElementsByTag("style").reversed()) {
            Element stylesheet = clean.body().prependElement("style").appendChild(new DataNode(style.data()));
            if (style.hasAttr("media")) stylesheet.attr("media", style.attr("media"));
        }
        for (String attribute : List.of("style", "class", "id", "dir", "bgcolor")) {
            if (source.body().hasAttr(attribute)) {
                clean.body().attr(attribute, source.body().attr(attribute));
            }
        }
        boolean hasRemoteImages = REMOTE_STYLE_IMAGE.matcher(clean.body().outerHtml()).find();
        Map<String, Attachment> inline = new HashMap<>();
        for (Attachment attachment : attachments) {
            if (!attachment.contentId().isEmpty() && INLINE_TYPES.contains(attachment.metadata().contentType())) {
                inline.putIfAbsent(attachment.contentId(), attachment);
            }
        }

        int remaining = MAX_INLINE_TOTAL;
        for (Element image : clean.select("img[src]")) {
            String src = image.attr("src").strip();
            image.removeAttr("src");
            if (src.startsWith("//")) {
                src = "https:" + src;
            }
            if (src.regionMatches(true, 0, "https://", 0, 8)) {
                image.attr("src", src);
                hasRemoteImages = true;
            } else if (src.regionMatches(true, 0, "cid:", 0, 4)) {
                Attachment attachment = inline.get(normalizeCid(src.substring(4)));
                int limit = Math.min(remaining, MAX_INLINE_IMAGE);
                if (attachment != null && limit > 0) {
                    try (var input = attachment.part().getInputStream()) {
                        byte[] bytes = input.readNBytes(limit + 1);
                        if (bytes.length > 0 && bytes.length <= limit) {
                            image.attr("src", "data:" + attachment.metadata().contentType() + ";base64,"
                                    + Base64.getEncoder().encodeToString(bytes));
                            remaining -= bytes.length;
                        }
                    } catch (MessagingException | IOException ignored) {
                        // The message and downloadable attachment remain available.
                    }
                }
            } else if (src.startsWith("data:image/") && src.length() <= MAX_INLINE_IMAGE * 4 / 3) {
                int separator = src.indexOf(";base64,");
                if (separator > 5 && INLINE_TYPES.contains(src.substring(5, separator))
                        && src.length() <= remaining) {
                    image.attr("src", src);
                    remaining -= src.length();
                }
            }
        }
        return new Preview(clean.body().outerHtml(), plainText(), hasRemoteImages);
    }

    private void collect(Part part, String id, int depth, boolean readText, boolean bodyPart, boolean alternative)
            throws MessagingException, IOException {
        if (depth > 30) {
            throw new MessagingException("MIME iç içe geçme sınırı aşıldı.");
        }

        String filename = part.getFileName();
        String disposition = part.getDisposition();
        boolean attachment = Part.ATTACHMENT.equalsIgnoreCase(disposition) || filename != null;
        if (!attachment && part.isMimeType("multipart/*")) {
            if (part.getContent() instanceof Multipart multipart) {
                int root = part.isMimeType("multipart/related") ? relatedRoot(part, multipart) : -1;
                boolean preferLater = alternative || part.isMimeType("multipart/alternative");
                for (int i = 0; i < multipart.getCount(); i++) {
                    collect(multipart.getBodyPart(i), id + "." + i, depth + 1, readText,
                            bodyPart && (root < 0 || root == i), preferLater);
                }
            }
            return;
        }

        if (!attachment && bodyPart && (part.isMimeType("text/plain") || part.isMimeType("text/html"))) {
            if (readText && part.getContent() instanceof String text && !text.isBlank()) {
                if (part.isMimeType("text/plain")) {
                    if (plainText == null || alternative) plainText = text;
                } else if (html == null || alternative) {
                    html = text;
                }
            }
            return;
        }

        String mediaType = contentType(part).getBaseType().toLowerCase(Locale.ROOT);
        String defaultName = switch (mediaType) {
            case "text/calendar" -> "takvim.ics";
            case "message/rfc822" -> "ileti.eml";
            default -> "ek-dosya";
        };
        String name = filename == null ? defaultName : filename.replaceAll("[\\p{Cntrl}/\\\\]", "_").strip();
        if (name.isBlank() || name.equals(".") || name.equals("..")) name = defaultName;
        attachments.add(new Attachment(new MailAttachmentDto(id, name, mediaType, part.getSize()), part, contentId(part)));
    }

    private static int relatedRoot(Part part, Multipart multipart) throws MessagingException {
        String start = normalizeCid(contentType(part).getParameter("start"));
        if (!start.isEmpty()) {
            for (int i = 0; i < multipart.getCount(); i++) {
                if (start.equals(contentId(multipart.getBodyPart(i)))) return i;
            }
        }
        return 0;
    }

    private static ContentType contentType(Part part) throws MessagingException {
        try {
            return new ContentType(part.getContentType());
        } catch (jakarta.mail.internet.ParseException ignored) {
            return new ContentType("application", "octet-stream", null);
        }
    }

    private static String contentId(Part part) throws MessagingException {
        String[] header = part.getHeader("Content-ID");
        return normalizeCid(header == null || header.length == 0 ? null : header[0]);
    }

    private static String normalizeCid(String value) {
        if (value == null) return "";
        String normalized = value.strip();
        if (normalized.startsWith("<") && normalized.endsWith(">")) {
            normalized = normalized.substring(1, normalized.length() - 1);
        }
        return normalized.toLowerCase(Locale.ROOT);
    }
}
