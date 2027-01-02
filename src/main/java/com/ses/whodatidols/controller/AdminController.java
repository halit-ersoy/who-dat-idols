package com.ses.whodatidols.controller;

import java.lang.management.ThreadMXBean;
import java.lang.management.GarbageCollectorMXBean;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;


import com.ses.whodatidols.model.Movie;


import com.ses.whodatidols.model.Series;


import com.ses.whodatidols.model.Episode;


import com.ses.whodatidols.model.Person;


import com.ses.whodatidols.model.VideoSource;


import com.ses.whodatidols.model.SecurityViolation;


import com.ses.whodatidols.model.BannedIp;


import com.ses.whodatidols.model.Ad;


import com.ses.whodatidols.repository.PersonRepository;


import com.ses.whodatidols.repository.SeriesRepository;


import com.ses.whodatidols.repository.VideoSourceRepository;


import com.ses.whodatidols.repository.CommentRepository;


import com.ses.whodatidols.repository.FeedbackRepository;


import com.ses.whodatidols.repository.SecurityViolationRepository;


import com.ses.whodatidols.repository.BannedIpRepository;


import com.ses.whodatidols.viewmodel.CommentViewModel;

import com.ses.whodatidols.model.ContentRequest;

import com.ses.whodatidols.repository.ContentRequestRepository;


import com.ses.whodatidols.service.CastSyncService;

import com.ses.whodatidols.service.MovieService;


import com.ses.whodatidols.service.SeriesService;


import com.ses.whodatidols.service.TvMazeService;

import com.ses.whodatidols.model.StreamLive;

import com.ses.whodatidols.service.StreamLiveService;

import com.ses.whodatidols.viewmodel.CreateStreamLiveRequest;


import com.ses.whodatidols.service.TranslationService;


import com.ses.whodatidols.service.TrafficStatsService;


import com.ses.whodatidols.service.AdService;
import com.ses.whodatidols.util.ImageUtils;


import org.springframework.beans.factory.annotation.Autowired;


import org.springframework.core.io.ClassPathResource;


import org.springframework.core.io.Resource;


import org.springframework.cache.annotation.CacheEvict;


import org.springframework.cache.annotation.Caching;


import org.springframework.http.HttpHeaders;


import org.springframework.http.HttpStatus;


import org.springframework.http.MediaType;


import org.springframework.http.ResponseEntity;


import org.springframework.web.bind.annotation.*;


import org.springframework.web.multipart.MultipartFile;


import org.springframework.jdbc.core.JdbcTemplate;


import org.springframework.beans.factory.annotation.Value;


import org.springframework.security.core.Authentication;


import org.springframework.security.core.GrantedAuthority;


import org.springframework.cache.CacheManager;


import java.io.IOException;


import java.nio.file.*;


import java.util.HashMap;


import java.util.List;


import java.util.Map;


import java.util.UUID;


import java.util.stream.Collectors;


import java.lang.management.ManagementFactory;


import com.sun.management.OperatingSystemMXBean;


@RestController


@RequestMapping("/admin")


@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})


public class AdminController {


    private final MovieService movieService;


    private final SeriesService seriesService;


    private final TvMazeService tvMazeService;


    private final JdbcTemplate jdbcTemplate;


    private final VideoSourceRepository videoSourceRepository;


    private final PersonRepository personRepository;


    private final CommentRepository commentRepository;


    private final com.ses.whodatidols.repository.HeroRepository heroRepository;


    private final TranslationService translationService;


    private final FeedbackRepository feedbackRepository;


    private final SecurityViolationRepository securityViolationRepository;


    private final BannedIpRepository bannedIpRepository;


    private final com.ses.whodatidols.repository.MessageRepository messageRepository;


    private final com.ses.whodatidols.repository.SystemSettingRepository systemSettingRepository;


    private final CacheManager cacheManager;


    private final SeriesRepository seriesRepository;


    private final TrafficStatsService trafficStatsService;


    private final com.ses.whodatidols.util.FFmpegUtils ffmpegUtils;


    private final AdService adService;

    private final CastSyncService castSyncService;

    private final ContentRequestRepository contentRequestRepository;

    private final StreamLiveService streamLiveService;

    @Autowired(required = false)

    private com.ses.whodatidols.service.WebPushOutboxService webPushOutboxService;

    @Autowired(required = false)
    private com.ses.whodatidols.service.CommentModerationService commentModerationService;

    @Autowired(required = false)
    private com.ses.whodatidols.service.BadgeService badgeService;

    @Autowired(required = false)
    private com.ses.whodatidols.service.CommentReplyNotificationService commentReplyNotificationService;


    @Autowired

    private com.ses.whodatidols.service.ChunkUploadService chunkUploadService;
    @SuppressWarnings("unused")

    @Value("${media.source.trailers.path}")


    private String trailersPath;
    @Value("${media.source.trailers.path}")


    private String heroVideosPath;
    @Value("${media.source.upcoming.path}")


    private String upcomingPath;
    @Value("${media.source.movies.path}")


    private String moviesPath;
    @Value("${media.source.soap_operas.path}")


    private String soapOperasPath;


    @Autowired


    public AdminController(MovieService movieService, SeriesService seriesService,


                           TvMazeService tvMazeService, JdbcTemplate jdbcTemplate,


                           VideoSourceRepository videoSourceRepository, PersonRepository personRepository,


                           CommentRepository commentRepository, com.ses.whodatidols.repository.HeroRepository heroRepository,


                           TranslationService translationService, FeedbackRepository feedbackRepository,


                           SecurityViolationRepository securityViolationRepository, BannedIpRepository bannedIpRepository,


                           com.ses.whodatidols.repository.MessageRepository messageRepository,


                           com.ses.whodatidols.repository.SystemSettingRepository systemSettingRepository,


                           CacheManager cacheManager, SeriesRepository seriesRepository, TrafficStatsService trafficStatsService,


                           com.ses.whodatidols.util.FFmpegUtils ffmpegUtils, AdService adService, CastSyncService castSyncService, ContentRequestRepository contentRequestRepository, StreamLiveService streamLiveService) {


        this.movieService = movieService;


        this.seriesService = seriesService;


        this.tvMazeService = tvMazeService;


        this.jdbcTemplate = jdbcTemplate;


        this.videoSourceRepository = videoSourceRepository;


        this.personRepository = personRepository;


        this.commentRepository = commentRepository;


        this.heroRepository = heroRepository;


        this.translationService = translationService;


        this.feedbackRepository = feedbackRepository;


        this.securityViolationRepository = securityViolationRepository;


        this.bannedIpRepository = bannedIpRepository;


        this.messageRepository = messageRepository;


        this.systemSettingRepository = systemSettingRepository;


        this.cacheManager = cacheManager;


        this.seriesRepository = seriesRepository;


        this.trafficStatsService = trafficStatsService;


        this.ffmpegUtils = ffmpegUtils;


        this.adService = adService;

        this.castSyncService = castSyncService;

        this.contentRequestRepository = contentRequestRepository;

        this.streamLiveService = streamLiveService;

    }

    private MultipartFile resolveFileKey(MultipartFile file, String fileKey) {

        if ((file == null || file.isEmpty()) && fileKey != null && !fileKey.isBlank()) {

            java.io.File merged = chunkUploadService.getMergedFile(fileKey);

            if (merged != null && merged.exists()) {

                return new com.ses.whodatidols.util.FileSystemMultipartFile(merged);

            }

        }

        return file;

    }

    @PostMapping(value = "/upload/chunk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)

    @ResponseBody

    public ResponseEntity<?> uploadChunk(

            @RequestParam("uploadId") String uploadId,

            @RequestParam("chunkIndex") int chunkIndex,

            @RequestParam("totalChunks") int totalChunks,

            @RequestParam("fileName") String fileName,

            @RequestParam("chunk") MultipartFile chunk) {

        try {

            java.util.Map<String, Object> result = chunkUploadService.saveChunk(uploadId, chunkIndex, totalChunks, fileName, chunk);

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            return ResponseEntity.status(500).body(java.util.Map.of("success", false, "error", e.getMessage()));

        }

    }

    @GetMapping("/panel")


    public ResponseEntity<Resource> getAdminPanel() {


        try {


            Resource htmlPage = new ClassPathResource("static/panel/html/panel.html");


            if (!htmlPage.exists()) {


                return ResponseEntity.notFound().build();


            }


            return ResponseEntity.ok()


                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)


                    .body(htmlPage);


        } catch (Exception e) {


            e.printStackTrace();


            return ResponseEntity.status(500).build();


        }


    }


    @GetMapping({"", "/"})


    public ResponseEntity<Void> redirectToPanel() {


        return ResponseEntity.status(HttpStatus.FOUND)


                .header(HttpHeaders.LOCATION, "/admin/panel")


                .build();


    }


    @GetMapping("/movies")


    public ResponseEntity<List<Movie>> getMovies() {


        return ResponseEntity.ok(movieService.getAllMoviesForAdmin());


    }


    @GetMapping("/series")


    public ResponseEntity<List<Series>> getSeriesList() {


        return ResponseEntity.ok(seriesService.getAllSeriesForAdmin());


    }


    @GetMapping("/system-stats")


