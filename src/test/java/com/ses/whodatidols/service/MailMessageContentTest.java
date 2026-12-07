package com.ses.whodatidols.service;

import jakarta.activation.DataHandler;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class MailMessageContentTest {
    @Test
    void preservesStyledHtmlAndInlineImageWithSeparatelyDownloadableAttachments() throws Exception {
        byte[] logoBytes = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jCioAAAAASUVORK5CYII=");
        MimeBodyPart logo = new MimeBodyPart();
        logo.setDataHandler(new DataHandler(new ByteArrayDataSource(logoBytes, "image/png")));
        logo.setContentID("<brand-logo@example.test>");
        logo.setDisposition("inline");
        logo.setFileName("logo.png");

        MimeBodyPart html = new MimeBodyPart();
        html.setContent("""
                <html><head><style>.brand { background: #abc; }</style></head>
                <body dir="ltr"><table cellspacing="4" class="brand"><tr><td>Duyuru</td></tr></table>
                <img src="cid:brand-logo@example.test" alt="Logo">
                <img src="https://images.example.test/banner.png">
                <a href="https://example.test/">Site</a></body></html>
                """, "text/html; charset=UTF-8");

        MimeMultipart related = new MimeMultipart("related");
        related.addBodyPart(html);
        related.addBodyPart(logo);
        MimeBodyPart rich = new MimeBodyPart();
        rich.setContent(related);
        MimeBodyPart plain = new MimeBodyPart();
        plain.setText("Duyuru", "UTF-8");
        MimeMultipart alternative = new MimeMultipart("alternative");
        alternative.addBodyPart(plain);
        alternative.addBodyPart(rich);
        MimeBodyPart body = new MimeBodyPart();
        body.setContent(alternative);

        byte[] fileBytes = {1, 2, 3, 4};
        MimeBodyPart file = new MimeBodyPart();
        file.setDataHandler(new DataHandler(new ByteArrayDataSource(fileBytes, "application/octet-stream")));
        file.setFileName("rapor.bin");
        MimeMultipart mixed = new MimeMultipart("mixed");
        mixed.addBodyPart(body);
        mixed.addBodyPart(file);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        message.setContent(mixed);
        message.saveChanges();
        ByteArrayOutputStream wire = new ByteArrayOutputStream();
        message.writeTo(wire);
        MimeMessage received = new MimeMessage(message.getSession(), new ByteArrayInputStream(wire.toByteArray()));

        var content = MailMessageContent.read(received, true);
        var preview = content.preview();
        var document = Jsoup.parse(preview.html());
        assertTrue(preview.hasRemoteImages());
        assertEquals("Duyuru", preview.plainText());
        assertEquals("4", document.selectFirst("table.brand").attr("cellspacing"));
        assertTrue(document.selectFirst("style").data().contains("background: #abc"));
        assertEquals("https://images.example.test/banner.png", document.select("img").get(1).attr("src"));
        assertEquals("data:image/png;base64," + Base64.getEncoder().encodeToString(logoBytes),
                document.select("img").get(0).attr("src"));
        assertEquals("_blank", document.selectFirst("a").attr("target"));
        assertEquals(2, content.attachments().size());

        var download = MailMessageContent.read(received, false).attachments().stream()
                .filter(attachment -> attachment.metadata().id().equals("0.1"))
                .findFirst().orElseThrow();
        assertEquals("rapor.bin", download.metadata().name());
        try (var input = download.part().getInputStream()) {
            assertArrayEquals(fileBytes, input.readAllBytes());
        }
    }

    @Test
    void plainTextIsEscapedAndNewlinesAreKept() throws Exception {
        MimeBodyPart message = new MimeBodyPart();
        message.setText("Birinci satır\n<örnek>", "UTF-8");

        var preview = MailMessageContent.read(message, true).preview();
        var paragraph = Jsoup.parse(preview.html()).selectFirst("pre.message-text");
        assertNotNull(paragraph);
        assertEquals("Birinci satır\n<örnek>", paragraph.wholeText());
        assertFalse(preview.hasRemoteImages());
    }
}
