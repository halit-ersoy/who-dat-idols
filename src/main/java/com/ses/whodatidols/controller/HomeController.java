package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Movie;
import com.ses.whodatidols.model.Series;
import com.ses.whodatidols.repository.SeriesRepository;
import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.MovieRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.service.MovieService;
import com.ses.whodatidols.service.SeriesService;
import com.ses.whodatidols.service.SeoService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import java.net.URI;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

import com.ses.whodatidols.viewmodel.PageResponse;

@Controller
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class HomeController {
    private final PersonRepository personRepository;
    private final MovieService movieService;
    private final SeriesService seriesService;
    private final MovieRepository movieRepository;
    private final SeriesRepository seriesRepository;
    private final com.ses.whodatidols.repository.SystemSettingRepository systemSettingRepository;
    private final com.ses.whodatidols.service.LoginAttemptService loginAttemptService;
    private final jakarta.servlet.http.HttpServletRequest request;
    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    private final SeoService seoService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.ses.whodatidols.service.AccountLinkService accountLinkService;
    private final com.ses.whodatidols.service.CustomPageService customPageService;

    @org.springframework.beans.factory.annotation.Value("${media.profile.images.path}")
    private String profileImagesPath;

    public HomeController(PersonRepository personRepository, MovieService movieService,
            SeriesService seriesService, MovieRepository movieRepository,
            SeriesRepository seriesRepository,
            com.ses.whodatidols.repository.SystemSettingRepository systemSettingRepository,
            com.ses.whodatidols.service.LoginAttemptService loginAttemptService,
            jakarta.servlet.http.HttpServletRequest request,
            org.springframework.jdbc.core.JdbcTemplate jdbcTemplate,
            SeoService seoService,
            com.ses.whodatidols.service.CustomPageService customPageService) {
        this.personRepository = personRepository;
        this.movieService = movieService;
        this.seriesService = seriesService;
        this.movieRepository = movieRepository;
        this.seriesRepository = seriesRepository;
        this.systemSettingRepository = systemSettingRepository;
        this.loginAttemptService = loginAttemptService;
        this.request = request;
        this.jdbcTemplate = jdbcTemplate;
        this.seoService = seoService;
        this.customPageService = customPageService;
    }

    @GetMapping("/")
    public ResponseEntity<Resource> getIndex() {
        try {
            Resource htmlPage = new ClassPathResource("static/homepage/html/index.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping({"/series/{slug:[a-zA-Z0-9-'’→]+}", "/dizi/{slug:[a-zA-Z0-9-'’→]+}", "/program/{slug:[a-zA-Z0-9-'’→]+}"})
    public ResponseEntity<?> seriesPageByExplicitRoute(
            @PathVariable("slug") String slug,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        return watchPageBySlug(slug, cookie);
    }

    @Cacheable(value = "featuredMovies", key = "#page + '-' + #size")
    @GetMapping("/api/featured-content/movies")
    @ResponseBody
    public ResponseEntity<PageResponse<FeaturedItem>> getFeaturedMoviesPaged(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {

        int offset = (page - 1) * size;
        List<Movie> movies = movieRepository.findRecentMoviesPaged(offset, size);
        int totalElements = movieRepository.countAllMovies();
        int totalPages = (int) Math.ceil((double) totalElements / size);

        List<FeaturedItem> movieItems = new java.util.ArrayList<>();
        for (Movie m : movies) {
            FeaturedItem item = new FeaturedItem();
            item.id = m.getSlug() != null ? m.getSlug() : m.getId().toString();
            item.title = m.getName();
            item.image = "/media/image/" + m.getId();

            if (m.getCountry() != null && !m.getCountry().isEmpty()) {
                item.country = m.getCountry();
            } else {
                item.country = mapLanguageToCode(m.getLanguage());
            }

            item.isNew = isRecent(m.getUploadDate());
            item.isSeriesNew = false;
            item.uploadDate = m.getUploadDate() != null ? m.getUploadDate().toEpochMilli() : null;
            item.seriesUploadDate = null;
            item.isFinal = false; // Filmler için genelde false
            item.season = null;
            item.episode = null;
            item.finalStatus = 0;
            item.seriesType = "Film";

            movieItems.add(item);
        }

        PageResponse<FeaturedItem> response = new PageResponse<>(movieItems, totalPages, page, totalElements);
        return ResponseEntity.ok(response);
    }

    @Cacheable(value = "featuredTv", key = "#page + '-' + #size")
    @GetMapping("/api/featured-content/tv")
    @ResponseBody
    public ResponseEntity<PageResponse<FeaturedItem>> getFeaturedTvPaged(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {

        int offset = (page - 1) * size;

        int totalElements = seriesService.countRecentCondensedEpisodes();
        int totalPages = (int) Math.ceil((double) totalElements / size);

        List<com.ses.whodatidols.viewmodel.FeaturedTvItemDto> dtos = seriesService
                .getRecentCondensedEpisodesPaged(offset, size);

        List<FeaturedItem> tvItems = new java.util.ArrayList<>();
        for (com.ses.whodatidols.viewmodel.FeaturedTvItemDto dto : dtos) {
            FeaturedItem item = new FeaturedItem();
            item.id = dto.getId();
            item.title = dto.getTitle();
            item.season = dto.getSeason();
            item.episode = dto.getEpisode();
            item.isNew = dto.isNew();
            item.isSeriesNew = dto.isSeriesNew();
            item.uploadDate = dto.getUploadDate();
            item.seriesUploadDate = dto.getSeriesUploadDate();
            item.isFinal = dto.isFinal();
            item.image = dto.getImage();
            item.finalStatus = dto.getFinalStatus();
            item.seriesType = dto.getSeriesType();

            if (dto.getCountry() != null && !dto.getCountry().isEmpty()) {
                item.country = dto.getCountry();
            } else {
                item.country = mapLanguageToCode(dto.getLanguage());
            }

            tvItems.add(item);
        }

        PageResponse<FeaturedItem> response = new PageResponse<>(tvItems, totalPages, page, totalElements);
        return ResponseEntity.ok(response);
    }

    private String mapLanguageToCode(String lang) {
        if (lang == null)
            return "kr"; // Varsayılan
        lang = lang.toLowerCase();
        if (lang.contains("kore") || lang.contains("korea"))
            return "kr";
        if (lang.contains("japon") || lang.contains("japan"))
            return "jp";
        if (lang.contains("çin") || lang.contains("china"))
            return "cn";
        if (lang.contains("tayland") || lang.contains("thai"))
            return "th";
        if (lang.contains("tayvan") || lang.contains("taiwan"))
            return "tw";
        if (lang.contains("filipin") || lang.contains("phili"))
            return "ph";
        if (lang.contains("endonez") || lang.contains("indon"))
            return "id";
        if (lang.contains("malez") || lang.contains("malay"))
            return "my";
        if (lang.contains("singa"))
            return "sg";
        if (lang.contains("lehçe") || lang.contains("polon") || lang.contains("poland"))
            return "pl";
        if (lang.contains("avustral") || lang.contains("austral"))
            return "au";
        if (lang.contains("portekiz") || lang.contains("portugu"))
            return "pt";
        return "kr"; // Bilinmiyorsa Kore varsay
    }

    private boolean isRecent(Instant uploadDate) {
        if (uploadDate == null)
            return false;
        return uploadDate.isAfter(Instant.now().minus(24, ChronoUnit.HOURS));
    }

    // DTO Classes
    public static class FeaturedContentResponse {
        public List<FeaturedItem> movies;
        public List<FeaturedItem> tv;
    }

    public static class FeaturedItem {
        public String id;
        public String title;
        public Integer season;
        public Integer episode;
        public boolean isNew;
        public boolean isSeriesNew;
        public Long uploadDate;
        public Long seriesUploadDate;
        public boolean isFinal;
        public String image;
        public String country;
        public int finalStatus;
        public String seriesType;
    }

    @GetMapping({"/takvim", "/calendar"})
    public ResponseEntity<Resource> getCalendarPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/calendar/html/calendar.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/about")
    public ResponseEntity<Resource> getAboutPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/about/html/about.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/privacy_policy")
    public ResponseEntity<Resource> getPrivacyPolicyPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/privacy_policy/html/privacy_policy.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/terms_of_use")
    public ResponseEntity<Resource> getTermsOfUsePage() {
        try {
            Resource htmlPage = new ClassPathResource("static/terms_of_use/html/terms_of_use.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/sss")
    public ResponseEntity<Resource> getFAQPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/sss/html/sss.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/watch")
    public ResponseEntity<?> getWatchPage(
            @RequestParam(value = "id", required = false) String id,
            @RequestParam(value = "slug", required = false) String slug) {
        if (slug != null && !slug.isBlank()) {
            return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                    .header(HttpHeaders.LOCATION, "/" + slug.trim())
                    .build();
        }
        if (id != null && !id.isBlank()) {
            String resolvedSlug = seoService.resolveIdToSlug(id.trim());
            if (resolvedSlug != null && !resolvedSlug.isBlank()) {
                return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                        .header(HttpHeaders.LOCATION, "/" + resolvedSlug)
                        .build();
            }
            return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                    .header(HttpHeaders.LOCATION, "/" + id.trim())
                    .build();
        }
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                .header(HttpHeaders.LOCATION, "/")
                .build();
    }

    @GetMapping("/{slug:[\\p{L}0-9-'’→&_]+}")
    public ResponseEntity<?> watchPageBySlug(
            @PathVariable("slug") String slug,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {

        // 0. Check Custom Landing / Static Pages
        if (customPageService.findActiveBySlug(slug).isPresent()) {
            return customPageService.servePageFile(slug, null, request);
        }

        // If requested slug is actually a UUID, redirect 301 to its clean slug
        UUID uid = null;
        try {
            uid = UUID.fromString(slug);
        } catch (Exception ignored) {
        }

        if (uid != null) {
            // 1. Check Upcoming by UUID
            try {
                List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                        "SELECT TOP 1 Slug, Name, isBl, ReferenceId FROM Upcoming WHERE ID = ?", uid);
                if (!rows.isEmpty()) {
                    Map<String, Object> row = rows.get(0);
                    Boolean isBl = (Boolean) row.get("isBl");
                    String publishedSlug = resolvePublishedSlugFromUpcomingRef(row.get("ReferenceId"));
                    String targetSlug = (publishedSlug != null && !publishedSlug.isBlank())
                            ? publishedSlug
                            : (String) row.get("Slug");
                    if (targetSlug == null || targetSlug.isBlank()) {
                        String name = (String) row.get("Name");
                        if (name != null) {
                            targetSlug = name.toLowerCase(java.util.Locale.ROOT)
                                    .replaceAll("[^a-z0-9]+", "-")
                                    .replaceAll("^-+|-+$", "");
                        }
                    }
                    if (targetSlug != null && !targetSlug.isBlank()) {
                        if (Boolean.TRUE.equals(isBl)) {
                            String target = "https://bldizi.com/" + targetSlug;
                            if (cookie != null && !cookie.isBlank()) {
                                try {
                                    String ticket = personRepository.createSsoTicket(cookie.trim(), "bldizi");
                                    if (ticket != null) {
                                        target = "https://bldizi.com/sso-login?ticket=" + ticket + "&redirect=/" + targetSlug;
                                    }
                                } catch (Exception ignored) {}
                            }
                            return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY).header(HttpHeaders.LOCATION, target).build();
                        }
                        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                                .header(HttpHeaders.LOCATION, "/" + targetSlug)
                                .build();
                    }
                }
            } catch (Exception ignored) {}

            // 2. Check Movie by UUID
            try {
                String movieSlug = jdbcTemplate.queryForObject("SELECT TOP 1 slug FROM Movie WHERE ID = ?", String.class, uid);
                if (movieSlug != null && !movieSlug.isBlank()) {
                    return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                            .header(HttpHeaders.LOCATION, "/" + movieSlug)
                            .build();
                }
            } catch (Exception ignored) {}

            // 3. Check Episode by UUID
            try {
                String epSlug = jdbcTemplate.queryForObject("SELECT TOP 1 slug FROM Episode WHERE ID = ?", String.class, uid);
                if (epSlug != null && !epSlug.isBlank()) {
                    return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                            .header(HttpHeaders.LOCATION, "/" + epSlug)
                            .build();
                }
            } catch (Exception ignored) {}

            // 4. Check Series by UUID
            try {
                String sSlug = jdbcTemplate.queryForObject("SELECT TOP 1 slug FROM Series WHERE ID = ?", String.class, uid);
                if (sSlug != null && !sSlug.isBlank()) {
                    return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                            .header(HttpHeaders.LOCATION, "/" + sSlug)
                            .build();
                }
            } catch (Exception ignored) {}
        }

        // If content is BL/GL, redirect to bldizi.com with SSO ticket
        if (seriesService.isBlSlug(slug) || movieService.isBlSlug(slug)) {
            String target = "https://bldizi.com/" + slug;
            if (cookie != null && !cookie.isBlank()) {
                try {
                    String ticket = personRepository.createSsoTicket(cookie.trim(), "bldizi");
                    if (ticket != null) {
                        target = "https://bldizi.com/sso-login?ticket=" + ticket + "&redirect=/" + slug;
                    }
                } catch (Exception ignored) {
                }
            }
            return ResponseEntity.status(302)
                    .header("Location", target)
                    .build();
        }

        // Check if content is Upcoming
        boolean isUpcoming = false;
        try {
            List<Map<String, Object>> upRows = jdbcTemplate.queryForList(
                    "SELECT TOP 1 isBl, ReferenceId FROM Upcoming WHERE slug = ? OR name = ? OR LOWER(REPLACE(REPLACE(name, ' ', '-'), '''', '')) = ?",
                    slug, slug, slug);
            if (!upRows.isEmpty()) {
                isUpcoming = true;
                Map<String, Object> uRow = upRows.get(0);
                Boolean isBl = (Boolean) uRow.get("isBl");
                String publishedSlug = resolvePublishedSlugFromUpcomingRef(uRow.get("ReferenceId"));
                if (publishedSlug != null && !publishedSlug.isBlank() && !publishedSlug.equalsIgnoreCase(slug)) {
                    if (Boolean.TRUE.equals(isBl)) {
                        String target = "https://bldizi.com/" + publishedSlug;
                        if (cookie != null && !cookie.isBlank()) {
                            try {
                                String ticket = personRepository.createSsoTicket(cookie.trim(), "bldizi");
                                if (ticket != null) {
                                    target = "https://bldizi.com/sso-login?ticket=" + ticket + "&redirect=/" + publishedSlug;
                                }
                            } catch (Exception ignored) {}
                        }
                        return ResponseEntity.status(302).header("Location", target).build();
                    }
                    return ResponseEntity.status(302).header("Location", "/" + publishedSlug).build();
                }

                if (Boolean.TRUE.equals(isBl)) {
                    String target = "https://bldizi.com/" + slug;
                    if (cookie != null && !cookie.isBlank()) {
                        try {
                            String ticket = personRepository.createSsoTicket(cookie.trim(), "bldizi");
                            if (ticket != null) {
                                target = "https://bldizi.com/sso-login?ticket=" + ticket + "&redirect=/" + slug;
                            }
                        } catch (Exception ignored) {
                        }
                    }
                    return ResponseEntity.status(302).header("Location", target).build();
                }
            }
        } catch (Exception ignored) {
        }

        // Validate slug existence in Series, Movies, Episodes, or Upcoming
        boolean isValid = seriesService.isValidSlug(slug) || movieService.isValidSlug(slug) || isUpcoming;
        if (!isValid) {
            String canonicalSlug = seoService.resolveCanonicalSlug(slug);
            if (canonicalSlug != null && !canonicalSlug.equalsIgnoreCase(slug)) {
                if (seriesService.isBlSlug(canonicalSlug) || movieService.isBlSlug(canonicalSlug)) {
                    return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                            .header(HttpHeaders.LOCATION, "https://bldizi.com/" + canonicalSlug)
                            .build();
                }
                return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                        .header(HttpHeaders.LOCATION, "/" + canonicalSlug)
                        .build();
            }

            Resource notFoundPage = new ClassPathResource("static/error/html/error.html");
            if (notFoundPage.exists()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                        .body(notFoundPage);
            }
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        try {
            // Check if this slug belongs to a Series (and not an Episode or Movie)
            Series seriesMatch = seriesRepository.findSeriesBySlug(slug);
            boolean isEpisode = seriesRepository.findEpisodeBySlug(slug) != null;
            boolean isMovie = movieRepository.findMovieBySlug(slug) != null;

            if (seriesMatch != null && !isEpisode && !isMovie) {
                String renderedSeriesHtml = seoService.buildSeriesPageHtml(slug);
                if (renderedSeriesHtml != null) {
                    return ResponseEntity.ok()
                            .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                            .body(renderedSeriesHtml);
                }
                ClassPathResource seriesPage = new ClassPathResource("static/series/html/series.html");
                if (seriesPage.exists()) {
                    return ResponseEntity.ok()
                            .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                            .body(seriesPage);
                }
            }

            String renderedHtml = seoService.buildWatchPageHtml(slug);
            if (renderedHtml != null) {
                return ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                        .body(renderedHtml);
            }

            ClassPathResource htmlPage = new ClassPathResource("static/watch/html/watch.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    private String resolvePublishedSlugFromUpcomingRef(Object refObj) {
        if (refObj == null) return null;
        try {
            UUID refId = UUID.fromString(refObj.toString());
            List<Map<String, Object>> m = jdbcTemplate.queryForList(
                    "SELECT TOP 1 slug FROM Movie WHERE ID = ? AND (IsHidden = 0 OR IsHidden IS NULL)", refId);
            if (!m.isEmpty() && m.get(0).get("slug") != null) return m.get(0).get("slug").toString();

            List<Map<String, Object>> s = jdbcTemplate.queryForList(
                    "SELECT TOP 1 slug FROM Series WHERE ID = ? AND (IsHidden = 0 OR IsHidden IS NULL)", refId);
            if (!s.isEmpty() && s.get(0).get("slug") != null) return s.get(0).get("slug").toString();

            List<Map<String, Object>> ep = jdbcTemplate.queryForList(
                    "SELECT TOP 1 s.slug AS seriesSlug, e.slug AS epSlug FROM Episode e LEFT JOIN Series s ON e.SeriesID = s.ID WHERE e.ID = ? AND (e.IsHidden = 0 OR e.IsHidden IS NULL)",
                    refId);
            if (!ep.isEmpty()) {
                Object ss = ep.get(0).get("seriesSlug");
                if (ss != null && !ss.toString().isBlank()) return ss.toString();
                Object es = ep.get(0).get("epSlug");
                if (es != null && !es.toString().isBlank()) return es.toString();
            }
        } catch (Exception ignored) {}
        return null;
    }

        @PostMapping("/register")
    @ResponseBody
    public ResponseEntity<?> registerUser(@RequestBody Person person, HttpServletResponse response) {
        try {
            if (!systemSettingRepository.isRegistrationEnabled()) {
                Map<String, Object> error = new HashMap<>();
                error.put("success", false);
                error.put("message", "Şu anda yeni üye alımı kapalıdır.");
                return ResponseEntity.badRequest().body(error);
            }

            // 1. Mandatory Fields Validation
            if (person.getName() == null || person.getName().trim().isEmpty() ||
                    person.getSurname() == null || person.getSurname().trim().isEmpty() ||
                    person.getNickname() == null || person.getNickname().trim().isEmpty() ||
                    person.getEmail() == null || person.getEmail().trim().isEmpty() ||
                    person.getPassword() == null || person.getPassword().trim().isEmpty()) {

                Map<String, Object> error = new HashMap<>();
                error.put("success", false);
                error.put("message", "Lütfen tüm zorunlu alanları doldurunuz.");
                return ResponseEntity.badRequest().body(error);
            }

            // 1.2 Password Length Validation
            if (person.getPassword().length() < 6) {
                Map<String, Object> error = new HashMap<>();
                error.put("success", false);
                error.put("message", "Şifre en az 6 karakter olmalıdır.");
                return ResponseEntity.badRequest().body(error);
            }

            // 1.3 Email Format Validation
            if (!person.getEmail().matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
                Map<String, Object> error = new HashMap<>();
                error.put("success", false);
                error.put("message", "Geçersiz e-posta formatı!");
                return ResponseEntity.badRequest().body(error);
            }

            // 1.5 Username Validation (Regex: Letters, Numbers, Underscore, Dot)
            if (!person.getNickname().matches("^[a-zA-Z0-9_.]+$")) {
                Map<String, Object> error = new HashMap<>();
                error.put("success", false);
                error.put("message", "Kullanıcı adı sadece harf, rakam, alt çizgi (_) ve nokta (.) içerebilir.");
                return ResponseEntity.badRequest().body(error);
            }

            // 2. Duplicate Check (Nickname & Email)
            Optional<Person> existingUser = personRepository.findByNicknameOrEmail(person.getNickname());
            if (existingUser.isPresent()) {
                Map<String, Object> error = new HashMap<>();
                error.put("success", false);
                error.put("message", existingUser.get().isDeleted()
                        ? "Bu kullanıcı adı silinme sürecindeki veya silinmiş bir hesaba aittir. Hesap sizinse 3 gün içinde giriş yaparak kurtarabilirsiniz."
                        : "Bu kullanıcı adı zaten kullanımda.");
                return ResponseEntity.badRequest().body(error);
            }

            existingUser = personRepository.findByNicknameOrEmail(person.getEmail());
            if (existingUser.isPresent()) {
                Map<String, Object> error = new HashMap<>();
                error.put("success", false);
                error.put("message", existingUser.get().isDeleted()
                        ? "Bu e-posta adresi silinme sürecindeki veya silinmiş bir hesaba aittir. Hesap sizinse 3 gün içinde giriş yaparak kurtarabilirsiniz."
                        : "Bu e-posta adresi zaten kullanımda.");
                return ResponseEntity.badRequest().body(error);
            }

            // 3. Proceed to Register
            Map<String, Object> result = personRepository.registerUser(person);

            Object successObj = result.get("success");
            boolean isSuccess = Boolean.TRUE.equals(successObj) ||
                    (successObj instanceof Number && ((Number) successObj).intValue() == 1) ||
                    "true".equalsIgnoreCase(String.valueOf(successObj));

            if (isSuccess) {
                Object cookieObj = result.get("cookie");
                if (cookieObj != null) {
                    Cookie authCookie = new Cookie("wdiAuth", cookieObj.toString());
                    authCookie.setHttpOnly(true);
                    authCookie.setPath("/");
                    authCookie.setMaxAge(7 * 24 * 60 * 60);
                    authCookie.setSecure(true);
                    response.addCookie(authCookie);

                    ResponseCookie springCookie = ResponseCookie.from("wdiAuth", cookieObj.toString())
                            .httpOnly(true)
                            .path("/")
                            .maxAge(7 * 24 * 60 * 60)
                            .secure(true)
                            .sameSite("Lax")
                            .build();
                    response.addHeader(HttpHeaders.SET_COOKIE, springCookie.toString());
                    if (accountLinkService != null) {
                        accountLinkService.recordAuthEvent(request, response, result.get("userId"),
                                cookieObj.toString(), "whodatidols", "REGISTER");
                    }
                }
                return ResponseEntity.ok(result);
            } else {
                return ResponseEntity.badRequest().body(result);
            }
        } catch (Exception e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", e.getMessage());
            errorResponse.put("message", e.getMessage());
            errorResponse.put("success", false);
            return ResponseEntity.badRequest().body(errorResponse);
        }
    }

    @PostMapping("/forgot-password")
    @ResponseBody
    public ResponseEntity<?> forgotPassword(@RequestBody Map<String, String> request) {
        try {
            String usernameOrEmail = request.get("usernameOrEmail");
            if (usernameOrEmail == null || usernameOrEmail.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", "Kullanıcı adı veya e-posta adresi gerekli"));
            }

            Map<String, Object> result = personRepository.generateResetCode(usernameOrEmail);
            boolean isSuccess = (boolean) result.get("Result");

            if (isSuccess) {
                return ResponseEntity.ok(Map.of(
                        "success", true,
                        "message", "Doğrulama kodu e-posta adresinize gönderildi"));
            } else {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", result.get("Message")));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage()));
        }
    }

    @PostMapping("/verify-code")
    @ResponseBody
    public ResponseEntity<?> verifyCode(@RequestBody Map<String, String> request) {
        try {
            String usernameOrEmail = request.get("usernameOrEmail");
            String code = request.get("code");

            Map<String, Object> result = personRepository.verifyResetCode(usernameOrEmail, code);
            boolean isSuccess = (boolean) result.get("Result");

            return ResponseEntity.ok(Map.of(
                    "success", isSuccess,
                    "message", result.get("Message")));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage()));
        }
    }

    @PostMapping("/reset-password")
    @ResponseBody
    public ResponseEntity<?> resetPassword(@RequestBody Map<String, String> request) {
        try {
            String usernameOrEmail = request.get("usernameOrEmail");
            String code = request.get("code");
            String newPassword = request.get("newPassword");

            if (newPassword == null || newPassword.length() < 6) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "Şifre çok kısa! En az 6 karakter gereklidir.");
                return ResponseEntity.badRequest().body(response);
            }

            Map<String, Object> result = personRepository.resetPassword(usernameOrEmail, code, newPassword);
            boolean isSuccess = (boolean) result.get("Result");

            return ResponseEntity.ok(Map.of(
                    "success", isSuccess,
                    "message", result.get("Message")));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage()));
        }
    }

    @PostMapping("/login")
    @ResponseBody
    public ResponseEntity<?> loginUser(@RequestBody Map<String, String> loginRequest, HttpServletResponse response) {
        String clientIp = getClientIp();
        if (loginAttemptService.isBlocked(clientIp)) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message",
                    "Çok fazla hatalı giriş denemesi yaptınız. Lütfen 5 dakika sonra tekrar deneyiniz.");
            return ResponseEntity.status(429).body(errorResponse);
        }

        try {
            String usernameOrEmail = loginRequest.get("usernameOrEmail");
            if (usernameOrEmail == null) {
                usernameOrEmail = loginRequest.get("email");
            }
            String password = loginRequest.get("password");

            Map<String, Object> result = personRepository.loginUser(usernameOrEmail, password);

            Object successObj = result.get("success");
            boolean isSuccess = false;
            if (successObj instanceof Boolean) {
                isSuccess = (Boolean) successObj;
            } else if (successObj instanceof Number) {
                isSuccess = ((Number) successObj).intValue() == 1;
            }

            if (isSuccess) {
                loginAttemptService.loginSucceeded(clientIp);
                Object cookieObj = result.get("cookie");
                if (cookieObj != null) {
                    Cookie authCookie = new Cookie("wdiAuth", cookieObj.toString());
                    authCookie.setHttpOnly(true);
                    authCookie.setPath("/");
                    authCookie.setMaxAge(7 * 24 * 60 * 60);
                    authCookie.setSecure(true);
                    response.addCookie(authCookie);
                    if (accountLinkService != null) {
                        accountLinkService.recordAuthEvent(request, response, result.get("userId"),
                                cookieObj.toString(), "whodatidols", "LOGIN");
                    }
                }
                return ResponseEntity.ok(result);
            } else if (Boolean.TRUE.equals(result.get("recoveryRequired"))) {
                loginAttemptService.loginSucceeded(clientIp);
                return ResponseEntity.ok(result);
            } else if (Boolean.TRUE.equals(result.get("accountDeleted"))) {
                loginAttemptService.loginSucceeded(clientIp);
                return ResponseEntity.status(403).body(result);
            } else {
                loginAttemptService.loginFailed(clientIp);
                if (loginAttemptService.isBlocked(clientIp)) {
                    Map<String, Object> errorResponse = new HashMap<>();
                    errorResponse.put("success", false);
                    errorResponse.put("message",
                            "Çok fazla hatalı giriş denemesi yaptınız. Lütfen 5 dakika sonra tekrar deneyiniz.");
                    return ResponseEntity.status(429).body(errorResponse);
                }
                return ResponseEntity.status(401).body(result);
            }
        } catch (Exception e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        }
    }

    @PostMapping("/api/user/delete-account")
    @ResponseBody
    public ResponseEntity<?> deleteOwnAccount(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody(required = false) Map<String, String> request,
            HttpServletResponse response) {
        if (cookie == null || cookie.isBlank()) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Oturum açmanız gerekiyor."));
        }

        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Oturum geçersiz veya süresi dolmuş."));
        }

        String password = request != null ? request.get("password") : null;
        String reason = request != null ? request.get("reason") : null;
        if (password == null || password.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Hesabınızı silmek için mevcut şifrenizi girmelisiniz."));
        }

        Optional<Person> personOpt = personRepository.findById(userId);
        if (personOpt.isEmpty() || personOpt.get().isDeleted()) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "Kullanıcı bulunamadı."));
        }

        Person person = personOpt.get();
        if (person.getPassword() == null || !person.getPassword().equals(password)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "Girdiğiniz şifre hatalı."));
        }

        try {
            Map<String, Object> result = personRepository.softDeleteAccount(
                    userId,
                    "SELF",
                    reason,
                    PersonRepository.DEFAULT_RECOVERY_GRACE_DAYS);

            if (!Boolean.TRUE.equals(result.get("success"))) {
                return ResponseEntity.badRequest().body(result);
            }

            ResponseCookie clearCookie = ResponseCookie.from("wdiAuth", "")
                    .httpOnly(true)
                    .path("/")
                    .maxAge(0)
                    .secure(true)
                    .sameSite("Lax")
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, clearCookie.toString());

            Cookie legacyCookie = new Cookie("wdiAuth", "");
            legacyCookie.setHttpOnly(true);
            legacyCookie.setPath("/");
            legacyCookie.setMaxAge(0);
            legacyCookie.setSecure(true);
            response.addCookie(legacyCookie);

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Hesap silinirken bir hata oluştu: " + e.getMessage()));
        }
    }

    @PostMapping("/api/user/recover-account")
    @ResponseBody
    public ResponseEntity<?> recoverAccount(
            @RequestBody(required = false) Map<String, String> request,
            HttpServletResponse response) {
        String clientIp = getClientIp();
        if (loginAttemptService.isBlocked(clientIp)) {
            return ResponseEntity.status(429).body(Map.of(
                    "success", false,
                    "message", "Çok fazla hatalı deneme yaptınız. Lütfen 5 dakika sonra tekrar deneyiniz."));
        }

        String recoveryToken = request != null ? request.get("recoveryToken") : null;
        if (recoveryToken == null || recoveryToken.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Kurtarma anahtarı gerekli."));
        }

        try {
            Map<String, Object> result = personRepository.recoverAccountByToken(recoveryToken, "whodatidols");
            if (Boolean.TRUE.equals(result.get("success"))) {
                loginAttemptService.loginSucceeded(clientIp);
                Object cookieObj = result.get("cookie");
                if (cookieObj != null) {
                    Cookie authCookie = new Cookie("wdiAuth", cookieObj.toString());
                    authCookie.setHttpOnly(true);
                    authCookie.setPath("/");
                    authCookie.setMaxAge(7 * 24 * 60 * 60);
                    authCookie.setSecure(true);
                    response.addCookie(authCookie);

                    ResponseCookie springCookie = ResponseCookie.from("wdiAuth", cookieObj.toString())
                            .httpOnly(true)
                            .path("/")
                            .maxAge(7 * 24 * 60 * 60)
                            .secure(true)
                            .sameSite("Lax")
                            .build();
                    response.addHeader(HttpHeaders.SET_COOKIE, springCookie.toString());
                    if (accountLinkService != null) {
                        accountLinkService.recordAuthEvent(this.request, response, result.get("userId"),
                                cookieObj.toString(), "whodatidols", "RECOVERY");
                    }
                }
                return ResponseEntity.ok(result);
            }

            if (Boolean.TRUE.equals(result.get("isBanned"))) {
                return ResponseEntity.status(403).body(result);
            }

            loginAttemptService.loginFailed(clientIp);
            return ResponseEntity.status(400).body(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Hesap kurtarılırken bir hata oluştu: " + e.getMessage()));
        }
    }

    @PostMapping(value = {"/api/user/logout", "/logout"})
    @ResponseBody
    public ResponseEntity<?> logoutUser(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            HttpServletResponse response) {
        if (cookie != null && !cookie.isBlank()) {
            personRepository.logoutUser(cookie);
        }

        ResponseCookie clearCookie = ResponseCookie.from("wdiAuth", "")
                .httpOnly(true)
                .path("/")
                .maxAge(0)
                .secure(true)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, clearCookie.toString());

        Cookie legacyCookie = new Cookie("wdiAuth", "");
        legacyCookie.setHttpOnly(true);
        legacyCookie.setPath("/");
        legacyCookie.setMaxAge(0);
        legacyCookie.setSecure(true);
        response.addCookie(legacyCookie);

        return ResponseEntity.ok(Map.of("success", true, "message", "Çıkış başarılı"));
    }

    @GetMapping(value = {"/api/user/logout", "/logout"})
    public String logoutUserGet(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            HttpServletResponse response) {
        logoutUser(cookie, response);
        return "redirect:/";
    }

    private String getClientIp() {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0];
    }

    @GetMapping("/login-admin")
    public ResponseEntity<Resource> getAdminLoginPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/panel/html/login-admin.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/settings")
    public ResponseEntity<Resource> getSettingsPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/settings/html/settings.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/history")
    public ResponseEntity<Resource> getHistoryPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/history/html/history.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/api/user/profile")
    @ResponseBody
    public ResponseEntity<?> getUserProfile(@CookieValue(name = "wdiAuth", required = false) String cookie) {
        if (cookie == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Unauthorized"));
        }

        try {
            Map<String, Object> result = personRepository.getUserInfoByCookie(cookie);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/user/update-password")
    @ResponseBody
    public ResponseEntity<?> updatePassword(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody Map<String, String> request) {
        if (cookie == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Unauthorized"));
        }

        String newPassword = request.get("newPassword");
        if (newPassword == null || newPassword.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Password is required"));
        }

        try {
            Map<String, Object> result = personRepository.updatePasswordByCookie(cookie, newPassword);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/user/update-profile")
    @ResponseBody
    public ResponseEntity<?> updateProfile(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody Map<String, String> request) {
        if (cookie == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Unauthorized"));
        }

        try {
            String newNickname = request.get("nickname");
            String newName = request.get("name");
            String newSurname = request.get("surname");
            String newEmail = request.get("email");

            // 1. Mandatory Fields Validation
            if (newNickname == null || newNickname.trim().isEmpty() ||
                    newName == null || newName.trim().isEmpty() ||
                    newSurname == null || newSurname.trim().isEmpty() ||
                    newEmail == null || newEmail.trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("success", false, "message", "Lütfen tüm zorunlu alanları doldurunuz."));
            }

            newNickname = newNickname.trim();
            newName = newName.trim();
            newSurname = newSurname.trim();
            newEmail = newEmail.trim();

            // 1.5 Username Validation
            if (!newNickname.matches("^[a-zA-Z0-9_.]+$")) {
                return ResponseEntity.badRequest()
                        .body(Map.of("success", false, "message",
                                "Kullanıcı adı sadece harf, rakam, alt çizgi (_) ve nokta (.) içerebilir."));
            }

            // 2. Fetch current user info to check for changes
            Map<String, Object> currentInfo = personRepository.getUserInfoByCookie(cookie);
            String currentNickname = (String) currentInfo.get("nickname");
            String currentEmail = (String) currentInfo.get("email");

            // 3. Duplicate Checks (only if changed)
            if (currentNickname != null && !newNickname.equalsIgnoreCase(currentNickname)) {
                Optional<Person> existing = personRepository.findByNicknameOrEmail(newNickname);
                if (existing.isPresent()) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("success", false, "message", "Bu kullanıcı adı zaten kullanımda."));
                }
            }

            if (currentEmail != null && !newEmail.equalsIgnoreCase(currentEmail)) {
                Optional<Person> existing = personRepository.findByNicknameOrEmail(newEmail);
                if (existing.isPresent()) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("success", false, "message", "Bu e-posta adresi zaten kullanımda."));
                }
            }

            Map<String, Object> result = personRepository.updateProfileByCookie(
                    cookie, newNickname, newName, newSurname, newEmail);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/user/request-verification")
    @ResponseBody
    public ResponseEntity<?> requestVerification(@CookieValue(name = "wdiAuth", required = false) String cookie) {
        if (cookie == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Unauthorized"));
        }
        try {
            Map<String, Object> userInfo = personRepository.getUserInfoByCookie(cookie);
            String email = (String) userInfo.get("email");

            if (email == null || email.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("success", false, "message", "E-posta adresi bulunamadı."));
            }

            Map<String, Object> result = personRepository
                    .generateEmailVerificationCode((String) userInfo.get("nickname"));
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/user/verify-email")
    @ResponseBody
    public ResponseEntity<?> verifyEmail(@CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody Map<String, String> request) {
        if (cookie == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Unauthorized"));
        }
        try {
            String code = request.get("code");
            if (code == null || code.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Kod gerekli."));
            }

            Map<String, Object> userInfo = personRepository.getUserInfoByCookie(cookie);
            String nickname = (String) userInfo.get("nickname");

            Map<String, Object> result = personRepository.verifyEmailCode(nickname, code.trim());
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/user/upload-profile-photo")
    @ResponseBody
    public ResponseEntity<?> uploadProfilePhoto(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file) {

        if (cookie == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Oturum süresi dolmuş."));
        }

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Dosya seçilmedi."));
        }

        try {
            Map<String, Object> userInfo = personRepository.getUserInfoByCookie(cookie);
            if (userInfo == null || !userInfo.containsKey("ID")) {
                return ResponseEntity.status(401).body(Map.of("success", false, "message", "Kullanıcı bulunamadı."));
            }

            String userId = userInfo.get("ID").toString();
            BufferedImage originalImage = ImageIO.read(file.getInputStream());

            if (originalImage == null) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Geçersiz resim formatı."));
            }

            int width = originalImage.getWidth();
            int height = originalImage.getHeight();

            if (width < 300 || height < 300) {
                return ResponseEntity.badRequest()
                        .body(Map.of("success", false, "message", "Resim boyutu en az 300x300 olmalıdır."));
            }

            BufferedImage finalImage = originalImage;
            if (width > 500 || height > 500) {
                int newWidth = 500;
                int newHeight = 500;
                Image resultingImage = originalImage.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH);
                finalImage = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
                Graphics2D g2d = finalImage.createGraphics();
                g2d.drawImage(resultingImage, 0, 0, null);
                g2d.dispose();
            }

            Path uploadDir = Paths.get(profileImagesPath).toAbsolutePath().normalize();
            Files.createDirectories(uploadDir);

            Path targetLocation = uploadDir.resolve(userId + ".jpg");
            ImageIO.write(finalImage, "jpg", targetLocation.toFile());

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Profil fotoğrafı güncellendi.",
                    "imageUrl", "/media/profile/" + userId + "?t=" + System.currentTimeMillis()));

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(Map.of("success", false, "message", "Yükleme sırasında bir hata oluştu: " + e.getMessage()));
        }
    }

    @DeleteMapping("/api/user/remove-profile-photo")
    @ResponseBody
    public ResponseEntity<?> removeProfilePhoto(@CookieValue(name = "wdiAuth", required = false) String cookie) {
        if (cookie == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Unauthorized"));
        }

        try {
            Map<String, Object> userInfo = personRepository.getUserInfoByCookie(cookie);
            String userId = userInfo.get("ID").toString();

            Path uploadDir = Paths.get(profileImagesPath).toAbsolutePath().normalize();
            Path targetLocation = uploadDir.resolve(userId + ".jpg");

            if (Files.exists(targetLocation)) {
                Files.delete(targetLocation);
            }

            return ResponseEntity.ok(Map.of("success", true, "message", "Fotoğraf kaldırıldı."));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(Map.of("success", false, "message", "Silme sırasında bir hata oluştu: " + e.getMessage()));
        }
    }

    @GetMapping("/favorites")
    public ResponseEntity<Resource> getFavoritesPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/favorites/html/favorites.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/bl-dizileri")
    public ResponseEntity<Void> redirectToBlDizi(@CookieValue(name = "wdiAuth", required = false) String cookie) {
        String target = "https://bldizi.com";
        if (cookie != null && !cookie.isBlank()) {
            try {
                String ticket = personRepository.createSsoTicket(cookie.trim(), "bldizi");
                if (ticket != null) {
                    target = "https://bldizi.com/sso-login?ticket=" + ticket + "&redirect=/";
                }
            } catch (Exception ignored) {
            }
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(target))
                .build();
    }

    @GetMapping("/coming-soon")
    public ResponseEntity<Resource> getComingSoonPage() {
        try {
            Resource htmlPage = new ClassPathResource("static/coming-soon/html/coming-soon.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping({ "/programlar", "/diziler", "/filmler" })
    public ResponseEntity<String> getCategoryPage(
            jakarta.servlet.http.HttpServletRequest request,
            @RequestParam(value = "categoryId", required = false) Integer categoryId,
            @RequestParam(value = "country", required = false) String country,
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "sort", required = false) String sort,
            @RequestParam(value = "page", required = false) Integer page) {
        try {
            String renderedHtml = seoService.buildCategoryPageHtml(
                    request.getRequestURI(), categoryId, country, year, sort, page);
            if (renderedHtml != null) {
                return ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                        .body(renderedHtml);
            }
            Resource notFoundPage = new ClassPathResource("static/error/html/error.html");
            if (notFoundPage.exists()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                        .body(new String(notFoundPage.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            }
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

}
