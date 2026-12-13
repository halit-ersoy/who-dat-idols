package com.ses.whodatidols.service;

import com.ses.whodatidols.model.DmcaNotice;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DmcaParserServiceTest {

    private final DmcaParserService parser = new DmcaParserService();

    private static final String SAMPLE_WNC_1 = """
            Telif hakkıyla korunan içeriklerle ilgili Google'dan bildirim
            Google Search Console Team<sc-noreply@google.com>
            You

            Telif hakkıyla korunan içeriklerle ilgili Google'dan bildirim
            https://whodatidols.com/ mülkünün sahibine,

            Aldığımız bildirimi, kişisel verileri ifşa edici bilgiler çıkarılmış olarak, yasal şikayet bildirimlerinin gönderildiği üçüncü taraf bir yetkili olan Lumen'in şu adresteki web sitesinde bulabilirsiniz: https://lumendatabase.org/notices/104763343.

            Söz konusu işlemi yaparken lütfen şu referans kimliğini kullanın: 9-9931000041622-1655726532

            Bu işlemden etkilenen URL'ler şunlardır:
            https://whodatidols.com/we-are-all-trying-here-1-sezon-1-bolum

            Daha fazla yardıma mı ihtiyacınız var?
            Orijinal Hak Talebinin Ayrıntıları
            İddianın yapıldığı tarih: 5 Ara 2026
            Temsil edilen hak sahibi: Guler Tarım
            İddianın açıklaması: I am Ryan Mitchell, Tour Manager for LaughTrack Productions. I am writing to report the illegal distribution of our proprietary stand-up comedy special "Live in Chicago: Uncensored" (2026). Infringing full-length HD video files and MP4 downloads are being distributed without authorization at the reported URLs. This violates the Digital Millennium Copyright Act, 17 U.S.C. § 512, and is causing severe financial damage to our business. I have a good faith belief that the use of the material in the manner complained of is not authorized by the copyright owner, its agent, or the law. I state under penalty of perjury that the information in this notification is accurate, and that I am authorized to act on behalf of the owner of an exclusive right that is allegedly infringed. Please remove this material from your index immediately. Ryan Mitchell.
            Message type: [WNC-594600]
            """;

    private static final String SAMPLE_WNC_2 = """
            Telif hakkıyla korunan içeriklerle ilgili Google'dan bildirim
            https://whodatidols.com/ mülkünün sahibine,
            Lumen: https://lumendatabase.org/notices/104751720.
            Referans kimliğini kullanın: 5-0769000042244-1795624991

            Bu işlemden etkilenen URL'ler şunlardır:
            https://whodatidols.com/ao-haru-ride-2-sezon-4-bolum

            Daha fazla yardıma mı ihtiyacınız var?
            İddianın yapıldığı tarih: 4 Ara 2026
            Temsil edilen hak sahibi: Bayraktar Hukuk ve Danışmanlık
            İddianın açıklaması: I am Kenji Sato, Publishing Director for NovaComics. I am writing to report the illegal distribution of our proprietary graphic novel "Cyber City Chronicles Vol. 4" (2026). This violates the Digital Millennium Copyright Act, 17 U.S.C. § 512, and is causing severe financial damage to our business. I state under penalty of perjury that this notification is accurate.
            Message type: [WNC-594600]
            """;

    private static final String SAMPLE_FORWARDED_SAFE_FILMLER = """
            ---------- Forwarded message ---------
            From: Google Search Console Team <sc-noreply@google.com>
            Subject: Telif hakkıyla korunan içeriklerle ilgili Google'dan bildirim

            > Telif hakkıyla korunan içeriklerle ilgili Google'dan bildirim
            > https://whodatidols.com/ mülkünün sahibine,
            > https://lumendatabase.org/notices/104746287
            > Söz konusu işlemi yaparken lütfen şu referans kimliğini kullanın: 3-1122000049988-7766554433
            > Bu işlemden etkilenen URL'ler şunlardır:
            > https://whodatidols.com/Filmler
            > https://bldizi.com/diziler
            >
            > Daha fazla yardıma mı ihtiyacınız var?
            > İddianın yapıldığı tarih: 3 Ara 2026
            > Temsil edilen hak sahibi: Yıldız İnşaat A.Ş.
            > İddianın açıklaması: I am Alex Mercer reporting unauthorized Android APK installer and Lightroom XMP presets distribution under 17 U.S.C. § 512 causing severe financial damage. I state under penalty of perjury.
            > Message type: [WNC-594600]
            """;

    @Test
    void parsesSingleFakeStandupNotice() {
        List<DmcaNotice> notices = parser.parseBulkText(SAMPLE_WNC_1, "whodatidols", "whodatidols-telif", "telif@whodatidols.com", "Telif bildirimi");
        assertEquals(1, notices.size());

        DmcaNotice n = notices.get(0);
        assertEquals("whodatidols", n.getSite());
        assertEquals("104763343", n.getLumenId());
        assertEquals("https://lumendatabase.org/notices/104763343", n.getLumenUrl());
        assertEquals("9-9931000041622-1655726532", n.getReferenceId());
        assertEquals("https://whodatidols.com/we-are-all-trying-here-1-sezon-1-bolum", n.getAffectedUrl());
        assertEquals("Guler Tarım", n.getClaimant());
        assertEquals("5 Ara 2026", n.getClaimDateText());
        assertEquals("SENSITIVE", n.getRiskLevel());
        assertTrue(n.getFakeScore() >= 70, "Expected high fake score but got " + n.getFakeScore());
        assertEquals("FAKE_FLAGGED", n.getStatus());
    }

    @Test
    void parsesBulkEmailsAndForwardedQuotedMultiUrlSafePages() {
        String bulk = SAMPLE_WNC_1 + "\n\n" + SAMPLE_WNC_2 + "\n\n" + SAMPLE_FORWARDED_SAFE_FILMLER;
        List<DmcaNotice> notices = parser.parseBulkText(bulk, "whodatidols", "manual", "manual", "Bulk");

        assertEquals(4, notices.size());

        DmcaNotice filmler = notices.get(2);
        assertEquals("whodatidols", filmler.getSite());
        assertEquals("https://whodatidols.com/Filmler", filmler.getAffectedUrl());
        assertEquals("SAFE", filmler.getRiskLevel());
        assertEquals("3-1122000049988-7766554433", filmler.getReferenceId());
        assertTrue(filmler.getFakeScore() >= 75);

        DmcaNotice blDiziler = notices.get(3);
        assertEquals("bldizi", blDiziler.getSite());
        assertEquals("https://bldizi.com/diziler", blDiziler.getAffectedUrl());
        assertEquals("SAFE", blDiziler.getRiskLevel());
    }

    @Test
    void buildsCounterNoticeAndBulkAbuseReport() {
        List<DmcaNotice> notices = parser.parseBulkText(SAMPLE_WNC_2 + "\n\n" + SAMPLE_FORWARDED_SAFE_FILMLER,
                "whodatidols", "whodatidols-telif", "telif@whodatidols.com", "Test");
        assertFalse(notices.isEmpty());

        DmcaParserService.LegalProfile profile = new DmcaParserService.LegalProfile(
                "Halit Admin", "Site Owner", "Istanbul, Turkey", "+905550000000", "telif@whodatidols.com", "Turkey", "/s/ Halit Admin"
        );
        String body = parser.buildStatutoryCounterNoticeEmailBody(notices.get(0), profile);
        assertTrue(body.contains("17 U.S.C. § 512(g)(3)"));
        assertTrue(body.contains("5-0769000042244-1795624991"));
        assertTrue(body.contains("/s/ Halit Admin"));

        String abuse = parser.buildBulkAbuseReport(notices, "telif@whodatidols.com");
        assertTrue(abuse.contains("https://lumendatabase.org/notices/104751720"));
        assertTrue(abuse.contains("https://whodatidols.com/Filmler"));
        assertTrue(abuse.contains("https://bldizi.com/diziler"));
    }
}
