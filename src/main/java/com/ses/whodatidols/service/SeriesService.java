package com.ses.whodatidols.service;

import com.ses.whodatidols.model.Episode;
import com.ses.whodatidols.model.Series;
import com.ses.whodatidols.repository.CommentRepository;
import com.ses.whodatidols.repository.SeriesRepository;
import com.ses.whodatidols.repository.VideoSourceRepository;
import com.ses.whodatidols.controller.MediaController;
import com.ses.whodatidols.util.FFmpegUtils;
import com.ses.whodatidols.util.ImageUtils;
import com.ses.whodatidols.viewmodel.EpisodeViewModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import java.util.regex.Pattern;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class SeriesService {

    public static class SeasonConfig {
        private int season;
        private int startEpisode = 1;
        private int episodeCount;

        public int getSeason() {
            return season;
        }

        public void setSeason(int season) {
            this.season = season;
        }

        public int getStartEpisode() {
            return startEpisode > 0 ? startEpisode : 1;
        }

        public void setStartEpisode(int startEpisode) {
            this.startEpisode = startEpisode;
        }

        public int getEpisodeCount() {
            return episodeCount;
        }

        public void setEpisodeCount(int episodeCount) {
            this.episodeCount = episodeCount;
        }
    }

    private final SeriesRepository repository;
    private final TvMazeService tvMazeService;
    private final NotificationService notificationService;
    private final VideoSourceRepository videoSourceRepository;
    private final FFmpegUtils ffmpegUtils;
    private final CacheService cacheService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CommentRepository commentRepository;

    @Value("${media.source.soap_operas.path}")
    private String soapOperasPath;

    public SeriesService(SeriesRepository repository, TvMazeService tvMazeService,
            NotificationService notificationService, VideoSourceRepository videoSourceRepository,
            FFmpegUtils ffmpegUtils, CacheService cacheService) {
        this.repository = repository;
        this.tvMazeService = tvMazeService;
        this.notificationService = notificationService;
        this.videoSourceRepository = videoSourceRepository;
        this.ffmpegUtils = ffmpegUtils;
        this.cacheService = cacheService;
    }

    public List<Series> getAllSeries() {
        return repository.findAllSeries();
    }

    public List<Series> getAllSeriesForAdmin() {
        return repository.findAllSeriesForAdmin();
    }

    public Series findSeriesByName(String name) {
        return repository.findSeriesByName(name);
    }

    public Series getSeriesById(UUID id) {
        return repository.findSeriesById(id);
    }

    public UUID getLatestEpisodeIdBySeriesId(UUID id) {
        return repository.findLatestEpisodeIdBySeriesId(id);
    }

    public List<EpisodeViewModel> getEpisodesForSeries(UUID seriesId) {
        List<Episode> dbEpisodes = repository.findEpisodesBySeriesId(seriesId);

        if (dbEpisodes != null && !dbEpisodes.isEmpty()) {
            List<EpisodeViewModel> viewModels = new ArrayList<>();
            for (Episode ep : dbEpisodes) {
                EpisodeViewModel vm = new EpisodeViewModel();
                vm.setId(ep.getId());
                vm.setName(ep.getName());
                vm.setSeasonNumber(ep.getSeasonNumber());
                vm.setEpisodeNumber(ep.getEpisodeNumber());
                vm.setDuration(ep.getDurationMinutes());
                vm.setSlug(ep.getSlug());
                viewModels.add(vm);
            }
            viewModels.sort(Comparator.comparingInt(EpisodeViewModel::getSeasonNumber)
                    .thenComparingInt(EpisodeViewModel::getEpisodeNumber));
            return viewModels;
        }

        Series series = repository.findSeriesById(seriesId);
        if (series == null || series.getEpisodeMetadataXml() == null || series.getEpisodeMetadataXml().isEmpty()) {
            return Collections.emptyList();
        }

        List<EpisodeViewModel> episodes = new ArrayList<>();
        String xml = series.getEpisodeMetadataXml();

        java.util.regex.Pattern seasonPattern = java.util.regex.Pattern
                .compile("<Season number=\"(\\d+)\">(.*?)</Season>", java.util.regex.Pattern.DOTALL);
        java.util.regex.Matcher seasonMatcher = seasonPattern.matcher(xml);

        while (seasonMatcher.find()) {
            int seasonNum = Integer.parseInt(seasonMatcher.group(1));
            String seasonContent = seasonMatcher.group(2);

            java.util.regex.Pattern epPattern = java.util.regex.Pattern
                    .compile("<Episode number=\"(\\d+)\">\\s*([a-fA-F0-9\\-]+)\\s*</Episode>");
            java.util.regex.Matcher epMatcher = epPattern.matcher(seasonContent);

            while (epMatcher.find()) {
                int epNum = Integer.parseInt(epMatcher.group(1));
                String epIdStr = epMatcher.group(2);
                try {
                    UUID epId = UUID.fromString(epIdStr);
                    Episode epDetails = repository.findEpisodeById(epId);
                    if (epDetails != null) {
                        EpisodeViewModel vm = new EpisodeViewModel();
                        vm.setId(epId);
                        vm.setName(epDetails.getName());
                        vm.setSeasonNumber(seasonNum);
                        vm.setEpisodeNumber(epNum);
                        vm.setDuration(epDetails.getDurationMinutes());
                        vm.setSlug(epDetails.getSlug());
                        episodes.add(vm);
                    }
                } catch (IllegalArgumentException e) {
                }
            }
        }

        episodes.sort(Comparator.comparingInt(EpisodeViewModel::getSeasonNumber)
                .thenComparingInt(EpisodeViewModel::getEpisodeNumber));

        return episodes;
    }

    public void updateSeriesMetadata(Series s, MultipartFile file, MultipartFile image) throws IOException {
        cacheService.evictContentCaches();
        if (file != null && !file.isEmpty()) {
            Path uploadPath = Paths.get(soapOperasPath).toAbsolutePath().normalize();
            if (!Files.exists(uploadPath))
                Files.createDirectories(uploadPath);

            String fileName = s.getId().toString() + ".mp4";
            Path filePath = uploadPath.resolve(fileName);

            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            final String input = filePath.toString();
            final String output = uploadPath.resolve("hls").resolve(s.getId().toString()).toString();
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                try {
                    ffmpegUtils.convertToHls(input, output);
                } catch (Exception e) {
                    System.err.println("HLS auto-conversion failed (Series): " + e.getMessage());
                }
            });
        }

        repository.updateSeriesMetadata(s);
        if (image != null && !image.isEmpty()) {
            saveImage(s.getId(), image);
        }
    }

    @Transactional
    public UUID saveEpisodeWithFile(Series seriesInfo, int seasonNumber, int episodeNumber, MultipartFile file,
            MultipartFile image, UUID existingSeriesId, boolean overwrite, boolean isAdult)
            throws IOException {
        cacheService.evictContentCaches();
        UUID seriesId;
        String currentXML;
        String seriesName;

        if (existingSeriesId != null) {
            Series found = repository.findSeriesById(existingSeriesId);
            if (found == null) {
                throw new RuntimeException("Seçilen dizi bulunamadı! ID: " + existingSeriesId);
            }
            seriesId = existingSeriesId;
            currentXML = found.getEpisodeMetadataXml();
            seriesName = found.getName();

            if (seriesInfo.getFinalStatus() != found.getFinalStatus()) {
                found.setFinalStatus(seriesInfo.getFinalStatus());
                repository.updateSeriesMetadata(found);
            }
        } else {
            Series existingSeries = repository.findSeriesByName(seriesInfo.getName());
            if (existingSeries == null) {
                seriesId = UUID.randomUUID();
                seriesInfo.setId(seriesId);
                seriesInfo.setSlug(com.ses.whodatidols.util.SlugUtil.toSlug(seriesInfo.getName()));
                seriesInfo.setEpisodeMetadataXml("<Seasons></Seasons>");
                seriesInfo.setUploadDate(Instant.now());
                repository.createSeries(seriesInfo);
                currentXML = "<Seasons></Seasons>";
                seriesName = seriesInfo.getName();
            } else {
                seriesId = existingSeries.getId();
                currentXML = existingSeries.getEpisodeMetadataXml();
                seriesName = existingSeries.getName();

                if (seriesInfo.getFinalStatus() != existingSeries.getFinalStatus()) {
                    existingSeries.setFinalStatus(seriesInfo.getFinalStatus());
                    repository.updateSeriesMetadata(existingSeries);
                }

                if (existingSeries.getSlug() == null || existingSeries.getSlug().isEmpty()) {
                    String newSlug = com.ses.whodatidols.util.SlugUtil.toSlug(seriesName);
                    repository.updateSeriesSlug(seriesId, newSlug);
                }
            }
        }

        if (image != null && !image.isEmpty()) {
            saveImage(seriesId, image);
        }

        List<Episode> collisions = repository.findEpisodesBySeriesIdAndSeasonAndEpisodeNumber(seriesId, seasonNumber,
                episodeNumber);
        List<UUID> replacedEpisodeIds = new ArrayList<>();
        if (!collisions.isEmpty()) {
            if (!overwrite) {
                throw new com.ses.whodatidols.exception.DuplicateConflictException(
                        "Bu dizi için " + seasonNumber + ". Sezon " + episodeNumber
                                + ". Bölüm zaten mevcut. Üzerine yazıp eski videoyu silmek istediğinize emin misiniz?");
            } else {
                for (Episode collision : collisions) {
                    replacedEpisodeIds.add(collision.getId());
                    deleteEpisodeById(collision.getId());
                }
                Series updatedSeries = repository.findSeriesById(seriesId);
                if (updatedSeries != null)
                    currentXML = updatedSeries.getEpisodeMetadataXml();
            }
        }

        UUID episodeId = UUID.randomUUID();
        if (commentRepository != null && !replacedEpisodeIds.isEmpty()) {
            for (UUID oldEpId : replacedEpisodeIds) {
                commentRepository.migrateComments(oldEpId, episodeId);
            }
        }
        int duration = 1;

        if (file != null && !file.isEmpty()) {
            Path uploadPath = Paths.get(soapOperasPath).toAbsolutePath().normalize();
            if (!Files.exists(uploadPath))
                Files.createDirectories(uploadPath);

            String fileName = episodeId.toString() + ".mp4";
            Path filePath = uploadPath.resolve(fileName);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            duration = ffmpegUtils.getVideoDurationInMinutes(filePath.toString());
            if (duration <= 0)
                duration = 1;

            final String input = filePath.toString();
            final String output = uploadPath.resolve("hls").resolve(episodeId.toString()).toString();
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                try {
                    ffmpegUtils.convertToHls(input, output);
                } catch (Exception e) {
                    System.err.println("HLS auto-conversion failed (Episode): " + e.getMessage());
                }
            });
        }

        Episode episodeData = new Episode();
        episodeData.setId(episodeId);
        episodeData.setName(seriesName);
        episodeData.setDurationMinutes(duration);
        episodeData.setReleaseYear(java.time.Year.now().getValue());
        episodeData.setUploadDate(Instant.now());
        episodeData.setSeriesId(seriesId);
        episodeData.setSeasonNumber(seasonNumber);
        episodeData.setEpisodeNumber(episodeNumber);
        episodeData.setAdult(isAdult);
        episodeData.setSlug(com.ses.whodatidols.util.SlugUtil
                .toSlug(seriesName + "-" + seasonNumber + "-sezon-" + episodeNumber + "-bolum"));

        repository.saveEpisode(episodeData);

        String updatedXML = injectEpisodeToXML(currentXML, seasonNumber, episodeNumber,
                episodeId.toString());
        repository.updateSeriesXML(seriesId, updatedXML);

        try {
            notificationService.createNotification(
                    "Yeni Bölüm Geldi!",
                    seriesName + " dizisinin " + seasonNumber + ". Sezon " + episodeNumber
                            + ". Bölümü eklendi!",
                    episodeId,
                    "SoapOpera");
        } catch (Exception e) {
            System.err.println("Bildirim oluşturulamadı: " + e.getMessage());
        }

        return episodeId;
    }

    @Transactional
    public Map<String, Object> createBulkEpisodes(
            Series seriesInfo,
            UUID existingSeriesId,
            MultipartFile image,
            String imageUrl,
            String seasonConfigsJson,
            boolean overwrite,
            boolean isAdult,
            Integer releaseYear) throws IOException {

        cacheService.evictContentCaches();
        UUID seriesId;
        String currentXML;
        String seriesName;

        if (existingSeriesId != null) {
            Series found = repository.findSeriesById(existingSeriesId);
            if (found == null) {
                throw new RuntimeException("Seçilen dizi bulunamadı! ID: " + existingSeriesId);
            }
            seriesId = existingSeriesId;
            currentXML = found.getEpisodeMetadataXml() != null ? found.getEpisodeMetadataXml() : "<Seasons></Seasons>";
            seriesName = found.getName();

            if (seriesInfo != null && seriesInfo.getFinalStatus() != found.getFinalStatus()) {
                found.setFinalStatus(seriesInfo.getFinalStatus());
                repository.updateSeriesMetadata(found);
            }
        } else {
            if (seriesInfo == null || seriesInfo.getName() == null || seriesInfo.getName().trim().isEmpty()) {
                throw new RuntimeException("Dizi adı boş olamaz!");
            }
            Series existingSeries = repository.findSeriesByName(seriesInfo.getName().trim());
            if (existingSeries == null) {
                seriesId = UUID.randomUUID();
                seriesInfo.setId(seriesId);
                seriesInfo.setName(seriesInfo.getName().trim());
                seriesInfo.setSlug(com.ses.whodatidols.util.SlugUtil.toSlug(seriesInfo.getName()));
                seriesInfo.setEpisodeMetadataXml("<Seasons></Seasons>");
                seriesInfo.setUploadDate(Instant.now());
                repository.createSeries(seriesInfo);
                currentXML = "<Seasons></Seasons>";
                seriesName = seriesInfo.getName();
            } else {
                seriesId = existingSeries.getId();
                currentXML = existingSeries.getEpisodeMetadataXml() != null ? existingSeries.getEpisodeMetadataXml() : "<Seasons></Seasons>";
                seriesName = existingSeries.getName();

                if (seriesInfo.getFinalStatus() != existingSeries.getFinalStatus()) {
                    existingSeries.setFinalStatus(seriesInfo.getFinalStatus());
                    repository.updateSeriesMetadata(existingSeries);
                }

                if (existingSeries.getSlug() == null || existingSeries.getSlug().isEmpty()) {
                    String newSlug = com.ses.whodatidols.util.SlugUtil.toSlug(seriesName);
                    repository.updateSeriesSlug(seriesId, newSlug);
                }
            }
        }

        if (image != null && !image.isEmpty()) {
            saveImage(seriesId, image);
        } else if (existingSeriesId == null && imageUrl != null && !imageUrl.isBlank()) {
            saveImageFromUrl(seriesId, imageUrl);
        }

        ObjectMapper mapper = new ObjectMapper();
        List<SeasonConfig> configs;
        try {
            configs = mapper.readValue(seasonConfigsJson,
                    mapper.getTypeFactory().constructCollectionType(List.class, SeasonConfig.class));
        } catch (Exception e) {
            throw new RuntimeException("Geçersiz sezon/bölüm yapılandırması: " + e.getMessage());
        }

        if (configs == null || configs.isEmpty()) {
            throw new RuntimeException("Oluşturulacak sezon veya bölüm bulunamadı!");
        }

        int defaultYear = releaseYear != null && releaseYear > 1900 ? releaseYear : java.time.Year.now().getValue();
        int createdCount = 0;
        int skippedCount = 0;
        int overwrittenCount = 0;

        for (SeasonConfig cfg : configs) {
            int season = cfg.getSeason();
            int startEp = cfg.getStartEpisode();
            int count = cfg.getEpisodeCount();

            for (int ep = startEp; ep < startEp + count; ep++) {
                List<Episode> collisions = repository.findEpisodesBySeriesIdAndSeasonAndEpisodeNumber(seriesId, season, ep);
                if (!collisions.isEmpty()) {
                    if (!overwrite) {
                        skippedCount++;
                        continue;
                    } else {
                        for (Episode c : collisions) {
                            deleteEpisodeById(c.getId());
                            overwrittenCount++;
                        }
                        Series refreshed = repository.findSeriesById(seriesId);
                        if (refreshed != null && refreshed.getEpisodeMetadataXml() != null) {
                            currentXML = refreshed.getEpisodeMetadataXml();
                        }
                    }
                }

                UUID episodeId = UUID.randomUUID();
                Episode episodeData = new Episode();
                episodeData.setId(episodeId);
                episodeData.setName(seriesName);
                episodeData.setDurationMinutes(1);
                episodeData.setReleaseYear(defaultYear);
                episodeData.setUploadDate(Instant.now());
                episodeData.setSeriesId(seriesId);
                episodeData.setSeasonNumber(season);
                episodeData.setEpisodeNumber(ep);
                episodeData.setAdult(isAdult);
                episodeData.setSlug(com.ses.whodatidols.util.SlugUtil
                        .toSlug(seriesName + "-" + season + "-sezon-" + ep + "-bolum"));

                repository.saveEpisode(episodeData);

                currentXML = injectEpisodeToXML(currentXML, season, ep, episodeId.toString());
                createdCount++;
            }
        }

        repository.updateSeriesXML(seriesId, currentXML);

        if (createdCount > 0) {
            try {
                notificationService.createNotification(
                        "Yeni Bölümler Geldi!",
                        seriesName + " dizisine " + createdCount + " yeni bölüm eklendi!",
                        seriesId,
                        "SoapOpera");
            } catch (Exception e) {
                System.err.println("Bildirim oluşturulamadı: " + e.getMessage());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("seriesId", seriesId.toString());
        result.put("seriesName", seriesName);
        result.put("createdCount", createdCount);
        result.put("skippedCount", skippedCount);
        result.put("overwrittenCount", overwrittenCount);
        result.put("message", seriesName + " için " + createdCount + " bölüm başarıyla oluşturuldu."
                + (skippedCount > 0 ? " (" + skippedCount + " mevcut bölüm korundu/atlandı)" : ""));
        return result;
    }

    @Transactional
    public void updateEpisode(UUID episodeId, int seasonNumber, int episodeNumber, int finalStatus, MultipartFile file,
            boolean overwrite, boolean isAdult)
            throws IOException {
        cacheService.evictContentCaches();
        Episode ep = repository.findEpisodeById(episodeId);
        if (ep == null)
            throw new RuntimeException("Bölüm bulunamadı.");

        Series parent = repository.findSeriesByEpisodeId(episodeId);
        if (parent != null) {
            if (parent.getFinalStatus() != finalStatus) {
                parent.setFinalStatus(finalStatus);
                repository.updateSeriesMetadata(parent);
            }

            if (ep.getSeasonNumber() != seasonNumber || ep.getEpisodeNumber() != episodeNumber) {
                List<Episode> collisions = repository.findEpisodesBySeriesIdAndSeasonAndEpisodeNumber(parent.getId(),
                        seasonNumber, episodeNumber);
                if (!collisions.isEmpty() && collisions.stream().anyMatch(e -> !e.getId().equals(episodeId))) {
                    if (!overwrite) {
                        throw new com.ses.whodatidols.exception.DuplicateConflictException(
                                "Bu dizi için " + seasonNumber + ". Sezon " + episodeNumber
                                        + ". Bölüm zaten mevcut. Üzerine yazıp eski videoyu silmek istediğinize emin misiniz?");
                    } else {
                        for (Episode collision : collisions) {
                            if (!collision.getId().equals(episodeId)) {
                                deleteEpisodeById(collision.getId());
                            }
                        }
                        parent = repository.findSeriesById(parent.getId());
                    }
                }

                String currentXml = parent.getEpisodeMetadataXml();
                String removedXml = removeEpisodeFromXML(currentXml, episodeId.toString());
                String updatedXml = injectEpisodeToXML(removedXml, seasonNumber, episodeNumber, episodeId.toString());
                repository.updateSeriesXML(parent.getId(), updatedXml);
            }

            if (ep.getSlug() == null || ep.getSlug().isEmpty() || ep.getSeasonNumber() != seasonNumber
                    || ep.getEpisodeNumber() != episodeNumber) {
                ep.setSlug(com.ses.whodatidols.util.SlugUtil
                        .toSlug(parent.getName() + "-" + seasonNumber + "-sezon-" + episodeNumber + "-bolum"));
            }
        }

        ep.setSeasonNumber(seasonNumber);
        ep.setEpisodeNumber(episodeNumber);
        ep.setAdult(isAdult);

        if (file != null && !file.isEmpty()) {
            Path uploadPath = Paths.get(soapOperasPath).toAbsolutePath().normalize();
            String fileName = episodeId.toString() + ".mp4";
            Path filePath = uploadPath.resolve(fileName);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            int duration = ffmpegUtils.getVideoDurationInMinutes(filePath.toString());
            if (duration > 0)
                ep.setDurationMinutes(duration);

            final String input = filePath.toString();
            final String output = uploadPath.resolve("hls").resolve(episodeId.toString()).toString();
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                try {
                    ffmpegUtils.convertToHls(input, output);
                } catch (Exception e) {
                    System.err.println("HLS conversion failed (Update): " + e.getMessage());
                }
            });
        }

        repository.updateEpisode(ep);
    }

    public void saveImage(UUID id, MultipartFile image) throws IOException {
        Path uploadPath = Paths.get(soapOperasPath).toAbsolutePath().normalize();
        if (!Files.exists(uploadPath))
            Files.createDirectories(uploadPath);
        for (String ext : MediaController.SUPPORTED_IMAGE_EXTENSIONS) {
            Files.deleteIfExists(uploadPath.resolve(id.toString() + ext));
        }
        Path finalPath = uploadPath.resolve(id.toString() + ".jpg");
        try {
            ImageUtils.saveAsJpg(image.getInputStream(), finalPath);
        } catch (Exception e) {
            System.err.println("JPG dönüşüm hatası: " + e.getMessage());
        }
    }

    public void saveImageFromUrl(UUID id, String imageUrl) throws IOException {
        byte[] imageBytes = tvMazeService.downloadImage(imageUrl);
        if (imageBytes == null)
            return;
        Path uploadPath = Paths.get(soapOperasPath).toAbsolutePath().normalize();
        if (!Files.exists(uploadPath))
            Files.createDirectories(uploadPath);
        for (String ext : MediaController.SUPPORTED_IMAGE_EXTENSIONS) {
            Files.deleteIfExists(uploadPath.resolve(id.toString() + ext));
        }
        Path finalPath = uploadPath.resolve(id.toString() + ".jpg");
        try {
            ImageUtils.saveAsJpg(new java.io.ByteArrayInputStream(imageBytes), finalPath);
        } catch (Exception e) {
            System.err.println("JPG dönüşüm hatası (URL): " + e.getMessage());
            Files.write(finalPath, imageBytes);
        }
    }

    @Transactional
    public void deleteEpisodeSource(UUID id) {
        cacheService.evictContentCaches();
        // 1. Dosyaları fiziksel olarak sil (mp4, hls klasörü)
        deletePhysicalFile(id.toString());

        // 2. Veritabanında bölümün süresini 1 dakikaya çekerek ana kaynağın olmadığını
        // belirt
        Episode ep = repository.findEpisodeById(id);
        if (ep != null) {
            ep.setDurationMinutes(1);
            repository.updateEpisode(ep);
        }
    }

    @Transactional
    public void deleteEpisodeById(UUID id) {
        cacheService.evictContentCaches();
        Series parentSeries = repository.findSeriesByEpisodeId(id);
        if (parentSeries != null) {
            String currentXml = parentSeries.getEpisodeMetadataXml();
            if (currentXml != null) {
                String cleanXml = removeEpisodeFromXML(currentXml, id.toString());
                repository.updateSeriesXML(parentSeries.getId(), cleanXml);
            }
        }
        videoSourceRepository.deleteAllForContent(id);
        repository.deleteEpisodeById(id);
        deletePhysicalFile(id.toString());
    }

    @Transactional
    public void deleteSeriesByName(String name) {
        Series series = repository.findSeriesByName(name);
        if (series != null) {
            deleteSeriesById(series.getId());
        }
    }

    @Transactional
    public void deleteSeriesById(UUID id) {
        cacheService.evictContentCaches();
        Series series = repository.findSeriesById(id);
        if (series == null)
            return;

        List<Episode> episodes = repository.findEpisodesBySeriesId(id);
        for (Episode ep : episodes) {
            videoSourceRepository.deleteAllForContent(ep.getId());
            repository.deleteEpisodeById(ep.getId());
            deletePhysicalFile(ep.getId().toString());
        }

        String xml = series.getEpisodeMetadataXml();
        if (xml != null && !xml.isEmpty()) {
            java.util.regex.Pattern epPattern = java.util.regex.Pattern
                    .compile("<Episode number=\"\\d+\">([a-fA-F0-9\\-]+)</Episode>");
            java.util.regex.Matcher matcher = epPattern.matcher(xml);
            while (matcher.find()) {
                String epUuidStr = matcher.group(1);
                try {
                    UUID epId = UUID.fromString(epUuidStr);
                    if (repository.findEpisodeById(epId) != null) {
                        videoSourceRepository.deleteAllForContent(epId);
                        repository.deleteEpisodeById(epId);
                        deletePhysicalFile(epUuidStr);
                    }
                } catch (IllegalArgumentException e) {
                }
            }
        }
        repository.deleteSeriesById(id);
        videoSourceRepository.deleteAllForContent(id);
    }

    private void deletePhysicalFile(String fileId) {
        try {
            Path uploadPath = Paths.get(soapOperasPath).toAbsolutePath().normalize();
            Path filePath = uploadPath.resolve(fileId + ".mp4");
            Files.deleteIfExists(filePath);
            deleteDirectory(uploadPath.resolve("hls").resolve(fileId));
        } catch (IOException e) {
            System.err.println("Dosya silinemedi: " + e.getMessage());
        }
    }

    private void deleteDirectory(Path path) throws IOException {
        if (Files.exists(path)) {
            Files.walk(path)
                    .sorted(java.util.Comparator.reverseOrder())
                    .map(Path::toFile)
                    .forEach(java.io.File::delete);
        }
    }

    private String injectEpisodeToXML(String xml, int seasonNum, int episodeNum, String episodeUUID) {
        String seasonTag = "<Season number=\"" + seasonNum + "\">";
        String episodeTag = "<Episode number=\"" + episodeNum + "\">" + episodeUUID + "</Episode>";

        if (xml == null || xml.isBlank()) {
            return "<Seasons>" + seasonTag + episodeTag + "</Season></Seasons>";
        }

        xml = removeEpisodeNumberFromSeason(xml, seasonNum, episodeNum);

        if (xml.contains(seasonTag)) {
            int seasonIndex = xml.indexOf(seasonTag);
            int closingSeasonIndex = xml.indexOf("</Season>", seasonIndex);

            if (closingSeasonIndex == -1)
                return xml;

            String before = xml.substring(0, closingSeasonIndex);
            String after = xml.substring(closingSeasonIndex);
            return before + episodeTag + after;
        } else {
            String newSeason = seasonTag + episodeTag + "</Season>";
            if (xml.contains("<Seasons>")) {
                return xml.replace("</Seasons>", newSeason + "</Seasons>");
            } else if (xml.contains("</Seasons>")) {
                return xml.replace("</Seasons>", newSeason + "</Seasons>");
            } else {
                return "<Seasons>" + newSeason + "</Seasons>";
            }
        }
    }

    private String removeEpisodeNumberFromSeason(String xml, int seasonNum, int episodeNum) {
        String seasonStartTag = "<Season number=\"" + seasonNum + "\">";
        int start = xml.indexOf(seasonStartTag);
        if (start == -1)
            return xml;

        int end = xml.indexOf("</Season>", start);
        if (end == -1)
            return xml;

        String seasonContent = xml.substring(start, end);
        String pattern = "(?s)<Episode\\s+number=\"" + episodeNum + "\"[^>]*>.*?</Episode>";
        String newSeasonContent = seasonContent.replaceAll(pattern, "");

        return xml.substring(0, start) + newSeasonContent + xml.substring(end);
    }

    private String removeEpisodeFromXML(String xml, String episodeUUID) {
        if (xml == null)
            return null;
        String patternString = "(?s)<Episode[^>]*>" + Pattern.quote(episodeUUID) + "</Episode>";
        return xml.replaceAll(patternString, "").trim();
    }

    public List<Episode> getRecentEpisodesWithMetadata(int limit) {
        return repository.findRecentEpisodes(limit);
    }

    public boolean hasEpisodeCollision(UUID seriesId, int season, int episodeNum, UUID excludeId) {
        List<Episode> collisions = repository.findEpisodesBySeriesIdAndSeasonAndEpisodeNumber(seriesId, season,
                episodeNum);
        if (excludeId == null) {
            return !collisions.isEmpty();
        }
        return collisions.stream().anyMatch(e -> !e.getId().equals(excludeId));
    }

    public List<Episode> getTop6EpisodesByCount() {
        return repository.findTop6EpisodesByCount();
    }

    public List<Series> getTop6SeriesByCount() {
        return repository.findTop6SeriesByCount();
    }

    public boolean isValidSlug(String slug) {
        var ep = repository.findEpisodeBySlug(slug);
        if (ep != null) {
            if (ep.isHidden()) return false;
            var s = repository.findSeriesByEpisodeId(ep.getId());
            return s != null && !s.isBl() && !s.isHidden();
        }
        var s = repository.findSeriesBySlug(slug);
        return s != null && !s.isBl() && !s.isHidden();
    }

    public boolean isBlSlug(String slug) {
        var ep = repository.findEpisodeBySlug(slug);
        if (ep != null) {
            var s = repository.findSeriesByEpisodeId(ep.getId());
            return s != null && s.isBl();
        }
        var s = repository.findSeriesBySlug(slug);
        return s != null && s.isBl();
    }

    public List<com.ses.whodatidols.viewmodel.FeaturedTvItemDto> getRecentCondensedEpisodesPaged(int offset,
            int limit) {
        return repository.findRecentCondensedEpisodesPaged(offset, limit);
    }

    public int countRecentCondensedEpisodes() {
        return repository.countRecentCondensedEpisodes();
    }

    public java.util.Map<UUID, EpisodeViewModel> getLatestEpisodesForSeriesList(List<UUID> seriesIds) {
        return repository.findLatestEpisodesBySeriesIds(seriesIds);
    }
}
