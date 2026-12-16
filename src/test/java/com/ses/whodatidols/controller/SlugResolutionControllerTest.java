package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Series;
import com.ses.whodatidols.repository.MovieRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.repository.SeriesRepository;
import com.ses.whodatidols.repository.SystemSettingRepository;
import com.ses.whodatidols.service.CustomPageService;
import com.ses.whodatidols.service.LoginAttemptService;
import com.ses.whodatidols.service.MovieService;
import com.ses.whodatidols.service.SeoService;
import com.ses.whodatidols.service.SeriesService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SlugResolutionControllerTest {

    private SeriesRepository seriesRepository;
    private MovieRepository movieRepository;
    private SeriesService seriesService;
    private MovieService movieService;
    private SeoService seoService;
    private CustomPageService customPageService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        PersonRepository personRepository = mock(PersonRepository.class);
        movieService = mock(MovieService.class);
        seriesService = mock(SeriesService.class);
        movieRepository = mock(MovieRepository.class);
        seriesRepository = mock(SeriesRepository.class);
        SystemSettingRepository systemSettingRepository = mock(SystemSettingRepository.class);
        LoginAttemptService loginAttemptService = mock(LoginAttemptService.class);
        HttpServletRequest request = mock(HttpServletRequest.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        customPageService = mock(CustomPageService.class);
        when(customPageService.findActiveBySlug(anyString())).thenReturn(Optional.empty());

        seoService = new SeoService(seriesRepository, movieRepository, jdbcTemplate);
        HomeController controller = new HomeController(
                personRepository,
                movieService,
                seriesService,
                movieRepository,
                seriesRepository,
                systemSettingRepository,
                loginAttemptService,
                request,
                jdbcTemplate,
                seoService,
                customPageService
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void coffeeAndVanillaMatchesSlugRouteDirectlyWhenInDb() throws Exception {
        Series series = new Series();
        series.setId(UUID.randomUUID());
        series.setName("Coffee & Vanilla");
        series.setSlug("coffee-&-vanilla");

        when(seriesService.isBlSlug("coffee-&-vanilla")).thenReturn(false);
        when(movieService.isBlSlug("coffee-&-vanilla")).thenReturn(false);
        when(seriesService.isValidSlug("coffee-&-vanilla")).thenReturn(true);
        when(seriesRepository.findSeriesBySlug("coffee-&-vanilla")).thenReturn(series);

        mockMvc.perform(get("/coffee-&-vanilla"))
                .andExpect(status().isOk());
    }

    @Test
    void coffeeAndVanillaRedirects301ToNormalizedSlugWhenDbUsesCoffeeVanilla() throws Exception {
        Series series = new Series();
        series.setId(UUID.randomUUID());
        series.setName("Coffee & Vanilla");
        series.setSlug("coffee-vanilla");
        series.setHidden(false);

        when(seriesService.isBlSlug("coffee-&-vanilla")).thenReturn(false);
        when(movieService.isBlSlug("coffee-&-vanilla")).thenReturn(false);
        when(seriesService.isValidSlug("coffee-&-vanilla")).thenReturn(false);
        when(movieService.isValidSlug("coffee-&-vanilla")).thenReturn(false);
        when(seriesRepository.findSeriesBySlug("coffee-vanilla")).thenReturn(series);

        assertEquals("coffee-vanilla", seoService.resolveCanonicalSlug("coffee-&-vanilla"));

        mockMvc.perform(get("/coffee-&-vanilla"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/coffee-vanilla"));
    }
}
