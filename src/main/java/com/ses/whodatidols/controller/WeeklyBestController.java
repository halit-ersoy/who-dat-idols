package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Movie;
import com.ses.whodatidols.model.Series;
import com.ses.whodatidols.repository.MovieRepository;
import com.ses.whodatidols.service.SeriesService;
import com.ses.whodatidols.viewmodel.VideoViewModel;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/weekly-best")
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class WeeklyBestController {

    public static final double DEFAULT_GLOBAL_MEAN = 3.5;
    public static final double MIN_VOTES_THRESHOLD = 5.0;

    private final MovieRepository movieRepository;
    private final SeriesService seriesService;
    private final JdbcTemplate jdbcTemplate;

    public WeeklyBestController(MovieRepository movieRepository,
                                SeriesService seriesService,
                                JdbcTemplate jdbcTemplate) {
        this.movieRepository = movieRepository;
        this.seriesService = seriesService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Cacheable("weeklyBestMovies")
    @GetMapping("/movies")
    public ResponseEntity<List<VideoViewModel>> getTopMovies() {
        List<Movie> topMovies = movieRepository.findTop6MoviesByCount();

        List<VideoViewModel> viewModels = topMovies.stream()
                .map(movie -> {
                    VideoViewModel vm = new VideoViewModel();
                    String category = movie.getCategory() != null ? movie.getCategory() : "";
                    String mainCategory = category.contains(",") ? category.split(",")[0] : category;

                    vm.setId(movie.getId().toString());
                    vm.setTitle(movie.getName());
                    String durationText = movie.getDurationMinutes() > 0 ? " • " + movie.getDurationMinutes() + " dk"
                            : "";
                    vm.setInfo(
                            movie.getReleaseYear() + " • " + mainCategory + durationText);

                    vm.setThumbnailUrl("/media/image/" + movie.getId());
                    vm.setVideoUrl(movie.getSlug() != null && !movie.getSlug().isEmpty() ? "/" + movie.getSlug()
                            : "/" + movie.getId());

                    return vm;
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(viewModels);
    }

    @Cacheable("weeklyBestSeries")
    @GetMapping("/tv")
    public ResponseEntity<List<VideoViewModel>> getTopSoapOperas() {
        List<Series> topSeries = seriesService.getTop6SeriesByCount();

        List<VideoViewModel> viewModels = topSeries.stream()
                .map(series -> {
                    VideoViewModel vm = new VideoViewModel();
                    String category = series.getCategory() != null ? series.getCategory() : "";
                    String mainCategory = category.contains(",") ? category.split(",")[0] : category;

                    vm.setId(series.getId().toString());
                    vm.setTitle(series.getName());
                    vm.setInfo(mainCategory);
                    vm.setThumbnailUrl("/media/image/" + series.getId());

                    if (series.getSlug() != null && !series.getSlug().isBlank()) {
                        vm.setVideoUrl("/" + series.getSlug());
                    } else {
                        vm.setVideoUrl("/" + series.getId());
                    }

                    return vm;
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(viewModels);
    }

    @GetMapping("/top-rated/tv")
    public ResponseEntity<List<VideoViewModel>> getTopRatedSeries() {
        return ResponseEntity.ok(findTopRatedItems(false));
    }

    @GetMapping("/top-rated/movies")
    public ResponseEntity<List<VideoViewModel>> getTopRatedMovies() {
        return ResponseEntity.ok(findTopRatedItems(true));
    }

    /**
     * IMDb-style Bayesian weighted rating so a single 5-star vote cannot outrank
     * well-voted highly-rated titles:
     * score = (v / (v + m)) * R + (m / (v + m)) * C
     */
    public static double calculateBayesianScore(double averageRating, int voteCount, double globalMean, double minVotes) {
        if (voteCount <= 0) {
            return globalMean;
        }
        return (voteCount / (voteCount + minVotes)) * averageRating
                + (minVotes / (voteCount + minVotes)) * globalMean;
    }

    private List<VideoViewModel> findTopRatedItems(boolean isMovie) {
        try {
            Double globalMeanObj = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(AVG(CAST(Rating AS FLOAT)), ?) FROM SeriesRating",
                    Double.class, DEFAULT_GLOBAL_MEAN);
            double globalMean = (globalMeanObj != null && globalMeanObj > 0) ? globalMeanObj : DEFAULT_GLOBAL_MEAN;

            String sql = isMovie
                    ? """
                        SELECT M.ID, M.name, M.slug,
                               R.VoteCount, R.AvgRating
                        FROM [WhoDatIdols].[dbo].[Movie] M
                        INNER JOIN (
                            SELECT SeriesId AS ContentId,
                                   COUNT(*) AS VoteCount,
                                   AVG(CAST(Rating AS FLOAT)) AS AvgRating
                            FROM SeriesRating
                            GROUP BY SeriesId
                        ) R ON M.ID = R.ContentId
                        WHERE M.IsHidden = 0
                          AND (M.isBl = 0 OR M.isBl IS NULL)
                          AND (M.MovieType IS NULL OR M.MovieType NOT IN ('BL', 'GL'))
                          AND NOT EXISTS (SELECT 1 FROM MovieCategories MC WHERE MC.MovieID = M.ID AND MC.CategoryID IN (52, 63))
                        """
                    : """
                        SELECT S.ID, S.name, S.slug,
                               R.VoteCount, R.AvgRating
                        FROM Series S
                        INNER JOIN (
                            SELECT SeriesId AS ContentId,
                                   COUNT(*) AS VoteCount,
                                   AVG(CAST(Rating AS FLOAT)) AS AvgRating
                            FROM SeriesRating
                            GROUP BY SeriesId
                        ) R ON S.ID = R.ContentId
                        WHERE S.IsHidden = 0
                          AND (S.isBl = 0 OR S.isBl IS NULL)
                          AND (S.SeriesType IS NULL OR S.SeriesType NOT IN ('BL', 'GL'))
                          AND NOT EXISTS (SELECT 1 FROM SeriesCategories SC WHERE SC.SeriesID = S.ID AND SC.CategoryID IN (52, 63))
                        """;

            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
            List<ScoredEntry> scored = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                Object idObj = row.get("ID");
                if (idObj == null) continue;
                String idStr = idObj.toString();
                String name = row.get("name") != null ? row.get("name").toString() : "";
                String slug = row.get("slug") != null ? row.get("slug").toString() : null;
                int voteCount = row.get("VoteCount") instanceof Number n ? n.intValue() : 0;
                double avgRating = row.get("AvgRating") instanceof Number n ? n.doubleValue() : 0.0;
                if (voteCount <= 0) continue;

                double weightedScore = calculateBayesianScore(avgRating, voteCount, globalMean, MIN_VOTES_THRESHOLD);

                VideoViewModel vm = new VideoViewModel();
                vm.setId(idStr);
                vm.setTitle(name);
                vm.setInfo(String.format(Locale.US, "★ %.1f (%d oy)", avgRating, voteCount));
                vm.setThumbnailUrl("/media/image/" + idStr);
                vm.setVideoUrl((slug != null && !slug.isBlank()) ? "/" + slug : "/" + idStr);
                scored.add(new ScoredEntry(vm, weightedScore, voteCount, avgRating, name));
            }

            scored.sort(Comparator
                    .comparingDouble(ScoredEntry::weightedScore).reversed()
                    .thenComparing(Comparator.comparingInt(ScoredEntry::voteCount).reversed())
                    .thenComparing(Comparator.comparingDouble(ScoredEntry::avgRating).reversed())
                    .thenComparing(ScoredEntry::name, String.CASE_INSENSITIVE_ORDER));

            return scored.stream()
                    .limit(6)
                    .map(ScoredEntry::viewModel)
                    .toList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private record ScoredEntry(
            VideoViewModel viewModel,
            double weightedScore,
            int voteCount,
            double avgRating,
            String name
    ) {}
}
