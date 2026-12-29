package com.ses.whodatidols.controller;

import com.ses.whodatidols.repository.MovieRepository;
import com.ses.whodatidols.service.SeriesService;
import com.ses.whodatidols.viewmodel.VideoViewModel;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
class WeeklyBestTopRatedTest {

    @Test
    void singleFiveStarVoteDoesNotBeatHighlyVotedSeries() {
        double oneFiveStar = WeeklyBestController.calculateBayesianScore(5.0, 1, 3.5, 5.0);
        double twentyHighVotes = WeeklyBestController.calculateBayesianScore(4.6, 20, 3.5, 5.0);
        assertTrue(twentyHighVotes > oneFiveStar,
                "Expected 4.6 with 20 votes (" + twentyHighVotes + ") > 5.0 with 1 vote (" + oneFiveStar + ")");
    }

    @Test
    void topRatedEndpointSortsByBayesianScoreAndFormatsRatingInfo() {
        MovieRepository movieRepo = mock(MovieRepository.class);
        SeriesService seriesService = mock(SeriesService.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);

        when(jdbc.queryForObject(contains("AVG(CAST(Rating AS FLOAT))"), eq(Double.class), eq(3.5)))
                .thenReturn(3.5);

        Map<String, Object> oneVote = new HashMap<>();
        oneVote.put("ID", UUID.randomUUID().toString());
        oneVote.put("name", "One Vote Drama");
        oneVote.put("slug", "one-vote-drama");
        oneVote.put("VoteCount", 1);
        oneVote.put("AvgRating", 5.0);

        Map<String, Object> manyVotes = new HashMap<>();
        manyVotes.put("ID", UUID.randomUUID().toString());
        manyVotes.put("name", "Beloved Drama");
        manyVotes.put("slug", "beloved-drama");
        manyVotes.put("VoteCount", 25);
        manyVotes.put("AvgRating", 4.6);

        Map<String, Object> lowVotesLowRating = new HashMap<>();
        lowVotesLowRating.put("ID", UUID.randomUUID().toString());
        lowVotesLowRating.put("name", "Mixed Drama");
        lowVotesLowRating.put("slug", "mixed-drama");
        lowVotesLowRating.put("VoteCount", 10);
        lowVotesLowRating.put("AvgRating", 3.2);

        when(jdbc.queryForList(contains("FROM Series S"))).thenReturn(List.of(oneVote, lowVotesLowRating, manyVotes));

        WeeklyBestController controller = new WeeklyBestController(movieRepo, seriesService, jdbc);
        ResponseEntity<List<VideoViewModel>> resp = controller.getTopRatedSeries();

        assertEquals(200, resp.getStatusCode().value());
        List<VideoViewModel> items = resp.getBody();
        assertNotNull(items);
        assertEquals(3, items.size());
        assertEquals("Beloved Drama", items.get(0).getTitle());
        assertEquals("★ 4.6 (25 oy)", items.get(0).getInfo());
        assertEquals("One Vote Drama", items.get(1).getTitle());
        assertEquals("★ 5.0 (1 oy)", items.get(1).getInfo());
        assertEquals("Mixed Drama", items.get(2).getTitle());
    }
}