    public ResponseEntity<Map<String, Object>> getSystemStats() {


        Map<String, Object> stats = new HashMap<>();


        try {


            OperatingSystemMXBean osBean = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class);


            double cpuLoad = osBean.getCpuLoad();


            if (cpuLoad < 0)


                cpuLoad = 0;


            stats.put("cpu", Math.round(cpuLoad * 100.0 * 100.0) / 100.0);


            long physicalTotalMem = osBean.getTotalMemorySize();


            long physicalFreeMem = osBean.getFreeMemorySize();


            long physicalUsedMem = physicalTotalMem - physicalFreeMem;


            stats.put("ramTotal", physicalTotalMem);


            stats.put("ramUsed", physicalUsedMem);


            stats.put("ramPercent", Math.round(((double) physicalUsedMem / physicalTotalMem) * 100.0 * 100.0) / 100.0);


            stats.put("cpuCores", Runtime.getRuntime().availableProcessors());


            stats.put("bandwidthMbps", trafficStatsService.getCurrentMbps());


            return ResponseEntity.ok(stats);


        } catch (Exception e) {


            stats.put("error", e.getMessage() != null ? e.getMessage() : "Unknown error");


            return ResponseEntity.status(500).body(stats);


        }


    }


    
    @GetMapping("/performance-metrics")
    public ResponseEntity<Map<String, Object>> getPerformanceMetrics() {
        Map<String, Object> data = new HashMap<>();
        try {
            // 1. CPU & System
            OperatingSystemMXBean osBean = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class);
            double cpuSystem = osBean.getCpuLoad();
            if (cpuSystem < 0) cpuSystem = 0;
            double cpuProcess = osBean.getProcessCpuLoad();
            if (cpuProcess < 0) cpuProcess = 0;

            Map<String, Object> cpuMap = new HashMap<>();
            cpuMap.put("systemPercent", Math.round(cpuSystem * 10000.0) / 100.0);
            cpuMap.put("processPercent", Math.round(cpuProcess * 10000.0) / 100.0);
            cpuMap.put("cores", Runtime.getRuntime().availableProcessors());
            cpuMap.put("arch", osBean.getArch());
            cpuMap.put("osName", System.getProperty("os.name"));
            data.put("cpu", cpuMap);

            // 2. Physical RAM
            long physicalTotal = osBean.getTotalMemorySize();
            long physicalFree = osBean.getFreeMemorySize();
            long physicalUsed = physicalTotal - physicalFree;
            Map<String, Object> ramMap = new HashMap<>();
            ramMap.put("totalBytes", physicalTotal);
            ramMap.put("usedBytes", physicalUsed);
            ramMap.put("freeBytes", physicalFree);
            ramMap.put("totalMb", Math.round(physicalTotal / (1024.0 * 1024.0)));
            ramMap.put("usedMb", Math.round(physicalUsed / (1024.0 * 1024.0)));
            ramMap.put("percent", Math.round(((double) physicalUsed / physicalTotal) * 10000.0) / 100.0);
            data.put("ram", ramMap);

            // 3. JVM Heap Memory
            Runtime runtime = Runtime.getRuntime();
            long heapMax = runtime.maxMemory();
            long heapTotal = runtime.totalMemory();
            long heapFree = runtime.freeMemory();
            long heapUsed = heapTotal - heapFree;
            Map<String, Object> jvmMap = new HashMap<>();
            jvmMap.put("heapMaxMb", Math.round(heapMax / (1024.0 * 1024.0)));
            jvmMap.put("heapTotalMb", Math.round(heapTotal / (1024.0 * 1024.0)));
            jvmMap.put("heapUsedMb", Math.round(heapUsed / (1024.0 * 1024.0)));
            jvmMap.put("heapFreeMb", Math.round(heapFree / (1024.0 * 1024.0)));
            jvmMap.put("heapPercent", Math.round(((double) heapUsed / heapMax) * 10000.0) / 100.0);
            data.put("jvm", jvmMap);

            // 4. Threads
            ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
            Map<String, Object> threadMap = new HashMap<>();
            threadMap.put("liveCount", threadBean.getThreadCount());
            threadMap.put("peakCount", threadBean.getPeakThreadCount());
            threadMap.put("daemonCount", threadBean.getDaemonThreadCount());
            threadMap.put("totalStarted", threadBean.getTotalStartedThreadCount());
            threadMap.put("virtualThreadsActive", true);
            data.put("threads", threadMap);

            // 5. HikariCP Database Connection Pool
            Map<String, Object> dbPoolMap = new HashMap<>();
            javax.sql.DataSource ds = jdbcTemplate.getDataSource();
            if (ds instanceof HikariDataSource hikariDs) {
                HikariPoolMXBean poolMx = hikariDs.getHikariPoolMXBean();
                int active = poolMx != null ? poolMx.getActiveConnections() : 0;
                int idle = poolMx != null ? poolMx.getIdleConnections() : 0;
                int total = poolMx != null ? poolMx.getTotalConnections() : 0;
                int awaiting = poolMx != null ? poolMx.getThreadsAwaitingConnection() : 0;
                int maxPool = hikariDs.getMaximumPoolSize();

                dbPoolMap.put("poolName", hikariDs.getPoolName());
                dbPoolMap.put("active", active);
                dbPoolMap.put("idle", idle);
                dbPoolMap.put("total", total);
                dbPoolMap.put("awaiting", awaiting);
                dbPoolMap.put("maxPoolSize", maxPool);
                dbPoolMap.put("minIdle", hikariDs.getMinimumIdle());
                dbPoolMap.put("isHealthy", awaiting == 0);
                dbPoolMap.put("usagePercent", maxPool > 0 ? Math.round(((double) active / maxPool) * 10000.0) / 100.0 : 0);
            } else {
                dbPoolMap.put("poolName", "StandardDataSource");
                dbPoolMap.put("active", 1);
                dbPoolMap.put("idle", 1);
                dbPoolMap.put("total", 2);
                dbPoolMap.put("awaiting", 0);
                dbPoolMap.put("maxPoolSize", 30);
                dbPoolMap.put("minIdle", 10);
                dbPoolMap.put("isHealthy", true);
                dbPoolMap.put("usagePercent", 3.33);
            }
            data.put("dbPool", dbPoolMap);

            // 6. Garbage Collection
            long totalGcCount = 0;
            long totalGcTime = 0;
            for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
                long count = gc.getCollectionCount();
                if (count > 0) totalGcCount += count;
                long time = gc.getCollectionTime();
                if (time > 0) totalGcTime += time;
            }
            Map<String, Object> gcMap = new HashMap<>();
            gcMap.put("count", totalGcCount);
            gcMap.put("timeMs", totalGcTime);
            data.put("gc", gcMap);

            // 7. Uptime
            long uptimeMs = ManagementFactory.getRuntimeMXBean().getUptime();
            data.put("uptimeMs", uptimeMs);
            long days = java.util.concurrent.TimeUnit.MILLISECONDS.toDays(uptimeMs);
            long hours = java.util.concurrent.TimeUnit.MILLISECONDS.toHours(uptimeMs) % 24;
            long minutes = java.util.concurrent.TimeUnit.MILLISECONDS.toMinutes(uptimeMs) % 60;
            long seconds = java.util.concurrent.TimeUnit.MILLISECONDS.toSeconds(uptimeMs) % 60;
            String uptimeFormatted = (days > 0 ? days + "g " : "") + hours + "s " + minutes + "d " + seconds + "sn";
            data.put("uptimeFormatted", uptimeFormatted);

            // 8. Bandwidth
            data.put("bandwidthMbps", trafficStatsService.getCurrentMbps());

            // 9. Caches
            List<String> cacheNames = cacheManager.getCacheNames().stream().collect(Collectors.toList());
            data.put("caches", cacheNames);

            // 10. Peer BL Dizi status
            Map<String, Object> peerMap = new HashMap<>();
            peerMap.put("name", "BLD (Port 8082)");
            peerMap.put("url", "http://localhost:8082");
            try {
                long start = System.currentTimeMillis();
                java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                        .connectTimeout(java.time.Duration.ofMillis(600))
                        .build();
                java.net.http.HttpRequest req = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:8082/actuator/health"))
                        .timeout(java.time.Duration.ofMillis(1000))
                        .GET()
                        .build();
                java.net.http.HttpResponse<String> resp = client.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                peerMap.put("online", resp.statusCode() == 200);
                peerMap.put("latencyMs", System.currentTimeMillis() - start);
                peerMap.put("status", "?evrimi?i");
            } catch (Exception ex) {
                peerMap.put("online", false);
                peerMap.put("latencyMs", -1);
                peerMap.put("status", "?evrimd??? / Yan?t Yok");
            }
            data.put("peerBlDizi", peerMap);

            // 11. Health Diagnostic Badges
            List<Map<String, String>> alerts = new java.util.ArrayList<>();
            if (cpuSystem > 0.85) {
                alerts.add(Map.of("level", "danger", "title", "Y?ksek CPU Y?k?", "message", "Sistem CPU kullan?m? %85 ?zerinde (% " + Math.round(cpuSystem * 100) + ")"));
            }
            if ((double) physicalUsed / physicalTotal > 0.90) {
                alerts.add(Map.of("level", "danger", "title", "Kritik RAM Seviyesi", "message", "Fiziksel RAM %90 ?zerinde dolu."));
            }
            if ((double) heapUsed / heapMax > 0.85) {
                alerts.add(Map.of("level", "warning", "title", "JVM Heap Doluyor", "message", "JVM Heap bellek %85 ?zerinde (% " + Math.round(((double) heapUsed / heapMax) * 100) + "). GC veya ?nbellek temizli?i gerekebilir."));
            }
            int awaiting = (int) dbPoolMap.getOrDefault("awaiting", 0);
            if (awaiting > 0) {
                alerts.add(Map.of("level", "danger", "title", "Veritaban? Havuzu T?kal?!", "message", awaiting + " istek ba?lant? almak i?in bekliyor! Darbo?az olu?uyor."));
            }
            data.put("alerts", alerts);
            data.put("status", alerts.isEmpty() ? "HEALTHY" : (awaiting > 0 ? "CRITICAL" : "WARNING"));

            return ResponseEntity.ok(data);
        } catch (Exception e) {
            data.put("error", e.getMessage() != null ? e.getMessage() : "Unknown error");
            return ResponseEntity.status(500).body(data);
        }
    }

    @GetMapping("/dashboard-stats")


    public ResponseEntity<Map<String, Object>> getDashboardStats() {


        Map<String, Object> stats = new HashMap<>();


        try {


            Integer totalMovies = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM Movie", Integer.class);


            Integer totalSeries = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM Series", Integer.class);


            Integer totalEpisodes = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM Episode", Integer.class);


            Integer totalUsers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM Person WHERE ISNULL(isDeleted, 0) = 0", Integer.class);


            stats.put("movies", totalMovies != null ? totalMovies : 0);


            stats.put("series", totalSeries != null ? totalSeries : 0);


            stats.put("episodes", totalEpisodes != null ? totalEpisodes : 0);


            stats.put("users", totalUsers != null ? totalUsers : 0);


            return ResponseEntity.ok(stats);


        } catch (Exception e) {


            stats.put("error", e.getMessage());


            return ResponseEntity.status(500).body(stats);


        }


    }


    @PostMapping("/clear-cache")


    public ResponseEntity<Map<String, String>> clearCache() {


        evictAllCaches();


        Map<String, String> response = new HashMap<>();


        response.put("message", "Tüm önbellekler başarıyla temizlendi.");


        return ResponseEntity.ok(response);


    }


    private void evictAllCaches() {


        cacheManager.getCacheNames().forEach(cacheName -> {


            if (cacheName != null) {


                org.springframework.cache.Cache cache = cacheManager.getCache(cacheName);


                if (cache != null) {


                    cache.clear();


                }


            }


        });


    }


    @GetMapping("/series/check")


    public ResponseEntity<Map<String, Boolean>> checkSeriesExists(@RequestParam("name") String name) {


        boolean exists = seriesService.findSeriesByName(name) != null;


        return ResponseEntity.ok(Map.of("exists", exists));


    }


    @GetMapping("/check-episode-collision")


    public ResponseEntity<Map<String, Object>> checkEpisodeCollision(


            @RequestParam(value = "seriesId", required = false) UUID seriesId,


            @RequestParam(value = "season", defaultValue = "1") int season,


            @RequestParam(value = "episodeNum", defaultValue = "1") int episodeNum,


            @RequestParam(value = "excludeId", required = false) UUID excludeId) {


        if (seriesId == null && excludeId != null) {

            com.ses.whodatidols.model.Series s = seriesRepository.findSeriesByEpisodeId(excludeId);

            if (s != null) {

                seriesId = s.getId();

            }

        }

        if (seriesId == null) {

            return ResponseEntity.ok(Map.of("collision", false, "message", ""));

        }

        boolean collision = seriesService.hasEpisodeCollision(seriesId, season, episodeNum, excludeId);


        String message = collision


                ? "Bu dizi için " + season + ". Sezon " + episodeNum


                + ". Bölüm zaten mevcut. Üzerine yazıp eski videoyu silmek istediğinize emin misiniz?"


                : "";


        return ResponseEntity.ok(Map.of("collision", collision, "message", message));


    }


    @GetMapping("/check-movie-collision")


    public ResponseEntity<Map<String, Object>> checkMovieCollision(


            @RequestParam("name") String name,


            @RequestParam(value = "excludeId", required = false) UUID excludeId) {


        boolean collision = movieService.hasMovieCollision(name, excludeId);


        String message = collision


                ? "Bu isimde bir film zaten mevcut: '" + name


                + "'. Üzerine yazıp eski videoyu silmek istediğinize emin misiniz?"


                : "";


        return ResponseEntity.ok(Map.of("collision", collision, "message", message));


    }


    @Caching(evict = {


            @CacheEvict(value = "recentMovies", allEntries = true),


            @CacheEvict(value = "featuredMovies", allEntries = true),


            @CacheEvict(value = "weeklyBestMovies", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @PostMapping("/add-movie")


    public ResponseEntity<String> addMovie(


            @ModelAttribute Movie movie,


            @RequestParam(value = "file", required = false) MultipartFile file,


            @RequestParam(value = "fileKey", required = false) String fileKey,


            @RequestParam(value = "image", required = false) MultipartFile image,


            @RequestParam(value = "imageUrl", required = false) String imageUrl,


            @RequestParam("summary") String summary,


            @RequestParam(value = "country", required = false) String country,


            @RequestParam(value = "isBl", required = false) Boolean isBl,


            @RequestParam(value = "movieType", required = false) String movieType,


            @RequestParam(value = "castData", required = false) String castData,


            @RequestParam(value = "upcomingPublishId", required = false) UUID upcomingPublishId) {


        try {


            file = resolveFileKey(file, fileKey);

            movie.setCountry(country);


            if (movieType != null && !movieType.isBlank()) {


                movie.setMovieType(movieType);


                movie.setBl("BL".equalsIgnoreCase(movieType) || "GL".equalsIgnoreCase(movieType));


            } else if (isBl != null) {


                movie.setBl(isBl);


                movie.setMovieType(isBl ? "BL" : "Film");


            }


            movieService.saveMovieWithFile(movie, file, image, summary);


            if ((image == null || image.isEmpty()) && imageUrl != null && !imageUrl.isEmpty()) {


                movieService.saveImageFromUrl(movie.getId(), imageUrl);


            } else if ((image == null || image.isEmpty()) && upcomingPublishId != null) {


                copyUpcomingPosterToTarget(upcomingPublishId, movie.getId(), "Movie");


            }


            if ((castData == null || castData.isEmpty()) && upcomingPublishId != null) {

                try {

                    List<String> cd = jdbcTemplate.queryForList("SELECT CastData FROM Upcoming WHERE ID = ?", String.class, upcomingPublishId);

                    if (!cd.isEmpty() && cd.get(0) != null && !cd.get(0).isBlank()) {

                        castData = cd.get(0);

                    }

                } catch (Exception ignored) {
                }

            }


            if (castData != null && !castData.isEmpty()) {

                castSyncService.saveCastFromJson(movie.getId(), "movie", castData);

            }


            if (upcomingPublishId != null) {

                if (commentRepository != null) {
                    commentRepository.migrateComments(upcomingPublishId, movie.getId());
                }
                jdbcTemplate.update("EXEC DeleteUpcoming ?, ?", upcomingPublishId, movie.getId());
                syncUpcomingUserListItems(upcomingPublishId, movie.getId(), "movie");
                clearUpcomingRelatedCaches();

            }


            return ResponseEntity.ok("{\"id\": \"" + movie.getId() + "\", \"message\": \"Film başarıyla işlendi.\"}");


        } catch (Exception e) {


            e.printStackTrace();


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @Caching(evict = {


            @CacheEvict(value = "recentMovies", allEntries = true),


            @CacheEvict(value = "featuredMovies", allEntries = true),


            @CacheEvict(value = "weeklyBestMovies", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @PostMapping("/update-movie")


    public ResponseEntity<Map<String, String>> updateMovie(


            @ModelAttribute Movie movie,


            @RequestParam(value = "file", required = false) MultipartFile file,


            @RequestParam(value = "fileKey", required = false) String fileKey,


            @RequestParam(value = "image", required = false) MultipartFile image,


            @RequestParam(value = "imageUrl", required = false) String imageUrl,


            @RequestParam(value = "country", required = false) String country,


            @RequestParam(value = "isBl", required = false) Boolean isBl,


            @RequestParam(value = "movieType", required = false) String movieType,


            @RequestParam(value = "castData", required = false) String castData,


            @RequestParam(value = "overwrite", defaultValue = "false") boolean overwrite) {


        Map<String, String> response = new HashMap<>();


        try {


            if (movie.getId() == null) {


                response.put("error", "Film ID bulunamadı.");


                return ResponseEntity.badRequest().body(response);


            }


            file = resolveFileKey(file, fileKey);

            movie.setCountry(country);


            if (movieType != null && !movieType.isBlank()) {


                movie.setMovieType(movieType);


                movie.setBl("BL".equalsIgnoreCase(movieType) || "GL".equalsIgnoreCase(movieType));


            } else if (isBl != null) {


                movie.setBl(isBl);


                movie.setMovieType(isBl ? "BL" : "Film");


            }


            movieService.updateMovie(movie, file, image, overwrite);


            if ((image == null || image.isEmpty()) && imageUrl != null && !imageUrl.isEmpty()) {


                movieService.saveImageFromUrl(movie.getId(), imageUrl);


            }


            if (castData != null && !castData.isEmpty()) {

                castSyncService.saveCastFromJson(movie.getId(), "movie", castData);

            }


            response.put("id", movie.getId().toString());


            response.put("message", "Film güncellendi.");


            return ResponseEntity.ok(response);


        } catch (com.ses.whodatidols.exception.DuplicateConflictException e) {


            response.put("error", e.getMessage());


            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);


        } catch (Exception e) {


            response.put("error", e.getMessage());


            return ResponseEntity.status(500).body(response);


        }


    }


    @Caching(evict = {


            @CacheEvict(value = "recentSeries", allEntries = true),


            @CacheEvict(value = "featuredTv", allEntries = true),


            @CacheEvict(value = "weeklyBestSeries", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @PostMapping("/update-series")


    public ResponseEntity<Map<String, String>> updateSeries(


            @ModelAttribute Series s,


            @RequestParam(value = "file", required = false) MultipartFile file,


            @RequestParam(value = "fileKey", required = false) String fileKey,


            @RequestParam(value = "image", required = false) MultipartFile image,


            @RequestParam(value = "imageUrl", required = false) String imageUrl,


            @RequestParam(value = "country", required = false) String country,


            @RequestParam(value = "castData", required = false) String castData) {


        Map<String, String> response = new HashMap<>();


        try {


            if (s.getId() == null) {


                response.put("error", "Dizi ID yok.");


                return ResponseEntity.badRequest().body(response);


            }


            file = resolveFileKey(file, fileKey);

            s.setCountry(country);


            seriesService.updateSeriesMetadata(s, file, image);


            if ((image == null || image.isEmpty()) && imageUrl != null && !imageUrl.isEmpty()) {


                seriesService.saveImageFromUrl(s.getId(), imageUrl);


            }


            if (castData != null && !castData.isEmpty()) {

                castSyncService.saveCastFromJson(s.getId(), "series", castData);

            }


            response.put("id", s.getId().toString());


            response.put("message", "Dizi güncellendi.");


            return ResponseEntity.ok(response);


        } catch (Exception e) {


            response.put("error", e.getMessage());


            return ResponseEntity.status(500).body(response);


        }


    }


    @Caching(evict = {


            @CacheEvict(value = "recentSeries", allEntries = true),


            @CacheEvict(value = "featuredTv", allEntries = true),


            @CacheEvict(value = "weeklyBestSeries", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @PostMapping("/add-series")


    public ResponseEntity<String> addSoapOpera(


            @ModelAttribute Series seriesInfo,


            @RequestParam(value = "file", required = false) MultipartFile file,


            @RequestParam(value = "fileKey", required = false) String fileKey,


            @RequestParam(value = "image", required = false) MultipartFile image,


            @RequestParam(value = "imageUrl", required = false) String imageUrl,


            @RequestParam(value = "existingSeriesId", required = false) UUID existingSeriesId,


            @RequestParam(value = "summary", required = false) String summary,


            @RequestParam(value = "country", required = false) String country,


            @RequestParam("season") int season,


            @RequestParam("episode") int episode,


            @RequestParam(value = "overwrite", defaultValue = "false") boolean overwrite,


            @RequestParam(value = "isAdult", defaultValue = "false") boolean isAdult,


            @RequestParam(value = "castData", required = false) String castData,


            @RequestParam(value = "upcomingPublishId", required = false) UUID upcomingPublishId) {


        try {


            file = resolveFileKey(file, fileKey);


            if (existingSeriesId != null) {


                seriesInfo.setId(existingSeriesId);


            }


            seriesInfo.setSummary(summary);


            seriesInfo.setCountry(country);


            UUID episodeId = seriesService.saveEpisodeWithFile(seriesInfo, season, episode, file, image,


                    existingSeriesId, overwrite, isAdult);


            if (existingSeriesId == null && (image == null || image.isEmpty()) && imageUrl != null


                    && !imageUrl.isEmpty()) {


                Series parent = seriesService.findSeriesByName(seriesInfo.getName());


                if (parent != null) {


                    seriesService.saveImageFromUrl(parent.getId(), imageUrl);


                }


            }


            if ((castData == null || castData.isEmpty()) && upcomingPublishId != null) {

                try {

                    List<String> cd = jdbcTemplate.queryForList("SELECT CastData FROM Upcoming WHERE ID = ?", String.class, upcomingPublishId);

                    if (!cd.isEmpty() && cd.get(0) != null && !cd.get(0).isBlank()) {

                        castData = cd.get(0);

                    }

                } catch (Exception ignored) {
                }

            }


            if (castData != null && !castData.isEmpty()) {

                UUID targetSeriesId = existingSeriesId;

                if (targetSeriesId == null) {

                    Series p = seriesService.findSeriesByName(seriesInfo.getName());

                    if (p != null) targetSeriesId = p.getId();

                }

                if (targetSeriesId != null) {

                    castSyncService.saveCastFromJson(targetSeriesId, "series", castData);

                }

            }


            UUID actualSeriesId = existingSeriesId;

            if (actualSeriesId == null) {

                Series p = seriesService.findSeriesByName(seriesInfo.getName());

                if (p != null) actualSeriesId = p.getId();

            }


            if (existingSeriesId == null && (image == null || image.isEmpty()) && upcomingPublishId != null && actualSeriesId != null) {

                copyUpcomingPosterToTarget(upcomingPublishId, actualSeriesId, "SoapOpera");

            }


            if (upcomingPublishId != null) {

                UUID targetId = episodeId != null ? episodeId : actualSeriesId;

                if (targetId != null) {

                    if (commentRepository != null) {
                        commentRepository.migrateComments(upcomingPublishId, actualSeriesId != null ? actualSeriesId : targetId);
                    }
                    jdbcTemplate.update("EXEC DeleteUpcoming ?, ?", upcomingPublishId, targetId);
                    if (actualSeriesId != null) {
                        syncUpcomingUserListItems(upcomingPublishId, actualSeriesId, "series");
                    } else {
                        syncUpcomingUserListItems(upcomingPublishId, targetId, null);
                    }

                } else {

                    jdbcTemplate.update("EXEC DeleteUpcoming ?", upcomingPublishId);

                }

                clearUpcomingRelatedCaches();

            }


            return ResponseEntity.ok("{\"id\": \"" + episodeId + "\", \"seriesId\": \"" + (actualSeriesId != null ? actualSeriesId.toString() : "") + "\", \"message\": \"Bölüm başarıyla işlendi (S"

                    + season + "E" + episode + ").\"}");


        } catch (com.ses.whodatidols.exception.DuplicateConflictException e) {


            return ResponseEntity.status(409).body("{\"error\": \"" + e.getMessage() + "\"}");


        } catch (Exception e) {


            e.printStackTrace();


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @Caching(evict = {

            @CacheEvict(value = "recentSeries", allEntries = true),

            @CacheEvict(value = "featuredTv", allEntries = true),

            @CacheEvict(value = "weeklyBestSeries", allEntries = true),

            @CacheEvict(value = "videoDetails", allEntries = true),

            @CacheEvict(value = "resolvedSlugs", allEntries = true),

            @CacheEvict(value = "similarContent", allEntries = true)

    })

    @PostMapping("/add-series-bulk")

    public ResponseEntity<?> addSeriesBulk(

            @ModelAttribute Series seriesInfo,

            @RequestParam(value = "image", required = false) MultipartFile image,

            @RequestParam(value = "imageUrl", required = false) String imageUrl,

            @RequestParam(value = "existingSeriesId", required = false) UUID existingSeriesId,

            @RequestParam(value = "summary", required = false) String summary,

            @RequestParam(value = "country", required = false) String country,

            @RequestParam(value = "year", required = false) Integer year,

            @RequestParam("seasonConfigs") String seasonConfigs,

            @RequestParam(value = "overwrite", defaultValue = "false") boolean overwrite,

            @RequestParam(value = "isAdult", defaultValue = "false") boolean isAdult,

            @RequestParam(value = "castData", required = false) String castData) {

        try {

            if (existingSeriesId != null) {

                seriesInfo.setId(existingSeriesId);

            }

            if (summary != null) seriesInfo.setSummary(summary);

            if (country != null) seriesInfo.setCountry(country);


            Map<String, Object> result = seriesService.createBulkEpisodes(

                    seriesInfo, existingSeriesId, image, imageUrl, seasonConfigs,

                    overwrite, isAdult, year);


            String targetSeriesIdStr = (String) result.get("seriesId");

            if (targetSeriesIdStr != null && castData != null && !castData.isEmpty()) {

                castSyncService.saveCastFromJson(UUID.fromString(targetSeriesIdStr), "series", castData);

            }


            return ResponseEntity.ok(result);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.status(500).body(Map.of("error", e.getMessage() != null ? e.getMessage() : "Bilinmeyen hata"));

        }

    }


    @Caching(evict = {


            @CacheEvict(value = "recentSeries", allEntries = true),


            @CacheEvict(value = "featuredTv", allEntries = true),


            @CacheEvict(value = "weeklyBestSeries", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @DeleteMapping("/delete-episode")


    public ResponseEntity<String> deleteEpisode(@RequestParam("id") UUID id) {


        try {


            seriesService.deleteEpisodeById(id);


            return ResponseEntity.ok("Bölüm silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Silinemedi: " + e.getMessage());


        }


    }


    @Caching(evict = {


            @CacheEvict(value = "recentSeries", allEntries = true),


            @CacheEvict(value = "featuredTv", allEntries = true),


            @CacheEvict(value = "weeklyBestSeries", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @PostMapping("/update-episode")


    public ResponseEntity<String> updateEpisode(


            @RequestParam("episodeId") UUID episodeId,


            @RequestParam("season") int season,


            @RequestParam("episodeNum") int episodeNum,


            @RequestParam(value = "finalStatus", defaultValue = "0") int finalStatus,


            @RequestParam(value = "file", required = false) MultipartFile file,


            @RequestParam(value = "fileKey", required = false) String fileKey,


            @RequestParam(value = "overwrite", defaultValue = "false") boolean overwrite,


            @RequestParam(value = "isAdult", defaultValue = "false") boolean isAdult,


            @RequestParam(value = "castData", required = false) String castData) {


        try {


            file = resolveFileKey(file, fileKey);

            seriesService.updateEpisode(episodeId, season, episodeNum, finalStatus, file, overwrite, isAdult);


            return ResponseEntity.ok("{\"id\": \"" + episodeId + "\", \"message\": \"Bölüm güncellendi.\"}");


        } catch (com.ses.whodatidols.exception.DuplicateConflictException e) {


            return ResponseEntity.status(409).body("{\"error\": \"" + e.getMessage() + "\"}");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Bölüm güncelleme hatası: " + e.getMessage());


        }


    }


    @Caching(evict = {


            @CacheEvict(value = "recentSeries", allEntries = true),


            @CacheEvict(value = "featuredTv", allEntries = true),


            @CacheEvict(value = "weeklyBestSeries", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @DeleteMapping("/delete-series-by-name")


    public ResponseEntity<String> deleteSeriesByName(@RequestParam("name") String name) {


        try {


            seriesService.deleteSeriesByName(name);


            return ResponseEntity.ok("Dizi komple silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Silinemedi: " + e.getMessage());


        }


    }


    @DeleteMapping("/delete-movie-source")


    public ResponseEntity<String> deleteMovieSource(@RequestParam("id") UUID id) {


        try {


            movieService.deleteMovieSource(id);


            return ResponseEntity.ok("Film ana kaynağı başarıyla silindi (metadata korundu).");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Film ana kaynağı silinirken hata oluştu: " + e.getMessage());


        }


    }


    @DeleteMapping("/delete-episode-source")


    public ResponseEntity<String> deleteEpisodeSource(@RequestParam("id") UUID id) {


        try {


            seriesService.deleteEpisodeSource(id);


            return ResponseEntity.ok("Bölüm ana kaynağı başarıyla silindi (metadata korundu).");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Bölüm ana kaynağı silinemedi: " + e.getMessage());


        }


    }


    @Caching(evict = {


            @CacheEvict(value = "recentMovies", allEntries = true),


            @CacheEvict(value = "featuredMovies", allEntries = true),


            @CacheEvict(value = "weeklyBestMovies", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @DeleteMapping("/delete-movie")


    public ResponseEntity<String> deleteMovie(@RequestParam("id") UUID id) {


        try {


            movieService.deleteMovieById(id);


            return ResponseEntity.ok("Film başarıyla silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Film silinirken hata oluştu: " + e.getMessage());


        }


    }


    @Caching(evict = {


            @CacheEvict(value = "recentMovies", allEntries = true),


            @CacheEvict(value = "featuredMovies", allEntries = true),


            @CacheEvict(value = "weeklyBestMovies", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @PostMapping("/delete-movies-bulk")


    public ResponseEntity<String> deleteMoviesBulk(@RequestBody List<UUID> ids) {


        try {


            for (UUID id : ids) {


                movieService.deleteMovieById(id);


            }


            return ResponseEntity.ok(ids.size() + " film başarıyla silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Toplu silme hatası: " + e.getMessage());


        }


    }


    @Caching(evict = {


            @CacheEvict(value = "recentSeries", allEntries = true),


            @CacheEvict(value = "featuredTv", allEntries = true),


            @CacheEvict(value = "weeklyBestSeries", allEntries = true),


            @CacheEvict(value = "videoDetails", allEntries = true),


            @CacheEvict(value = "resolvedSlugs", allEntries = true),


            @CacheEvict(value = "similarContent", allEntries = true)


    })


    @PostMapping("/delete-series-bulk")


    public ResponseEntity<String> deleteSeriesBulk(@RequestBody List<UUID> ids) {


        try {


            for (UUID id : ids) {


                seriesService.deleteSeriesById(id);


            }


            return ResponseEntity.ok(ids.size() + " dizi başarıyla silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Toplu silme hatası: " + e.getMessage());


        }


    }


    @PostMapping("/toggle-movie-hidden")


    public ResponseEntity<String> toggleMovieHidden(@RequestParam("id") UUID id,


                                                    @RequestParam("isHidden") boolean isHidden) {


        try {


            int hiddenVal = isHidden ? 1 : 0;


            jdbcTemplate.update("UPDATE Movie SET IsHidden = ? WHERE ID = ?", hiddenVal, id.toString());


            evictAllCaches();


            return ResponseEntity.ok("Film gizlilik durumu güncellendi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Gizlilik durumu değiştirilemedi: " + e.getMessage());


        }


    }


    @PostMapping("/toggle-series-hidden")


    public ResponseEntity<String> toggleSeriesHidden(@RequestParam("id") UUID id,


                                                     @RequestParam("isHidden") boolean isHidden) {


        try {


            int hiddenVal = isHidden ? 1 : 0;


            jdbcTemplate.update("UPDATE Series SET IsHidden = ? WHERE ID = ?", hiddenVal, id.toString());


            evictAllCaches();


            return ResponseEntity.ok("Dizi gizlilik durumu güncellendi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Gizlilik durumu değiştirilemedi: " + e.getMessage());


        }


    }


    @GetMapping("/episodes-by-series")


    @ResponseBody


    public ResponseEntity<List<Episode>> getEpisodesBySeries(@RequestParam("seriesId") UUID seriesId) {


        return ResponseEntity.ok(seriesRepository.findEpisodesBySeriesIdForAdmin(seriesId));


    }


    @PostMapping("/toggle-episode-hidden")


    public ResponseEntity<String> toggleEpisodeHidden(@RequestParam("id") UUID id,


                                                      @RequestParam("isHidden") boolean isHidden) {


        try {


            int hiddenVal = isHidden ? 1 : 0;


            jdbcTemplate.update("UPDATE Episode SET IsHidden = ? WHERE ID = ?", hiddenVal, id.toString());


            evictAllCaches();


            return ResponseEntity.ok("Bölüm gizlilik durumu güncellendi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Gizlilik durumu değiştirilemedi: " + e.getMessage());


        }


    }


    // HERO MANAGEMENT

    @GetMapping("/hero-videos")

    public ResponseEntity<List<Map<String, Object>>> getAdminHeroVideos(

            @RequestParam(value = "platform", required = false) String platform) {

        return ResponseEntity.ok(heroRepository.getHeroVideosForAdmin(platform));

    }


    @GetMapping("/hero/search-content")

    public ResponseEntity<List<Map<String, Object>>> searchHeroContent(

            @RequestParam(value = "q", required = false) String q,

            @RequestParam(value = "platform", required = false) String platform) {

        return ResponseEntity.ok(heroRepository.searchContentForHero(q, platform));

    }


    @Caching(evict = {


            @CacheEvict(value = "heroVideos", allEntries = true)


    })


    @PostMapping("/add-hero")

    public ResponseEntity<String> addHero(

            @RequestParam("contentId") UUID contentId,

            @RequestParam("type") String type,

            @RequestParam("content") String content,

            @RequestParam(value = "platform", defaultValue = "whodatidols") String platform,

            @RequestParam(value = "file", required = false) MultipartFile file,

            @RequestParam(value = "fileKey", required = false) String fileKey) {


        try {

            file = resolveFileKey(file, fileKey);


            if ("Film".equalsIgnoreCase(type) || "Movie".equalsIgnoreCase(type)) {


                type = "Movie";


            } else {


                type = "SoapOpera";


            }


            boolean isImage = true;


            if (file != null && !file.isEmpty()) {


                String contentType = file.getContentType();


                if (contentType != null && contentType.startsWith("video/")) {


                    isImage = false;


                }


            }


            UUID heroId = heroRepository.addHero(contentId, content, type, isImage, platform);


            if (file != null && !file.isEmpty()) {


                Path uploadPath = Paths.get(heroVideosPath).toAbsolutePath().normalize();


                if (!Files.exists(uploadPath))


                    Files.createDirectories(uploadPath);


                if (!isImage) {


                    Path filePath = uploadPath.resolve(heroId.toString() + ".mp4");


                    Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);


                    copyHeroImage(contentId, heroId, type);


                    // Automate HLS Conversion for Hero video


                    final String input = filePath.toString();


                    final String output = uploadPath.resolve("hls").resolve(heroId.toString()).toString();


                    java.util.concurrent.CompletableFuture.runAsync(() -> {


                        try {


                            ffmpegUtils.convertToHls(input, output);


                        } catch (Exception e) {


                            System.err.println("Hero HLS auto-conversion failed: " + e.getMessage());


                        }


                    });


                } else {
                    String ext = ".jpg";
                    String originalName = file.getOriginalFilename();
                    if (originalName != null && originalName.lastIndexOf(".") > 0) {
                        ext = originalName.substring(originalName.lastIndexOf(".")).toLowerCase();
                    }
                    Path filePath = uploadPath.resolve(heroId.toString() + ext);
                    Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
                }


            } else {


                copyHeroImage(contentId, heroId, type);


            }


            return ResponseEntity.ok("Hero başarıyla eklendi.");


        } catch (Exception e) {


            e.printStackTrace();


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @CacheEvict(value = "heroVideos", allEntries = true)


    @PostMapping("/update-hero-order")


    public ResponseEntity<String> updateHeroOrder(@RequestBody List<String> heroIds) {


        try {


            heroRepository.updateHeroOrder(heroIds);


            return ResponseEntity.ok("Sıralama güncellendi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Sıralama hatası: " + e.getMessage());


        }


    }


    @CacheEvict(value = "heroVideos", allEntries = true)


    @DeleteMapping("/delete-hero")


    public ResponseEntity<String> deleteHero(@RequestParam("id") UUID id) {


        try {


            Path uploadPath = Paths.get(heroVideosPath).toAbsolutePath().normalize();


            Files.deleteIfExists(uploadPath.resolve(id.toString() + ".mp4"));


            String[] extensions = {".jpg", ".jpeg", ".png", ".webp"};


            for (String ext : extensions) {


                Files.deleteIfExists(uploadPath.resolve(id + ext));


            }


            try {


                deleteDirectory(uploadPath.resolve("hls").resolve(id.toString()));


            } catch (Exception e) {


                System.err.println("Failed to delete Hero HLS directory: " + e.getMessage());


            }


            heroRepository.deleteHero(id);


            return ResponseEntity.ok("Hero video ve ilgili dosyalar silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Silme hatası: " + e.getMessage());


        }


    }


    @PostMapping("/add-source")


    public ResponseEntity<String> addSource(@RequestBody VideoSource source) {


        try {


            if (source.getContentId() == null) {


                return ResponseEntity.badRequest().body("Hata: ContentId boş olamaz.");


            }


            videoSourceRepository.save(source);


            return ResponseEntity.ok("Kaynak eklendi.");


        } catch (Exception e) {


            e.printStackTrace();


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @DeleteMapping("/delete-source")


    public ResponseEntity<String> deleteSource(@RequestParam("id") UUID id) {


        try {


            videoSourceRepository.delete(id);


            return ResponseEntity.ok("Kaynak silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @DeleteMapping("/delete-sources-for-content")


    public ResponseEntity<String> deleteSourcesForContent(@RequestParam("contentId") UUID contentId) {


        try {


            videoSourceRepository.deleteAllForContent(contentId);


            return ResponseEntity.ok("Tüm kaynaklar silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    // AD MANAGEMENT


    @GetMapping({"/ads", "/commercials"})


    public ResponseEntity<List<Ad>> getAds() {


        return ResponseEntity.ok(adService.getAllAds());


    }


    @PostMapping({"/add-ad", "/add-commercial"})

    public ResponseEntity<String> addAd(

            @RequestParam("name") String name,

            @RequestParam(value = "file", required = false) MultipartFile file,

            @RequestParam(value = "fileKey", required = false) String fileKey,

            @RequestParam(value = "linkButtons", required = false) String linkButtons) {

        try {

            file = resolveFileKey(file, fileKey);

            if (file == null || file.isEmpty()) {

                return ResponseEntity.badRequest().body("Hata: Dosya yüklenmelidir.");

            }

            adService.saveAd(name, file, linkButtons);

            return ResponseEntity.ok("Reklam başarıyla eklendi.");

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.status(500).body("Hata: " + e.getMessage());

        }

    }


    @PostMapping({"/update-ad-links", "/update-commercial-links"})

    public ResponseEntity<String> updateAdLinks(

            @RequestParam("id") UUID id,

            @RequestParam(value = "linkButtons", required = false) String linkButtons) {

        try {

            adService.updateAdLinkButtons(id, linkButtons);

            return ResponseEntity.ok("Reklam bağlantı butonları başarıyla güncellendi.");

        } catch (Exception e) {

            return ResponseEntity.status(500).body("Bağlantı güncelleme hatası: " + e.getMessage());

        }

    }


    @DeleteMapping({"/delete-ad", "/delete-commercial"})


    public ResponseEntity<String> deleteAd(@RequestParam("id") UUID id) {


        try {


            adService.deleteAd(id);


            return ResponseEntity.ok("Reklam ve ilgili dosyaları silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Silme hatası: " + e.getMessage());


        }


    }


    @PostMapping({"/toggle-ad-hidden", "/toggle-commercial-hidden"})


    public ResponseEntity<String> toggleAdHidden(


            @RequestParam("id") UUID id,


            @RequestParam("isHidden") boolean isHidden) {


        try {


            adService.toggleAdHidden(id, isHidden);


            return ResponseEntity.ok("Reklam gizlilik durumu güncellendi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Gizlilik durumu değiştirilemedi: " + e.getMessage());


        }


    }


    private void copyHeroImage(UUID contentId, UUID heroId, String type) {
        try {
            Path sourceBase = Paths.get("Movie".equalsIgnoreCase(type) ? moviesPath : soapOperasPath).toAbsolutePath()
                    .normalize();
            Path targetBase = Paths.get(heroVideosPath).toAbsolutePath().normalize();
            if (!Files.exists(targetBase)) {
                Files.createDirectories(targetBase);
            }
            String[] extensions = {".jpg", ".jpeg", ".png", ".webp"};
            for (String ext : extensions) {
                Path sourceFile = sourceBase.resolve(contentId.toString() + ext);
                if (Files.exists(sourceFile)) {
                    Files.copy(sourceFile, targetBase.resolve(heroId.toString() + ext),
                            StandardCopyOption.REPLACE_EXISTING);
                    break;
                }
            }
        } catch (Exception e) {
            System.err.println("Hero resmi kopyalanamadı: " + e.getMessage());
        }
    }

    private void copyUpcomingPosterToTarget(UUID upcomingId, UUID targetId, String targetType) {
        if (upcomingId == null || targetId == null) return;
        try {
            Path upcomingBase = Paths.get(upcomingPath).toAbsolutePath().normalize();
            Path targetBase = Paths.get("Movie".equalsIgnoreCase(targetType) ? moviesPath : soapOperasPath).toAbsolutePath().normalize();
            if (!Files.exists(targetBase)) {
                Files.createDirectories(targetBase);
            }
            String[] extensions = {".jpg", ".jpeg", ".png", ".webp"};
            for (String ext : extensions) {
                Path src = upcomingBase.resolve(upcomingId + ext);
                if (Files.exists(src)) {
                    ImageUtils.saveOptimizedImage(
                            Files.readAllBytes(src),
                            targetBase,
                            targetId.toString(),
                            ext,
                            ImageUtils.DEFAULT_POSTER_MAX_WIDTH,
                            ImageUtils.DEFAULT_POSTER_MAX_HEIGHT,
                            ImageUtils.DEFAULT_POSTER_QUALITY
                    );
                    break;
                }
            }
        } catch (Exception e) {
            System.err.println("Upcoming resmi kopyalanamadı: " + e.getMessage());
        }
    }


    // UPCOMING MANAGEMENT


    @GetMapping("/upcoming")

    public ResponseEntity<List<Map<String, Object>>> getUpcoming(

            @RequestParam(value = "platform", required = false) String platform) {

        if (platform != null && !platform.trim().isEmpty() && !"all".equalsIgnoreCase(platform.trim())) {

            return ResponseEntity.ok(jdbcTemplate.queryForList("EXEC GetUpcoming NULL, ?", platform.trim()));

        }

        return ResponseEntity.ok(jdbcTemplate.queryForList("EXEC GetUpcoming"));

    }


    @Caching(evict = {

            @CacheEvict(value = "loadedEpisodes", allEntries = true)

    })

    @PostMapping("/add-upcoming")

    public ResponseEntity<String> addUpcoming(

            @RequestParam("name") String name,

            @RequestParam("type") String type,

            @RequestParam(value = "category", defaultValue = "Upcoming") String category,

            @RequestParam(value = "categories", required = false) String categories,

            @RequestParam(value = "status", required = false, defaultValue = "") String status,

            @RequestParam("datetime") String datetimeStr,

            @RequestParam(value = "referenceId", required = false) String referenceId,

            @RequestParam(value = "genre", required = false, defaultValue = "Normal") String genre,

            @RequestParam(value = "summary", required = false) String summary,

            @RequestParam(value = "releaseYear", required = false) String releaseYear,

            @RequestParam(value = "country", required = false) String country,

            @RequestParam(value = "language", required = false) String language,

            @RequestParam(value = "duration", required = false) String duration,

            @RequestParam(value = "slug", required = false) String slug,

            @RequestParam(value = "castData", required = false) String castData,

            @RequestParam(value = "image", required = false) MultipartFile image,

            @RequestParam(value = "imageUrl", required = false) String imageUrl) {


        try {

            java.sql.Timestamp timestamp = null;

            if (datetimeStr != null && !datetimeStr.isEmpty()) {

                String formatted = datetimeStr.replace("T", " ");

                if (formatted.length() == 16) {

                    formatted += ":00";

                }

                timestamp = java.sql.Timestamp.valueOf(formatted);

            }


            UUID uuid = null;

            if (referenceId != null && !referenceId.isEmpty()) {

                uuid = UUID.fromString(referenceId);

            }


            boolean isBl = "BL".equalsIgnoreCase(genre) || "GL".equalsIgnoreCase(genre);

            if (!isBl && categories != null && !categories.isBlank()) {

                String lowerCat = categories.toLowerCase();

                if (lowerCat.contains("bl") || lowerCat.contains("boys love") || lowerCat.contains("boy's love") || lowerCat.contains("yaoi") || lowerCat.contains("gay") || lowerCat.contains("lgbt")) {

                    isBl = true;

                    if ("Normal".equalsIgnoreCase(genre)) {

                        genre = "BL";

                    }

                } else if (lowerCat.contains("gl") || lowerCat.contains("girls love") || lowerCat.contains("girl's love") || lowerCat.contains("yuri") || lowerCat.contains("lesbian")) {

                    isBl = true;

                    if ("Normal".equalsIgnoreCase(genre)) {

                        genre = "GL";

                    }

                }

            }


            if (uuid != null) {

                try {

                    List<Map<String, Object>> seriesList = jdbcTemplate.queryForList("SELECT TOP 1 * FROM Series WHERE ID = ?", uuid);

                    if (!seriesList.isEmpty()) {

                        Map<String, Object> s = seriesList.get(0);

                        if (summary == null || summary.isBlank()) summary = (String) s.get("Summary");

                        if (country == null || country.isBlank()) country = (String) s.get("Country");

                        if (language == null || language.isBlank()) language = (String) s.get("Language");

                        if (slug == null || slug.isBlank()) slug = (String) s.get("slug");

                    } else {

                        List<Map<String, Object>> movieList = jdbcTemplate.queryForList("SELECT TOP 1 * FROM Movie WHERE ID = ?", uuid);

                        if (!movieList.isEmpty()) {

                            Map<String, Object> m = movieList.get(0);

                            if (summary == null || summary.isBlank()) summary = (String) m.get("Summary");

                            if (releaseYear == null || releaseYear.isBlank()) {

                                Object yr = m.get("ReleaseYear");

                                if (yr != null) releaseYear = yr.toString();

                            }

                            if (country == null || country.isBlank()) country = (String) m.get("Country");

                            if (language == null || language.isBlank()) language = (String) m.get("Language");

                            if (duration == null || duration.isBlank()) {

                                Object dur = m.get("DurationMinutes");

                                if (dur != null) duration = dur.toString();

                            }

                            if (slug == null || slug.isBlank()) slug = (String) m.get("slug");

                        }

                    }

                } catch (Exception ignored) {
                }

            }


            if (slug == null || slug.isBlank()) {

                slug = com.ses.whodatidols.util.SlugUtil.toSlug(name);

            }


            UUID upcomingId = UUID.randomUUID();


            jdbcTemplate.update("EXEC AddUpcomingCustom ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?",

                    upcomingId,

                    name,

                    type,

                    status,

                    timestamp,

                    uuid,

                    category,

                    genre,

                    isBl,

                    summary,

                    releaseYear,

                    country,

                    language,

                    duration,

                    slug,

                    castData,

                    categories);


            if (image != null && !image.isEmpty()) {

                saveUpcomingImage(upcomingId, image, uuid);

            } else if (imageUrl != null && !imageUrl.isEmpty()) {

                saveUpcomingImageFromUrl(upcomingId, imageUrl, uuid);

            }


            if (cacheManager != null) {

                org.springframework.cache.Cache c = cacheManager.getCache("loadedEpisodes");

                if (c != null) c.clear();

            }


            return ResponseEntity.ok("Yüklenecek bölüm eklendi.");


        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.status(500).body("Ekleme hatası: " + e.getMessage());

        }

    }


    private void saveUpcomingImage(UUID id, MultipartFile image, UUID secondaryId) {
        try {
            Path targetPath = Paths.get(upcomingPath).toAbsolutePath().normalize();
            String extension = ".jpg";
            String originalName = image.getOriginalFilename();
            if (originalName != null && originalName.lastIndexOf(".") > 0) {
                extension = originalName.substring(originalName.lastIndexOf(".")).toLowerCase();
            }

            Path primaryFile = ImageUtils.saveOptimizedImage(
                    image.getBytes(),
                    targetPath,
                    id.toString(),
                    extension,
                    ImageUtils.DEFAULT_POSTER_MAX_WIDTH,
                    ImageUtils.DEFAULT_POSTER_MAX_HEIGHT,
                    ImageUtils.DEFAULT_POSTER_QUALITY
            );

            if (secondaryId != null) {
                String savedExt = primaryFile.getFileName().toString()
                        .substring(primaryFile.getFileName().toString().lastIndexOf('.'));
                for (String ext : new String[] { ".jpg", ".jpeg", ".png", ".webp" }) {
                    Files.deleteIfExists(targetPath.resolve(secondaryId + ext));
                }
                Files.copy(primaryFile, targetPath.resolve(secondaryId + savedExt), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception e) {
            System.err.println("Upcoming resmi kaydedilemedi: " + e.getMessage());
        }
    }

    private void saveUpcomingImageFromUrl(UUID id, String imageUrl, UUID secondaryId) {
        try {
            byte[] imageBytes = tvMazeService.downloadImage(imageUrl);
            if (imageBytes != null && imageBytes.length > 0) {
                Path targetDir = Paths.get(upcomingPath).toAbsolutePath().normalize();
                Path primaryFile = ImageUtils.saveOptimizedImage(
                        imageBytes,
                        targetDir,
                        id.toString(),
                        ".jpg",
                        ImageUtils.DEFAULT_POSTER_MAX_WIDTH,
                        ImageUtils.DEFAULT_POSTER_MAX_HEIGHT,
                        ImageUtils.DEFAULT_POSTER_QUALITY
                );
                if (secondaryId != null) {
                    String savedExt = primaryFile.getFileName().toString()
                            .substring(primaryFile.getFileName().toString().lastIndexOf('.'));
                    for (String ext : new String[] { ".jpg", ".jpeg", ".png", ".webp" }) {
                        Files.deleteIfExists(targetDir.resolve(secondaryId + ext));
                    }
                    Files.copy(primaryFile, targetDir.resolve(secondaryId + savedExt), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (Exception e) {
            System.err.println("URL'den upcoming resmi kaydedilemedi: " + e.getMessage());
        }
    }


    @Caching(evict = {

            @CacheEvict(value = "loadedEpisodes", allEntries = true),
            @CacheEvict(value = "resolvedSlugs", allEntries = true)

    })

    @DeleteMapping("/delete-upcoming")

    public ResponseEntity<String> deleteUpcoming(

            @RequestParam("id") UUID id,

            @RequestParam(value = "targetContentId", required = false) UUID targetContentId) {

        try {

            if (targetContentId != null) {

                jdbcTemplate.update("EXEC DeleteUpcoming ?, ?", id, targetContentId);
                syncUpcomingUserListItems(id, targetContentId, null);

            } else {

                jdbcTemplate.update("EXEC DeleteUpcoming ?", id);
                removeUpcomingFromAllUserLists(id);

            }

            clearUpcomingRelatedCaches();

            return ResponseEntity.ok("Yüklenecek bölüm silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Silme hatası: " + e.getMessage());


        }


    }

    private void syncUpcomingUserListItems(UUID upcomingId, UUID targetContentId, String explicitVideoType) {
        if (upcomingId == null || targetContentId == null) return;

        UUID resolvedTargetId = targetContentId;
        String resolvedType = explicitVideoType;

        if (resolvedType == null || resolvedType.isBlank()) {
            try {
                Integer mCnt = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM Movie WHERE ID = ?", Integer.class, targetContentId.toString());
                if (mCnt != null && mCnt > 0) {
                    resolvedType = "movie";
                } else {
                    Integer sCnt = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM Series WHERE ID = ?", Integer.class, targetContentId.toString());
                    if (sCnt != null && sCnt > 0) {
                        resolvedType = "series";
                    } else {
                        String seriesIdStr = jdbcTemplate.queryForObject("SELECT SeriesID FROM Episode WHERE ID = ?", String.class, targetContentId.toString());
                        if (seriesIdStr != null) {
                            resolvedTargetId = UUID.fromString(seriesIdStr);
                            resolvedType = "series";
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        if (resolvedType == null) return;

        String oldIdStr = upcomingId.toString();
        String newIdStr = resolvedTargetId.toString();
        for (String tableName : List.of("UserListItems", "BLDizi_UserListItems")) {
            try {
                jdbcTemplate.update(
                        "DELETE dup FROM " + tableName + " dup WHERE dup.VideoID = ? AND EXISTS (SELECT 1 FROM " + tableName + " ex WHERE ex.ListID = dup.ListID AND ex.VideoID = ?)",
                        oldIdStr, newIdStr);
                jdbcTemplate.update(
                        "UPDATE " + tableName + " SET VideoID = ?, VideoType = ? WHERE VideoID = ?",
                        newIdStr, resolvedType, oldIdStr);
            } catch (Exception ignored) {}
        }
    }

    private void removeUpcomingFromAllUserLists(UUID upcomingId) {
        if (upcomingId == null) return;
        String oldIdStr = upcomingId.toString();
        for (String tableName : List.of("UserListItems", "BLDizi_UserListItems")) {
            try {
                jdbcTemplate.update("DELETE FROM " + tableName + " WHERE VideoID = ?", oldIdStr);
            } catch (Exception ignored) {}
        }
    }

    private void clearUpcomingRelatedCaches() {
        if (cacheManager == null) return;
        for (String cacheName : List.of("loadedEpisodes", "resolvedSlugs")) {
            org.springframework.cache.Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) cache.clear();
        }
    }


    @GetMapping("/weekly-best-stats")

    public ResponseEntity<Map<String, Object>> getWeeklyBestStats(

            @RequestParam(value = "platform", defaultValue = "whodatidols") String platform) {


        boolean isBldizi = "bldizi".equalsIgnoreCase(platform);


        String moviesWhere = isBldizi

                ? "WHERE (M.IsHidden = 0 OR M.IsHidden IS NULL) AND (M.MovieType IN ('BL', 'GL') OR M.isBl = 1 OR EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63))) "

                : "WHERE (M.IsHidden = 0 OR M.IsHidden IS NULL) AND (M.isBl = 0 OR M.isBl IS NULL) AND (M.MovieType IS NULL OR M.MovieType NOT IN ('BL', 'GL')) AND NOT EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63)) ";


        String seriesWhere = isBldizi

                ? "WHERE (S.IsHidden = 0 OR S.IsHidden IS NULL) AND (S.SeriesType IN ('BL', 'GL') OR S.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63))) "

                : "WHERE (S.IsHidden = 0 OR S.IsHidden IS NULL) AND (S.isBl = 0 OR S.isBl IS NULL) AND (S.SeriesType IS NULL OR S.SeriesType NOT IN ('BL', 'GL')) AND NOT EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63)) ";


        String moviesSql = """
                
                SELECT TOP 6 M.ID, M.name, ISNULL(V.WeeklyViews, 0) as weeklyViewCount
                
                FROM [WhoDatIdols].[dbo].[Movie] M
                
                LEFT JOIN (
                
                    SELECT ContentId, COUNT(*) as WeeklyViews
                
                    FROM [dbo].[ContentViewLog]
                
                    WHERE [ViewedAt] >= DATEADD(day, -7, GETDATE())
                
                    GROUP BY ContentId
                
                ) V ON M.ID = V.ContentId
                
                """ + moviesWhere + """
                
                ORDER BY ISNULL(V.WeeklyViews, 0) DESC, M.viewCount DESC, M.name
                
                """;


        String seriesSql = """
                
                SELECT TOP 6 S.ID, S.name, ISNULL(V.WeeklyViews, 0) as weeklyViewCount
                
                FROM Series S
                
                LEFT JOIN (
                
                    SELECT SeriesId, COUNT(*) as WeeklyViews
                
                    FROM (
                
                        SELECT E.SeriesId
                
                        FROM Episode E
                
                        JOIN [dbo].[ContentViewLog] VL ON E.ID = VL.ContentId
                
                        WHERE VL.ViewedAt >= DATEADD(day, -7, GETDATE())
                
                        UNION ALL
                
                        SELECT VL.ContentId as SeriesId
                
                        FROM [dbo].[ContentViewLog] VL
                
                        WHERE VL.ViewedAt >= DATEADD(day, -7, GETDATE())
                
                          AND EXISTS (SELECT 1 FROM Series WHERE ID = VL.ContentId)
                
                    ) Combined
                
                    GROUP BY SeriesId
                
                ) V ON S.ID = V.SeriesId
                
                """ + seriesWhere + """
                
                ORDER BY ISNULL(V.WeeklyViews, 0) DESC, S.viewCount DESC, S.name
                
                """;


        Map<String, Object> response = new HashMap<>();

        response.put("movies", jdbcTemplate.queryForList(moviesSql));

        response.put("series", jdbcTemplate.queryForList(seriesSql));

        return ResponseEntity.ok(response);

    }


    @GetMapping("/click-stats")
    public ResponseEntity<Map<String, Object>> getClickStats(
            @RequestParam(value = "platform", defaultValue = "whodatidols") String platform) {
        boolean isBldizi = "bldizi".equalsIgnoreCase(platform);
        boolean isAll = "all".equalsIgnoreCase(platform);

        String upcomingWhere = isAll ? "" : (isBldizi
                ? """
                  WHERE (U.Genre IN ('BL', 'GL') OR U.isBl = 1
                         OR EXISTS (SELECT 1 FROM Series S WHERE S.ID = U.ReferenceId AND (S.SeriesType IN ('BL', 'GL') OR S.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63))))
                         OR EXISTS (SELECT 1 FROM Movie M WHERE M.ID = U.ReferenceId AND (M.MovieType IN ('BL', 'GL') OR M.isBl = 1 OR EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63)))))
                  """
                : """
                  WHERE (U.Genre IS NULL OR U.Genre NOT IN ('BL', 'GL')) AND (U.isBl = 0 OR U.isBl IS NULL)
                    AND NOT EXISTS (SELECT 1 FROM Series S WHERE S.ID = U.ReferenceId AND (S.SeriesType IN ('BL', 'GL') OR S.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63))))
                    AND NOT EXISTS (SELECT 1 FROM Movie M WHERE M.ID = U.ReferenceId AND (M.MovieType IN ('BL', 'GL') OR M.isBl = 1 OR EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63))))
                  """);

        String upcomingSql = """
                SELECT
                    U.ID,
                    U.Name,
                    COALESCE(NULLIF(U.Slug, ''), LOWER(REPLACE(REPLACE(U.Name, ' ', '-'), '''', ''))) AS Slug,
                    U.[Type],
                    U.[Datetime],
                    ISNULL(U.clickCount, 0) AS clickCount,
                    ISNULL(CL.WeeklyClicks, 0) AS weeklyClickCount,
                    ISNULL(CL.TodayClicks, 0) AS todayClickCount
                FROM Upcoming U
                LEFT JOIN (
                    SELECT
                        ContentId,
                        SUM(CASE WHEN ClickedAt >= DATEADD(day, -7, GETDATE()) THEN 1 ELSE 0 END) AS WeeklyClicks,
                        SUM(CASE WHEN ClickedAt >= DATEADD(day, -1, GETDATE()) THEN 1 ELSE 0 END) AS TodayClicks
                    FROM [dbo].[ContentClickLog]
                    WHERE ContentType = 'Upcoming'
                    GROUP BY ContentId
                ) CL ON U.ID = CL.ContentId
                """ + upcomingWhere + """
                ORDER BY ISNULL(CL.WeeklyClicks, 0) DESC, ISNULL(U.clickCount, 0) DESC, U.[Datetime], U.Name
                """;

        String seriesWhere = isAll ? "WHERE (S.IsHidden = 0 OR S.IsHidden IS NULL) " : (isBldizi
                ? "WHERE (S.IsHidden = 0 OR S.IsHidden IS NULL) AND (S.SeriesType IN ('BL', 'GL') OR S.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63))) "
                : "WHERE (S.IsHidden = 0 OR S.IsHidden IS NULL) AND (S.isBl = 0 OR S.isBl IS NULL) AND (S.SeriesType IS NULL OR S.SeriesType NOT IN ('BL', 'GL')) AND NOT EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63)) ");

        String newSeriesSql = """
                SELECT TOP 30
                    S.ID,
                    S.Name,
                    S.slug AS Slug,
                    ISNULL(S.SeriesType, 'Dizi') AS SeriesType,
                    S.uploadDate,
                    ISNULL(S.clickCount, 0) AS clickCount,
                    ISNULL(CL.WeeklyClicks, 0) AS weeklyClickCount,
                    ISNULL(CL.SectionClicks, 0) AS sectionClickCount,
                    ISNULL(S.viewCount, 0) AS viewCount
                FROM Series S
                LEFT JOIN (
                    SELECT
                        ContentId,
                        SUM(CASE WHEN ClickedAt >= DATEADD(day, -7, GETDATE()) THEN 1 ELSE 0 END) AS WeeklyClicks,
                        SUM(CASE WHEN Source IN ('new_series', 'new_programs') THEN 1 ELSE 0 END) AS SectionClicks
                    FROM [dbo].[ContentClickLog]
                    WHERE ContentType = 'Series'
                    GROUP BY ContentId
                ) CL ON S.ID = CL.ContentId
                """ + seriesWhere + """
                ORDER BY S.uploadDate DESC, ISNULL(S.clickCount, 0) DESC
                """;

        String moviesWhere = isAll ? "WHERE (M.IsHidden = 0 OR M.IsHidden IS NULL) " : (isBldizi
                ? "WHERE (M.IsHidden = 0 OR M.IsHidden IS NULL) AND (M.MovieType IN ('BL', 'GL') OR M.isBl = 1 OR EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63))) "
                : "WHERE (M.IsHidden = 0 OR M.IsHidden IS NULL) AND (M.isBl = 0 OR M.isBl IS NULL) AND (M.MovieType IS NULL OR M.MovieType NOT IN ('BL', 'GL')) AND NOT EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63)) ");

        String newMoviesSql = """
                SELECT TOP 30
                    M.ID,
                    M.Name,
                    M.slug AS Slug,
                    M.uploadDate,
                    ISNULL(M.clickCount, 0) AS clickCount,
                    ISNULL(CL.WeeklyClicks, 0) AS weeklyClickCount,
                    ISNULL(CL.SectionClicks, 0) AS sectionClickCount,
                    ISNULL(M.viewCount, 0) AS viewCount
                FROM Movie M
                LEFT JOIN (
                    SELECT
                        ContentId,
                        SUM(CASE WHEN ClickedAt >= DATEADD(day, -7, GETDATE()) THEN 1 ELSE 0 END) AS WeeklyClicks,
                        SUM(CASE WHEN Source = 'new_movies' THEN 1 ELSE 0 END) AS SectionClicks
                    FROM [dbo].[ContentClickLog]
                    WHERE ContentType = 'Movie'
                    GROUP BY ContentId
                ) CL ON M.ID = CL.ContentId
                """ + moviesWhere + """
                ORDER BY M.uploadDate DESC, ISNULL(M.clickCount, 0) DESC
                """;

        Map<String, Object> response = new HashMap<>();
        response.put("upcoming", jdbcTemplate.queryForList(upcomingSql));
        response.put("newSeries", jdbcTemplate.queryForList(newSeriesSql));
        response.put("newMovies", jdbcTemplate.queryForList(newMoviesSql));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/view-stats")
    public ResponseEntity<List<Map<String, Object>>> getViewStats(
            @RequestParam(value = "platform", defaultValue = "whodatidols") String platform) {

        boolean isBldizi = "bldizi".equalsIgnoreCase(platform);
        boolean isAll = "all".equalsIgnoreCase(platform);

        String moviesWhere = isAll ? "" : (isBldizi
                ? "WHERE (M.MovieType IN ('BL', 'GL') OR M.isBl = 1 OR EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63))) "
                : "WHERE (M.isBl = 0 OR M.isBl IS NULL) AND (M.MovieType IS NULL OR M.MovieType NOT IN ('BL', 'GL')) AND NOT EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63)) ");

        String seriesWhere = isAll ? "" : (isBldizi
                ? "WHERE (S.SeriesType IN ('BL', 'GL') OR S.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63))) "
                : "WHERE (S.isBl = 0 OR S.isBl IS NULL) AND (S.SeriesType IS NULL OR S.SeriesType NOT IN ('BL', 'GL')) AND NOT EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63)) ");

        String upcomingWhere = isAll ? "" : (isBldizi
                ? "WHERE (U.Genre IN ('BL', 'GL') OR U.isBl = 1 OR EXISTS (SELECT 1 FROM Series S2 WHERE S2.ID = U.ReferenceId AND (S2.SeriesType IN ('BL', 'GL') OR S2.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S2.ID AND SC.CategoryID IN (52, 63)))) OR EXISTS (SELECT 1 FROM Movie M2 WHERE M2.ID = U.ReferenceId AND (M2.MovieType IN ('BL', 'GL') OR M2.isBl = 1 OR EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M2.ID AND MC.CategoryID IN (52, 63))))) "
                : "WHERE (U.Genre IS NULL OR U.Genre NOT IN ('BL', 'GL')) AND (U.isBl = 0 OR U.isBl IS NULL) AND NOT EXISTS (SELECT 1 FROM Series S2 WHERE S2.ID = U.ReferenceId AND (S2.SeriesType IN ('BL', 'GL') OR S2.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S2.ID AND SC.CategoryID IN (52, 63)))) AND NOT EXISTS (SELECT 1 FROM Movie M2 WHERE M2.ID = U.ReferenceId AND (M2.MovieType IN ('BL', 'GL') OR M2.isBl = 1 OR EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M2.ID AND MC.CategoryID IN (52, 63)))) ");

        String sql = """
                SELECT M.ID, M.Name, 'Movie' as Type, M.viewCount, ISNULL(V.WeeklyViews, 0) as weeklyViewCount,
                       ISNULL(M.clickCount, 0) as clickCount, ISNULL(CL.WeeklyClicks, 0) as weeklyClickCount
                FROM Movie M
                LEFT JOIN (
                    SELECT ContentId, COUNT(*) as WeeklyViews
                    FROM [dbo].[ContentViewLog]
                    WHERE [ViewedAt] >= DATEADD(day, -7, GETDATE())
                    GROUP BY ContentId
                ) V ON M.ID = V.ContentId
                LEFT JOIN (
                    SELECT ContentId, COUNT(*) as WeeklyClicks
                    FROM [dbo].[ContentClickLog]
                    WHERE ContentType = 'Movie' AND [ClickedAt] >= DATEADD(day, -7, GETDATE())
                    GROUP BY ContentId
                ) CL ON M.ID = CL.ContentId
                """ + moviesWhere + """
                UNION ALL
                SELECT S.ID, S.Name, 'SoapOpera' as Type, S.viewCount, ISNULL(V.WeeklyViews, 0) as weeklyViewCount,
                       ISNULL(S.clickCount, 0) as clickCount, ISNULL(CL.WeeklyClicks, 0) as weeklyClickCount
                FROM Series S
                LEFT JOIN (
                    SELECT SeriesId, COUNT(*) as WeeklyViews
                    FROM (
                        SELECT E.SeriesId
                        FROM Episode E
                        JOIN [dbo].[ContentViewLog] VL ON E.ID = VL.ContentId
                        WHERE VL.ViewedAt >= DATEADD(day, -7, GETDATE())
                        UNION ALL
                        SELECT VL.ContentId as SeriesId
                        FROM [dbo].[ContentViewLog] VL
                        WHERE VL.ViewedAt >= DATEADD(day, -7, GETDATE())
                          AND EXISTS (SELECT 1 FROM Series WHERE ID = VL.ContentId)
                    ) Combined
                    GROUP BY SeriesId
                ) V ON S.ID = V.SeriesId
                LEFT JOIN (
                    SELECT ContentId, COUNT(*) as WeeklyClicks
                    FROM [dbo].[ContentClickLog]
                    WHERE ContentType = 'Series' AND [ClickedAt] >= DATEADD(day, -7, GETDATE())
                    GROUP BY ContentId
                ) CL ON S.ID = CL.ContentId
                """ + seriesWhere + """
                UNION ALL
                SELECT U.ID, U.Name, 'Upcoming' as Type, 0 as viewCount, 0 as weeklyViewCount,
                       ISNULL(U.clickCount, 0) as clickCount, ISNULL(CL.WeeklyClicks, 0) as weeklyClickCount
                FROM Upcoming U
                LEFT JOIN (
                    SELECT ContentId, COUNT(*) as WeeklyClicks
                    FROM [dbo].[ContentClickLog]
                    WHERE ContentType = 'Upcoming' AND [ClickedAt] >= DATEADD(day, -7, GETDATE())
                    GROUP BY ContentId
                ) CL ON U.ID = CL.ContentId
                """ + upcomingWhere + """
                ORDER BY weeklyViewCount DESC, weeklyClickCount DESC, viewCount DESC, clickCount DESC, Name
                """;

        return ResponseEntity.ok(jdbcTemplate.queryForList(sql));
    }

    @Caching(evict = {
            @CacheEvict(value = "weeklyBestMovies", allEntries = true),
            @CacheEvict(value = "weeklyBestSeries", allEntries = true)
    })
    @PostMapping("/update-view-count")
    public ResponseEntity<String> updateViewCount(
            @RequestParam("id") UUID id,
            @RequestParam("type") String type,
            @RequestParam("count") int count) {
        try {
            if ("Upcoming".equalsIgnoreCase(type)) {
                jdbcTemplate.update("UPDATE Upcoming SET clickCount = ? WHERE ID = ?", count, id.toString());
                return ResponseEntity.ok("Tıklanma sayısı güncellendi.");
            }
            String tableName = "Movie".equalsIgnoreCase(type) ? "Movie" : "Series";
            jdbcTemplate.update("UPDATE " + tableName + " SET viewCount = ? WHERE ID = ?", count, id.toString());
            return ResponseEntity.ok("İzlenme sayısı güncellendi.");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Güncelleme hatası: " + e.getMessage());
        }
    }


    @GetMapping("/users")


    public ResponseEntity<List<Person>> getAllUsers() {


        return ResponseEntity.ok(personRepository.findAllUsers());


    }


    @PostMapping("/ban-user")


    public ResponseEntity<String> toggleBanUser(


            @RequestParam("userId") UUID userId,


            @RequestParam("ban") boolean ban,


            @RequestParam(value = "reason", required = false) String reason) {


        try {


            personRepository.toggleUserBanStatus(userId, ban, reason);


            return ResponseEntity.ok(ban ? "Kullanıcı banlandı." : "Kullanıcı banı kaldırıldı.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @RequestMapping(value = "/delete-user", method = {RequestMethod.DELETE, RequestMethod.POST})

    public ResponseEntity<String> deleteUser(@RequestParam("userId") UUID userId) {

        try {

            personRepository.deleteUser(userId);

            return ResponseEntity.ok("Kullanıcı silinen hesaplar arşivine taşındı.");

        } catch (Exception e) {

            return ResponseEntity.status(500).body("Hata: " + e.getMessage());

        }

    }

    @GetMapping("/deleted-users")
    public ResponseEntity<List<com.ses.whodatidols.model.DeletedAccount>> getDeletedUsers() {
        return ResponseEntity.ok(personRepository.findAllDeletedAccounts());
    }

    @PostMapping("/restore-user")
    public ResponseEntity<Map<String, Object>> restoreUser(
            @RequestParam("userId") UUID userId,
            Authentication authentication) {
        String restoredBy = (authentication != null && authentication.getName() != null)
                ? authentication.getName()
                : "ADMIN";
        try {
            Map<String, Object> result = personRepository.adminRestoreAccount(userId, restoredBy);
            if (Boolean.TRUE.equals(result.get("success"))) {
                return ResponseEntity.ok(result);
            }
            return ResponseEntity.badRequest().body(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Hata: " + e.getMessage()));
        }
    }


    @GetMapping("/me")

    public ResponseEntity<Map<String, Object>> getCurrentUser(Authentication authentication) {

        if (authentication == null)

            return ResponseEntity.status(401).build();


        Map<String, Object> user = new HashMap<>();

        String authName = authentication.getName();

        user.put("username", authName);

        user.put("roles", authentication.getAuthorities().stream()

                .map(GrantedAuthority::getAuthority)

                .collect(Collectors.toList()));


        try {

            personRepository.findByNicknameOrEmail(authName).ifPresent(p -> {

                user.put("nickname", p.getNickname());

                user.put("name", p.getName());

                user.put("surname", p.getSurname());

                String fullName = "";

                if (p.getName() != null && !p.getName().isBlank()) {

                    fullName += p.getName().trim();

                }

                if (p.getSurname() != null && !p.getSurname().isBlank()) {

                    fullName += (fullName.isEmpty() ? "" : " ") + p.getSurname().trim();

                }

                user.put("fullName", fullName);

                String display = !fullName.isEmpty() ? fullName : (p.getNickname() != null ? p.getNickname() : authName);

                user.put("displayName", display);

            });

        } catch (Exception ignored) {

        }


        if (!user.containsKey("displayName")) {

            user.put("displayName", authName);

        }


        return ResponseEntity.ok(user);

    }


    @PostMapping("/update-role")


    public ResponseEntity<String> updateUserRole(


            @RequestParam("userId") UUID userId,


            @RequestParam("role") String role) {


        try {


            personRepository.updateUserRole(userId, role);


            return ResponseEntity.ok("Kullanıcı rolü güncellendi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @GetMapping("/comment-moderation/pending")


    public ResponseEntity<List<CommentViewModel>> getPendingComments() {


        try {


            return ResponseEntity.ok(commentRepository.getPendingComments());


        } catch (Exception e) {


            return ResponseEntity.status(500).build();


        }


    }


    @GetMapping("/comment-moderation/approved")


    public ResponseEntity<List<CommentViewModel>> getApprovedComments() {


        try {


            return ResponseEntity.ok(commentRepository.getApprovedComments());


        } catch (Exception e) {


            return ResponseEntity.status(500).build();


        }


    }


    @PostMapping("/comment-moderation/reassign")
    public ResponseEntity<Map<String, Object>> reassignOrphanComments(
            @RequestParam(value = "fromContentId", required = false) UUID fromContentId,
            @RequestParam(value = "commentId", required = false) UUID commentId,
            @RequestParam("toContentId") UUID toContentId) {
        try {
            int moved;
            if (commentId != null) {
                moved = commentRepository.reassignSingleComment(commentId, toContentId);
            } else if (fromContentId != null) {
                moved = commentRepository.migrateComments(fromContentId, toContentId);
            } else {
                return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "fromContentId veya commentId gerekli."));
            }
            return ResponseEntity.ok(Map.of("ok", true, "moved", moved));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("ok", false, "message", e.getMessage() != null ? e.getMessage() : "Taşıma hatası"));
        }
    }


    @GetMapping("/comment-moderation/search-targets")
    public ResponseEntity<List<Map<String, Object>>> searchReassignTargets(
            @RequestParam(value = "q", defaultValue = "") String q,
            @RequestParam(value = "type", defaultValue = "all") String type) {
        try {
            String term = q == null ? "" : q.trim();
            String like = "%" + term + "%";
            String t = type == null ? "all" : type.trim().toLowerCase();
            List<Map<String, Object>> results = new java.util.ArrayList<>();

            if ("all".equals(t) || "series".equals(t)) {
                String sql = term.isEmpty()
                        ? "SELECT TOP 15 CAST(ID AS VARCHAR(36)) AS id, 'series' AS type, Name AS title, COALESCE(CAST(Language AS NVARCHAR(50)), N'') AS subtitle, (SELECT COUNT(*) FROM Episode ep WHERE ep.SeriesId = Series.ID) AS episodeCount FROM Series ORDER BY UploadDate DESC"
                        : "SELECT TOP 15 CAST(ID AS VARCHAR(36)) AS id, 'series' AS type, Name AS title, COALESCE(CAST(Language AS NVARCHAR(50)), N'') AS subtitle, (SELECT COUNT(*) FROM Episode ep WHERE ep.SeriesId = Series.ID) AS episodeCount FROM Series WHERE Name LIKE ? OR Slug LIKE ? ORDER BY Name ASC";
                results.addAll(term.isEmpty() ? jdbcTemplate.queryForList(sql) : jdbcTemplate.queryForList(sql, like, like));
            }
            if ("all".equals(t) || "movie".equals(t)) {
                String sql = term.isEmpty()
                        ? "SELECT TOP 15 CAST(ID AS VARCHAR(36)) AS id, 'movie' AS type, Name AS title, COALESCE(CAST(ReleaseYear AS NVARCHAR(10)), N'') AS subtitle, 0 AS episodeCount FROM Movie ORDER BY UploadDate DESC"
                        : "SELECT TOP 15 CAST(ID AS VARCHAR(36)) AS id, 'movie' AS type, Name AS title, COALESCE(CAST(ReleaseYear AS NVARCHAR(10)), N'') AS subtitle, 0 AS episodeCount FROM Movie WHERE Name LIKE ? OR Slug LIKE ? ORDER BY Name ASC";
                results.addAll(term.isEmpty() ? jdbcTemplate.queryForList(sql) : jdbcTemplate.queryForList(sql, like, like));
            }
            if ("episode".equals(t)) {
                String sql = term.isEmpty()
                        ? "SELECT TOP 25 CAST(e.ID AS VARCHAR(36)) AS id, 'episode' AS type, COALESCE(s.Name, e.name, N'Bölüm') + N' • S' + CAST(e.SeasonNumber AS NVARCHAR(10)) + N'E' + CAST(e.EpisodeNumber AS NVARCHAR(10)) AS title, N'Bölüm' AS subtitle, 0 AS episodeCount FROM Episode e LEFT JOIN Series s ON s.ID = e.SeriesId ORDER BY e.UploadDate DESC"
                        : "SELECT TOP 30 CAST(e.ID AS VARCHAR(36)) AS id, 'episode' AS type, COALESCE(s.Name, e.name, N'Bölüm') + N' • S' + CAST(e.SeasonNumber AS NVARCHAR(10)) + N'E' + CAST(e.EpisodeNumber AS NVARCHAR(10)) AS title, N'Bölüm' AS subtitle, 0 AS episodeCount FROM Episode e LEFT JOIN Series s ON s.ID = e.SeriesId WHERE s.Name LIKE ? OR e.name LIKE ? OR e.Slug LIKE ? ORDER BY s.Name ASC, e.SeasonNumber ASC, e.EpisodeNumber ASC";
                results.addAll(term.isEmpty() ? jdbcTemplate.queryForList(sql) : jdbcTemplate.queryForList(sql, like, like, like));
            }
            return ResponseEntity.ok(results);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(List.of());
        }
    }


    @DeleteMapping("/comment-moderation/orphan-group")
    public ResponseEntity<Map<String, Object>> deleteOrphanCommentGroup(
            @RequestParam("contentId") UUID contentId) {
        try {
            int deleted = commentRepository.deleteOrphanCommentsByContentId(contentId);
            return ResponseEntity.ok(Map.of("ok", true, "deleted", deleted));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("ok", false, "message", e.getMessage() != null ? e.getMessage() : "Silme hatası"));
        }
    }


    @PostMapping("/comment-moderation/approve")


    public ResponseEntity<String> approveComment(@RequestParam("commentId") UUID commentId) {


        try {


            commentRepository.approveComment(commentId);

            if (webPushOutboxService != null) {

                webPushOutboxService.enqueueCommentReplyNotification(commentId);

            }

            if (commentReplyNotificationService != null) {
                commentReplyNotificationService.notifyInSiteAndRealtime(commentId);
            }

            if (badgeService != null) {
                try {
                    UUID authorId = commentRepository.getCommentAuthorId(commentId);
                    if (authorId != null) {
                        badgeService.evaluateUserBadges(authorId);
                    }
                } catch (Exception ignored) {}
            }


            return ResponseEntity.ok("Yorum onaylandı.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }

    @PostMapping("/comment-moderation/run-batch")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runCommentModerationBatch() {
        try {
            if (commentModerationService == null) {
                return ResponseEntity.status(503).body(Map.of(
                        "success", false,
                        "message", "Moderasyon servisi aktif değil."
                ));
            }
            int processed = commentModerationService.triggerManualBatchScan();
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "processedCount", processed,
                    "message", processed > 0
                            ? processed + " yorum Gemini 3.5 Flash-Lite ile tarandı."
                            : "AI incelemesi bekleyen yorum bulunamadı."
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "message", "Tarama hatası: " + e.getMessage()
            ));
        }
    }

    @PostMapping("/comment-moderation/reply")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> replyToComment(
            @RequestBody(required = false) Map<String, Object> body,
            Authentication authentication,
            @CookieValue(value = "wdiAuth", required = false) String cookie) {
        if (body == null) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "İstek gövdesi boş olamaz."
            ));
        }

        UUID parentId;
        try {
            Object rawParentId = body.get("parentId");
            if (rawParentId == null) throw new IllegalArgumentException();
            parentId = UUID.fromString(rawParentId.toString().trim());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Geçersiz yorum kimliği."
            ));
        }

        String rawText = body.get("text") != null ? body.get("text").toString() : "";
        String trimmedText = rawText.trim();
        if (trimmedText.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Yanıt metni boş olamaz."
            ));
        }
        if (trimmedText.length() > 2000) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Yanıt en fazla 2000 karakter olabilir."
            ));
        }

        boolean spoiler = Boolean.TRUE.equals(body.get("spoiler"));
        boolean approveParent = body.get("approveParent") == null || Boolean.TRUE.equals(body.get("approveParent"));

        try {
            Map<String, Object> parentSummary = commentRepository.findCommentSummary(parentId);
            if (parentSummary == null || parentSummary.isEmpty()) {
                return ResponseEntity.status(404).body(Map.of(
                        "success", false,
                        "message", "Yanıtlanacak yorum bulunamadı."
                ));
            }

            Object rawContentId = parentSummary.get("ContentId");
            UUID contentId = rawContentId != null ? UUID.fromString(rawContentId.toString()) : null;
            if (contentId == null) {
                return ResponseEntity.status(400).body(Map.of(
                        "success", false,
                        "message", "Yorumun bağlı olduğu içerik bulunamadı."
                ));
            }

            Object approvedObj = parentSummary.get("IsApproved");
            boolean wasApproved = Boolean.TRUE.equals(approvedObj)
                    || (approvedObj instanceof Number n && n.intValue() == 1);
            boolean approvedNow = false;

            if (approveParent && !wasApproved) {
                commentRepository.approveComment(parentId);
                approvedNow = true;
                if (webPushOutboxService != null) {
                    webPushOutboxService.enqueueCommentReplyNotification(parentId);
                }
                if (commentReplyNotificationService != null) {
                    commentReplyNotificationService.notifyInSiteAndRealtime(parentId);
                }
                if (badgeService != null && parentSummary.get("UserId") != null) {
                    try {
                        UUID parentAuthorId = UUID.fromString(parentSummary.get("UserId").toString());
                        badgeService.evaluateUserBadges(parentAuthorId);
                    } catch (Exception ignored) {}
                }
            }

            Person responder = resolveAdminResponder(authentication, cookie);
            UUID responderId = responder != null ? responder.getId() : null;
            String responderNickname = (responder != null && responder.getNickname() != null && !responder.getNickname().isBlank())
                    ? responder.getNickname()
                    : "Admin";

            UUID replyId = commentRepository.addAdminReply(
                    contentId, responderId, responderNickname, trimmedText, spoiler, parentId);

            if (webPushOutboxService != null) {
                webPushOutboxService.enqueueCommentReplyNotification(replyId);
            }
            if (commentReplyNotificationService != null) {
                commentReplyNotificationService.notifyInSiteAndRealtime(replyId);
            }
            if (badgeService != null && responderId != null) {
                try {
                    badgeService.evaluateUserBadges(responderId);
                } catch (Exception ignored) {}
            }

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "replyId", replyId.toString(),
                    "replierNickname", responderNickname,
                    "approvedParent", approvedNow
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "message", "Yanıt gönderilirken hata: " + e.getMessage()
            ));
        }
    }

    private Person resolveAdminResponder(Authentication authentication, String cookie) {
        if (authentication != null && authentication.getName() != null
                && !"admin".equalsIgnoreCase(authentication.getName().trim())) {
            java.util.Optional<Person> authUser = personRepository.findByNicknameOrEmail(authentication.getName().trim());
            if (authUser.isPresent() && !authUser.get().isBanned()) {
                return authUser.get();
            }
        }
        if (cookie != null && !cookie.isBlank()) {
            try {
                UUID uid = personRepository.findUserIdByCookie(cookie.trim());
                if (uid != null) {
                    java.util.Optional<Person> cookieUser = personRepository.findById(uid);
                    if (cookieUser.isPresent() && !cookieUser.get().isBanned()) {
                        return cookieUser.get();
                    }
                }
            } catch (Exception ignored) {}
        }
        java.util.Optional<Person> adminUser = personRepository.findByNicknameOrEmail("admin");
        if (adminUser.isPresent() && !adminUser.get().isBanned()) {
            return adminUser.get();
        }
        return personRepository.findPrimaryStaffAccount().orElse(null);
    }


    @PostMapping("/translate")


    public ResponseEntity<String> translate(@RequestParam("text") String text) {


        try {


            return ResponseEntity.ok(translationService.translateToTurkish(text));


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Çeviri hatası: " + e.getMessage());


        }


    }


    @DeleteMapping("/comment-moderation/reject")


    public ResponseEntity<String> rejectComment(@RequestParam("commentId") UUID commentId) {


        try {


            commentRepository.rejectComment(commentId);


            return ResponseEntity.ok("Yorum reddedildi/silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @GetMapping("/feedbacks")


    public ResponseEntity<List<Map<String, Object>>> getAllFeedbacks() {


        try {


            return ResponseEntity.ok(feedbackRepository.getAllFeedbacks());


        } catch (Exception e) {


            return ResponseEntity.status(500).build();


        }


    }


    @DeleteMapping("/delete-feedback")


    public ResponseEntity<String> deleteFeedback(@RequestParam("id") UUID id) {


        try {


            feedbackRepository.deleteFeedback(id);


            return ResponseEntity.ok("Geri bildirim silindi.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @GetMapping("/stats/storage")


    public ResponseEntity<List<Map<String, Object>>> getStorageStats() {


        try {


            List<Map<String, Object>> storageList = new java.util.ArrayList<>();


            Path currentPath = Paths.get(".").toAbsolutePath();


            java.nio.file.FileStore appStore = Files.getFileStore(currentPath);


            for (java.nio.file.FileStore store : java.nio.file.FileSystems.getDefault().getFileStores()) {


                // Only show the store where the app is located


                if (!store.equals(appStore)) {


                    continue;


                }


                long totalSpace = store.getTotalSpace();


                if (totalSpace <= 0)


                    continue;


                long unallocatedSpace = store.getUnallocatedSpace();


                long usedSpace = totalSpace - unallocatedSpace;


                Map<String, Object> stats = new HashMap<>();


                stats.put("name", "Ana Depolama");


                stats.put("description", store.toString());


                stats.put("total", formatBytes(totalSpace));


                stats.put("used", formatBytes(usedSpace));


                stats.put("free", formatBytes(unallocatedSpace));


                stats.put("percentUsed", (int) ((double) usedSpace / totalSpace * 100));


                storageList.add(stats);


            }


            return ResponseEntity.ok(storageList);


        } catch (Exception e) {


            e.printStackTrace();


            return ResponseEntity.status(500).build();


        }


    }


    private String formatBytes(long bytes) {


        if (bytes < 1024)


            return bytes + " B";


        int exp = (int) (Math.log(bytes) / Math.log(1024));


        char pre = "KMGTPE".charAt(exp - 1);


        return String.format("%.1f %sB", bytes / Math.pow(1024, exp), pre);


    }


    @GetMapping("/security/violations")


    public ResponseEntity<List<SecurityViolation>> getSecurityViolations() {


        return ResponseEntity.ok(securityViolationRepository.findAllByOrderByTimestampDesc());


    }


    @DeleteMapping("/security/violations/{id}")


    public ResponseEntity<Void> deleteSecurityViolation(@PathVariable("id") Long id) {


        securityViolationRepository.deleteById(id);


        return ResponseEntity.ok().build();


    }


    @PostMapping("/security/violations/bulk-delete")


    public ResponseEntity<Void> deleteSecurityViolationsBulk(@RequestBody List<Long> ids) {


        securityViolationRepository.deleteByIds(ids);


        return ResponseEntity.ok().build();


    }


    @PostMapping("/security/ban")


    public ResponseEntity<Void> banIp(@RequestParam("ip") String ip,


                                      @RequestParam(value = "reason", required = false) String reason) {


        bannedIpRepository.save(ip, reason != null ? reason : "Security Violation");


        securityViolationRepository.deleteByIp(ip);


        return ResponseEntity.ok().build();


    }


    @GetMapping("/security/banned-ips")


    public ResponseEntity<List<BannedIp>> getBannedIps() {


        return ResponseEntity.ok(bannedIpRepository.findAll());


    }


    @DeleteMapping("/security/banned-ips/{ip:.+}")


    public ResponseEntity<Void> unbanIp(@PathVariable("ip") String ip) {


        bannedIpRepository.deleteByIp(ip);


        return ResponseEntity.ok().build();


    }


    // MESSAGE MONITORING


    @GetMapping("/messages/conversations")


    public ResponseEntity<List<com.ses.whodatidols.model.Message>> getAllConversations() {


        return ResponseEntity.ok(messageRepository.getAllConversations());


    }


    @GetMapping("/messages/history/{u1}/{u2}")


    public ResponseEntity<List<com.ses.whodatidols.model.Message>> getAdminChatHistory(@PathVariable("u1") UUID u1,


                                                                                       @PathVariable("u2") UUID u2) {


        return ResponseEntity.ok(messageRepository.getChatHistoryForAdmin(u1, u2));


    }

    @GetMapping("/messages/deleted-conversations")
    public ResponseEntity<List<Map<String, Object>>> getDeletedConversations() {
        return ResponseEntity.ok(messageRepository.getDeletedConversations());
    }

    @GetMapping("/messages/deleted-history/{u1}/{u2}")
    public ResponseEntity<List<Map<String, Object>>> getDeletedChatHistory(
            @PathVariable("u1") UUID u1,
            @PathVariable("u2") UUID u2,
            @RequestParam(value = "deletedBy", defaultValue = "") String deletedBy,
            @RequestParam(value = "scope", defaultValue = "") String scope) {
        return ResponseEntity.ok(messageRepository.getDeletedChatHistory(u1, u2, deletedBy, scope));
    }


    // USER REPORTS


    @GetMapping("/reports")


    public ResponseEntity<List<java.util.Map<String, Object>>> getAllReports() {


        return ResponseEntity.ok(messageRepository.getAllReports());


    }


    @PostMapping("/reports/{id}/resolve")


    public ResponseEntity<Void> resolveReport(@PathVariable("id") UUID id) {


        messageRepository.resolveReport(id);


        return ResponseEntity.ok().build();


    }


    // SYSTEM SETTINGS


    @GetMapping("/settings/maintenance")

    public ResponseEntity<Map<String, Object>> getMaintenanceMode() {

        return ResponseEntity.ok(Map.of(

                "wdi", systemSettingRepository.isMaintenanceModeWdi(),

                "bldizi", systemSettingRepository.isMaintenanceModeBlDizi(),

                "maintenanceMode", systemSettingRepository.isMaintenanceModeWdi()

        ));

    }


    @PostMapping("/settings/maintenance")

    public ResponseEntity<String> setMaintenanceMode(

            @RequestParam(value = "site", defaultValue = "wdi") String site,

            @RequestParam("active") boolean active) {

        try {

            if ("bldizi".equalsIgnoreCase(site)) {

                systemSettingRepository.setMaintenanceModeBlDizi(active);

                return ResponseEntity.ok(active ? "BLD (bldizi.com) bakım modu AKTİF edildi." : "BLD (bldizi.com) bakım modu KAPATILDI.");

            } else {

                systemSettingRepository.setMaintenanceModeWdi(active);

                return ResponseEntity.ok(active ? "Who Dat Idols (whodatidols.com) bakım modu AKTİF edildi." : "Who Dat Idols (whodatidols.com) bakım modu KAPATILDI.");

            }

        } catch (Exception e) {

            return ResponseEntity.status(500).body("Hata: " + e.getMessage());

        }

    }


    @GetMapping("/settings/registration")


    public ResponseEntity<Map<String, Boolean>> getRegistrationStatus() {


        return ResponseEntity.ok(Map.of("registrationEnabled", systemSettingRepository.isRegistrationEnabled()));


    }


    @PostMapping("/settings/registration")


    public ResponseEntity<String> setRegistrationStatus(@RequestParam("active") boolean active) {


        try {


            systemSettingRepository.setRegistrationEnabled(active);


            return ResponseEntity.ok(active ? "Yeni üye alımı AÇILDI." : "Yeni üye alımı KAPATILDI.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @GetMapping("/settings/main-source")


    public ResponseEntity<Map<String, Boolean>> getMainSourceStatus() {


        return ResponseEntity.ok(Map.of("mainSourceEnabled", systemSettingRepository.isMainVideoSourceEnabled()));


    }


    @PostMapping("/settings/main-source")


    public ResponseEntity<String> setMainSourceStatus(@RequestParam("active") boolean active) {


        try {


            systemSettingRepository.setMainVideoSourceEnabled(active);


            return ResponseEntity.ok(active ? "Ana video kaynağı ETKİNLEŞTİRİLDİ." : "Ana video kaynağı DEVRE DIŞI bırakıldı.");


        } catch (Exception e) {


            return ResponseEntity.status(500).body("Hata: " + e.getMessage());


        }


    }


    @GetMapping({"/settings/ads", "/settings/ad-formats"})

    public ResponseEntity<Map<String, Object>> getAdminAdSettings() {

        return ResponseEntity.ok(systemSettingRepository.getAdSettings());

    }


    @PostMapping({"/settings/ads", "/settings/ad-formats"})

    public ResponseEntity<String> updateAdminAdSettings(@RequestBody Map<String, Object> payload) {

        try {

            if (payload.containsKey("videoAds")) {

                systemSettingRepository.setAdVideoEnabled(Boolean.parseBoolean(String.valueOf(payload.get("videoAds"))));

            }

            if (payload.containsKey("socialBar")) {

                systemSettingRepository.setAdSocialBarEnabled(Boolean.parseBoolean(String.valueOf(payload.get("socialBar"))));

            }

            if (payload.containsKey("skyscraperAds")) {

                systemSettingRepository.setAdSkyscraperEnabled(Boolean.parseBoolean(String.valueOf(payload.get("skyscraperAds"))));

            }

            if (payload.containsKey("bannerAds")) {

                systemSettingRepository.setAdBannerEnabled(Boolean.parseBoolean(String.valueOf(payload.get("bannerAds"))));

            }

            if (payload.containsKey("supportButton")) {

                systemSettingRepository.setAdSupportBtnEnabled(Boolean.parseBoolean(String.valueOf(payload.get("supportButton"))));

            }

            if (payload.containsKey("probability")) {

                try {

                    int p = Integer.parseInt(String.valueOf(payload.get("probability")));

                    if (p >= 0 && p <= 100) {

                        systemSettingRepository.setAdProbability(p);

                    }

                } catch (Exception ignored) {
                }

            }

            return ResponseEntity.ok("Reklam ayarlar? ba?ar?yla g?ncellendi.");

        } catch (Exception e) {

            return ResponseEntity.status(500).body("Hata: " + e.getMessage());

        }

    }


    @GetMapping({"/settings/ad-probability", "/settings/commercial-probability"})

    public ResponseEntity<Map<String, Object>> getAdProbability() {

        return ResponseEntity.ok(Map.of("probability", systemSettingRepository.getAdProbability()));

    }


    @PostMapping({"/settings/ad-probability", "/settings/commercial-probability"})

    public ResponseEntity<String> setAdProbability(@RequestParam("probability") int probability) {

        try {

            if (probability < 0 || probability > 100) {

                return ResponseEntity.badRequest().body("Hata: Olasılık %0 ile %100 arasında olmalıdır.");

            }

            systemSettingRepository.setAdProbability(probability);

            return ResponseEntity.ok("Reklam çıkma olasılığı %" + probability + " olarak güncellendi.");

        } catch (Exception e) {

            return ResponseEntity.status(500).body("Hata: " + e.getMessage());

        }

    }


    private void deleteDirectory(Path path) throws IOException {

        if (Files.exists(path)) {

            try (java.util.stream.Stream<Path> stream = Files.walk(path)) {

                stream.sorted(java.util.Comparator.reverseOrder())

                        .map(Path::toFile)

                        .forEach(file -> {

                            if (!file.delete()) {

                                file.deleteOnExit();

                            }

                        });

            }

        }

    }


    @PostMapping("/sync-all-cast")

    public ResponseEntity<Map<String, Object>> syncAllCast() {

        try {

            boolean started = castSyncService.startSyncAllCastAsync();

            return ResponseEntity.ok(Map.of(

                    "status", started ? "started" : "already_running",

                    "isSyncing", true

            ));

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));

        }

    }


    @GetMapping("/sync-all-cast/progress")

    public ResponseEntity<CastSyncService.SyncProgress> getSyncAllCastProgress() {

        return ResponseEntity.ok(castSyncService.getProgress());

    }


    @PostMapping("/sync-all-cast/stop")

    public ResponseEntity<Map<String, Object>> stopSyncAllCast() {

        try {

            castSyncService.stopSync();

            return ResponseEntity.ok(Map.of("status", "stopping"));

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));

        }

    }


    @PostMapping("/sync-cast")

    public ResponseEntity<Map<String, Object>> syncCast(

            @RequestParam("id") UUID id,

            @RequestParam("type") String type) {

        try {

            if ("movie".equalsIgnoreCase(type)) {

                Movie movie = movieService.getAllMovies().stream()

                        .filter(m -> m.getId().equals(id))

                        .findFirst().orElse(null);

                if (movie != null) {

                    var cast = castSyncService.syncCastForMovie(movie);

                    return ResponseEntity.ok(Map.of("success", true, "count", cast.size()));

                }

            } else {

                Series series = seriesService.getSeriesById(id);

                if (series != null) {

                    var cast = castSyncService.syncCastForSeries(series);

                    return ResponseEntity.ok(Map.of("success", true, "count", cast.size()));

                }

            }

            return ResponseEntity.badRequest().body(Map.of("error", "İçerik bulunamadı"));

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));

        }

    }


    @GetMapping("/content-requests")

    public ResponseEntity<Map<String, Object>> getAdminContentRequests(

            @RequestParam(value = "type", defaultValue = "all") String type,

            @RequestParam(value = "status", defaultValue = "all") String status,

            @RequestParam(value = "search", required = false) String search,

            @RequestParam(value = "page", defaultValue = "1") int page,

            @RequestParam(value = "size", defaultValue = "50") int size) {

        try {

            int offset = (Math.max(1, page) - 1) * size;

            List<ContentRequest> items = contentRequestRepository.getRequestsForAdmin(type, status, search, size, offset);

            int total = contentRequestRepository.countRequestsForAdmin(type, status, search);

            int totalPages = (int) Math.ceil((double) total / size);


            Map<String, Object> resp = new HashMap<>();

            resp.put("items", items);

            resp.put("total", total);

            resp.put("totalPages", totalPages);

            resp.put("page", page);

            return ResponseEntity.ok(resp);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));

        }

    }


    @DeleteMapping("/content-requests/{id}")

    public ResponseEntity<Map<String, Object>> deleteAdminContentRequest(@PathVariable("id") UUID id) {

        try {

            boolean deleted = contentRequestRepository.deleteRequest(id);

            if (deleted) {

                return ResponseEntity.ok(Map.of("success", true, "message", "İstek başarıyla silindi."));

            } else {

                return ResponseEntity.status(404).body(Map.of("success", false, "message", "İstek bulunamadı."));

            }

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));

        }

    }


    @PostMapping("/content-requests/{id}/status")

    public ResponseEntity<Map<String, Object>> updateAdminContentRequestStatus(

            @PathVariable("id") UUID id,

            @RequestParam("status") String status) {

        try {

            boolean updated = contentRequestRepository.updateStatus(id, status);

            return ResponseEntity.ok(Map.of("success", updated));

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));

        }

    }


    // STREAM LIVE MANAGEMENT

    @GetMapping("/streamlive/list")

    public ResponseEntity<List<StreamLive>> getAdminStreamLiveList() {

        return ResponseEntity.ok(streamLiveService.getAllStreamsForAdmin());

    }


    @PostMapping(value = "/streamlive/schedule", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)

    public ResponseEntity<Map<String, Object>> scheduleStreamLive(

            @RequestParam("title") String title,

            @RequestParam(value = "description", required = false) String description,

            @RequestParam(value = "contentType", required = false, defaultValue = "Movie") String contentType,

            @RequestParam(value = "contentId", required = false) UUID contentId,

            @RequestParam("scheduledStartTime") String scheduledStartTime,

            @RequestParam(value = "durationMinutes", required = false, defaultValue = "0") int durationMinutes,

            @RequestParam(value = "platform", required = false, defaultValue = "WDI") String platform,

            @RequestParam(value = "file", required = false) MultipartFile file,

            @RequestParam(value = "fileKey", required = false) String fileKey,

            @RequestParam(value = "image", required = false) MultipartFile image,

            @RequestParam(value = "imageUrl", required = false) String imageUrl) {

        try {

            long startTimeMillis;

            if (scheduledStartTime.contains("T")) {

                startTimeMillis = java.time.LocalDateTime.parse(scheduledStartTime)

                        .atZone(java.time.ZoneId.of("Europe/Istanbul"))

                        .toInstant()

                        .toEpochMilli();

            } else {

                startTimeMillis = Long.parseLong(scheduledStartTime);

            }


            if (startTimeMillis < System.currentTimeMillis() - (2 * 60 * 1000L)) {

                return ResponseEntity.badRequest().body(Map.of(

                        "success", false,

                        "message", "Yayın başlangıç tarihi ve saati geçmiş bir zaman olamaz. Lütfen ileri bir tarih seçiniz."

                ));

            }


            file = resolveFileKey(file, fileKey);

            CreateStreamLiveRequest request = new CreateStreamLiveRequest();

            request.setTitle(title);

            request.setDescription(description);

            request.setContentType(contentType);

            request.setContentId(contentId);

            request.setScheduledStartTime(startTimeMillis);

            request.setDurationMinutes(durationMinutes);

            request.setPlatform(platform);


            StreamLive stream = streamLiveService.scheduleStream(request, file, image, imageUrl);

            return ResponseEntity.ok(Map.of("success", true, "streamId", stream.getId()));

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));

        }

    }


    @PostMapping(value = "/streamlive/schedule", consumes = MediaType.APPLICATION_JSON_VALUE)

    public ResponseEntity<Map<String, Object>> scheduleStreamLiveJson(@RequestBody CreateStreamLiveRequest request) {

        try {

            StreamLive stream = streamLiveService.scheduleStream(request);

            return ResponseEntity.ok(Map.of("success", true, "streamId", stream.getId()));

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));

        }

    }


    @GetMapping("/streamlive/{id}")

    public ResponseEntity<StreamLive> getStreamLiveDetails(@PathVariable("id") UUID id) {

        StreamLive stream = streamLiveService.getStreamById(id);

        if (stream == null) {

            return ResponseEntity.notFound().build();

        }

        return ResponseEntity.ok(stream);

    }


    @PostMapping(value = "/streamlive/update/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)

    public ResponseEntity<Map<String, Object>> updateStreamLive(

            @PathVariable("id") UUID id,

            @RequestParam("title") String title,

            @RequestParam(value = "description", required = false) String description,

            @RequestParam(value = "contentType", required = false, defaultValue = "Movie") String contentType,

            @RequestParam(value = "contentId", required = false) UUID contentId,

            @RequestParam("scheduledStartTime") String scheduledStartTime,

            @RequestParam(value = "durationMinutes", required = false, defaultValue = "0") int durationMinutes,

            @RequestParam(value = "platform", required = false, defaultValue = "WDI") String platform,

            @RequestParam(value = "file", required = false) MultipartFile file,

            @RequestParam(value = "fileKey", required = false) String fileKey,

            @RequestParam(value = "image", required = false) MultipartFile image,

            @RequestParam(value = "imageUrl", required = false) String imageUrl) {

        try {

            long startTimeMillis;

            if (scheduledStartTime.contains("T")) {

                startTimeMillis = java.time.LocalDateTime.parse(scheduledStartTime)

                        .atZone(java.time.ZoneId.of("Europe/Istanbul"))

                        .toInstant()

                        .toEpochMilli();

            } else {

                startTimeMillis = Long.parseLong(scheduledStartTime);

            }


            file = resolveFileKey(file, fileKey);

            StreamLive existing = streamLiveService.getStreamById(id);

            if (existing == null) {

                return ResponseEntity.status(404).body(Map.of("success", false, "message", "Güncellenecek yayın bulunamadı."));

            }


            boolean isTimeChanged = Math.abs(existing.getScheduledStartTime().getTime() - startTimeMillis) > 60000;

            if (isTimeChanged && startTimeMillis < System.currentTimeMillis() - (2 * 60 * 1000L)) {

                return ResponseEntity.badRequest().body(Map.of(

                        "success", false,

                        "message", "Yayın başlangıç tarihi ve saati geçmiş bir zaman olamaz. Lütfen ileri bir tarih seçiniz."

                ));

            }


            CreateStreamLiveRequest request = new CreateStreamLiveRequest();

            request.setTitle(title);

            request.setDescription(description);

            request.setContentType(contentType);

            request.setContentId(contentId);

            request.setScheduledStartTime(startTimeMillis);

            request.setDurationMinutes(durationMinutes);

            request.setPlatform(platform);


            StreamLive updated = streamLiveService.updateStream(id, request, file, image, imageUrl);

            return ResponseEntity.ok(Map.of("success", true, "streamId", updated.getId()));

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));

        }

    }


    @DeleteMapping("/streamlive/{id}")

    public ResponseEntity<Map<String, Object>> deleteStreamLive(@PathVariable("id") UUID id) {

        try {

            streamLiveService.deleteStream(id);

            return ResponseEntity.ok(Map.of("success", true));

        } catch (Exception e) {

            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));

        }

    }


    @GetMapping("/streamlive/search-contents")

    public ResponseEntity<List<Map<String, Object>>> searchStreamLiveContents(

            @RequestParam(value = "q", required = false) String q,

            @RequestParam(value = "query", required = false) String query) {

        String searchTerm = (query != null && !query.isBlank()) ? query : (q != null ? q : "");

        List<Map<String, Object>> results = new java.util.ArrayList<>();

        String wild = "%" + searchTerm.trim().toLowerCase() + "%";


        // Movies

        try {

            String movieSql = """
                    
                        SELECT TOP 20 ID, name, DurationMinutes, slug, 'Movie' as type
                    
                        FROM Movie
                    
                        WHERE LOWER(name) LIKE ? AND IsHidden = 0
                    
                        ORDER BY uploadDate DESC
                    
                    """;

            List<Map<String, Object>> movies = jdbcTemplate.query(movieSql, (rs, rowNum) -> {

                Map<String, Object> map = new HashMap<>();

                map.put("id", rs.getString("ID"));

                map.put("name", rs.getString("name"));

                map.put("duration", rs.getInt("DurationMinutes"));

                map.put("durationMinutes", rs.getInt("DurationMinutes"));

                map.put("slug", rs.getString("slug"));

                map.put("type", "Movie");

                map.put("posterUrl", "/media/image/" + rs.getString("ID"));

                return map;

            }, wild);

            results.addAll(movies);

        } catch (Exception ignored) {
        }


        // Series Episodes

        try {

            String epSql = """
                    
                        SELECT TOP 30 E.ID, E.name as epName, E.SeasonNumber, E.EpisodeNumber, E.DurationMinutes, E.slug,
                    
                                      S.ID as seriesId, S.name as seriesName, 'Episode' as type
                    
                        FROM Episode E
                    
                        JOIN Series S ON E.SeriesId = S.ID
                    
                        WHERE (LOWER(S.name) LIKE ? OR LOWER(E.name) LIKE ?) AND E.IsHidden = 0 AND S.IsHidden = 0
                    
                        ORDER BY E.uploadDate DESC
                    
                    """;

            List<Map<String, Object>> eps = jdbcTemplate.query(epSql, (rs, rowNum) -> {

                Map<String, Object> map = new HashMap<>();

                String sName = rs.getString("seriesName");

                int sNum = rs.getInt("SeasonNumber");

                int eNum = rs.getInt("EpisodeNumber");

                String epName = rs.getString("epName");

                String displayName = sName + " - S" + sNum + "E" + eNum + (epName != null && !epName.isBlank() ? " (" + epName + ")" : "");

                map.put("id", rs.getString("ID"));

                map.put("name", displayName);

                map.put("duration", rs.getInt("DurationMinutes"));

                map.put("durationMinutes", rs.getInt("DurationMinutes"));

                map.put("slug", rs.getString("slug"));

                map.put("type", "Episode");

                map.put("posterUrl", "/media/image/" + rs.getString("seriesId"));

                return map;

            }, wild, wild);

            results.addAll(eps);

        } catch (Exception ignored) {
        }


        return ResponseEntity.ok(results);

    }

}

