package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.BadgeRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.service.BadgeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.*;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BadgeControllerTest {

    private BadgeService badgeService;
    private BadgeRepository badgeRepository;
    private PersonRepository personRepository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        badgeService = mock(BadgeService.class);
        badgeRepository = mock(BadgeRepository.class);
        personRepository = mock(PersonRepository.class);
        BadgeController controller = new BadgeController(badgeService, badgeRepository, personRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void servesSecretDoorAndTriggersBadgeForLoggedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        when(personRepository.findUserIdByCookie("valid")).thenReturn(userId);

        mockMvc.perform(get("/gizli-kapi").cookie(new jakarta.servlet.http.Cookie("wdiAuth", "valid")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

        verify(badgeService).triggerSecretDoor(userId);
    }

    @Test
    void ratesSeriesAndTriggersEvaluation() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID seriesId = UUID.randomUUID();
        when(personRepository.findUserIdByCookie("valid")).thenReturn(userId);
        when(badgeRepository.getSeriesRatingSummary(seriesId, userId))
                .thenReturn(new LinkedHashMap<>(Map.of("count", 1, "average", 5.0, "userRating", 5)));
        when(badgeService.getPendingNotifications(userId)).thenReturn(Collections.emptyList());

        mockMvc.perform(post("/api/badges/series-rating")
                        .cookie(new jakarta.servlet.http.Cookie("wdiAuth", "valid"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seriesId\":\"" + seriesId + "\",\"rating\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.userRating").value(5));

        verify(badgeRepository).upsertSeriesRating(userId, seriesId, 5);
        verify(badgeService).evaluateUserBadges(userId);
    }

    @Test
    void grantsFoundersFavoriteWhenFounderFollowsUser() throws Exception {
        UUID founderId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        Person founder = new Person();
        founder.setId(founderId);
        founder.setRole("KURUCU");

        Person target = new Person();
        target.setId(targetId);
        target.setNickname("yildiz");

        when(personRepository.findUserIdByCookie("founder-cookie")).thenReturn(founderId);
        when(personRepository.findById(founderId)).thenReturn(Optional.of(founder));
        when(personRepository.findByNickname("yildiz")).thenReturn(Optional.of(target));
        when(badgeRepository.toggleFollowUser(founderId, targetId, true)).thenReturn(true);

        mockMvc.perform(post("/api/badges/follow/yildiz")
                        .cookie(new jakarta.servlet.http.Cookie("wdiAuth", "founder-cookie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.following").value(true))
                .andExpect(jsonPath("$.foundersFavoriteGranted").value(true));

        verify(badgeService).evaluateUserBadges(targetId);
    }

    @Test
    void enrichesCommentTreeWithShowcaseBadges() throws Exception {
        com.ses.whodatidols.repository.CommentRepository commentRepository = mock(com.ses.whodatidols.repository.CommentRepository.class);
        com.ses.whodatidols.service.WebPushOutboxService pushService = mock(com.ses.whodatidols.service.WebPushOutboxService.class);
        CommentController commentController = new CommentController(commentRepository, pushService, badgeService, badgeRepository, personRepository);
        MockMvc commentMvc = MockMvcBuilders.standaloneSetup(commentController).build();

        UUID authorId = UUID.randomUUID();
        UUID replyAuthorId = UUID.randomUUID();

        com.ses.whodatidols.viewmodel.CommentViewModel reply = new com.ses.whodatidols.viewmodel.CommentViewModel();
        reply.setId(UUID.randomUUID());
        reply.setAuthorId(replyAuthorId);
        reply.setNickname("yanitci");
        reply.setComment("Güzel bölüm");

        com.ses.whodatidols.viewmodel.CommentViewModel parent = new com.ses.whodatidols.viewmodel.CommentViewModel();
        parent.setId(UUID.randomUUID());
        parent.setAuthorId(authorId);
        parent.setNickname("yorumcu");
        parent.setComment("Harika dizi");
        parent.setReplies(List.of(reply));

        when(commentRepository.getComments("test-id", null)).thenReturn(List.of(parent));
        when(badgeRepository.getShowcaseBadgesForUsers(Set.of(authorId, replyAuthorId), 2))
                .thenReturn(Map.of(
                        authorId, List.of(Map.of("code", "comment_master", "name", "Yorum Ustası", "icon", "fa-comments", "colorHex", "#00e5ff")),
                        replyAuthorId, List.of(Map.of("code", "first_step", "name", "İlk Adım", "icon", "fa-shoe-prints", "colorHex", "#1ed760"))
                ));

        commentMvc.perform(get("/api/video/comments").param("id", "test-id"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].badges[0].code").value("comment_master"))
                .andExpect(jsonPath("$[0].replies[0].badges[0].code").value("first_step"));
    }

    @Test
    void updatesAndClearsWatchStatusViaEndpoints() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID episodeId = UUID.randomUUID();
        UUID seriesId = UUID.randomUUID();

        when(personRepository.findUserIdByCookie("valid-cookie")).thenReturn(userId);
        when(badgeRepository.getWatchStatusForContent(userId, episodeId))
                .thenReturn(Map.of("resolvedContentId", episodeId.toString(), "resolvedContentType", "episode", "status", "WATCHING"));
        when(badgeRepository.upsertWatchStatus(userId, episodeId, "COMPLETED"))
                .thenReturn(Map.of("resolvedContentId", episodeId.toString(), "resolvedContentType", "episode", "status", "COMPLETED"));

        Map<String, Object> clearedMap = new java.util.LinkedHashMap<>();
        clearedMap.put("resolvedContentId", episodeId.toString());
        clearedMap.put("resolvedContentType", "episode");
        clearedMap.put("status", null);
        when(badgeRepository.deleteWatchStatus(userId, episodeId)).thenReturn(clearedMap);
        when(badgeService.evaluateUserBadges(userId)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/watch-status")
                        .param("contentId", episodeId.toString())
                        .cookie(new jakarta.servlet.http.Cookie("wdiAuth", "valid-cookie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.status").value("WATCHING"))
                .andExpect(jsonPath("$.resolvedContentId").value(episodeId.toString()))
                .andExpect(jsonPath("$.resolvedContentType").value("episode"));

        when(badgeRepository.getEpisodeWatchStatusesBySeries(userId, seriesId))
                .thenReturn(Map.of(episodeId.toString(), "COMPLETED"));

        mockMvc.perform(get("/api/watch-status/series/" + seriesId)
                        .cookie(new jakarta.servlet.http.Cookie("wdiAuth", "valid-cookie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.statuses['" + episodeId + "']").value("COMPLETED"));

        mockMvc.perform(post("/api/watch-status")
                        .cookie(new jakarta.servlet.http.Cookie("wdiAuth", "valid-cookie"))
                        .contentType("application/json")
                        .content("{\"contentId\":\"" + episodeId + "\",\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(post("/api/watch-status")
                        .cookie(new jakarta.servlet.http.Cookie("wdiAuth", "valid-cookie"))
                        .contentType("application/json")
                        .content("{\"contentId\":\"" + episodeId + "\",\"status\":\"NONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status").value(""));

        verify(badgeService, times(2)).evaluateUserBadges(userId);
    }

    @Test
    void adminBadgeControlEndpointsSearchGrantRevokeAndBulkGrant() throws Exception {
        UUID userId = UUID.randomUUID();
        Person user = new Person();
        user.setId(userId);
        user.setNickname("halit");

        when(badgeService.getAdminCatalogStats()).thenReturn(Map.of(
                "success", true,
                "overview", Map.of("totalDefinitions", 37, "totalAwarded", 5)
        ));
        when(badgeRepository.searchUsersForBadgeAdmin("hal")).thenReturn(List.of(
                Map.of("id", userId.toString(), "nickname", "halit", "badgeCount", 3)
        ));
        when(personRepository.findById(userId)).thenReturn(Optional.of(user));
        when(personRepository.findByNickname("halit")).thenReturn(Optional.of(user));
        when(badgeService.adminGrantBadge(userId, "lucky_star")).thenReturn(true);
        when(badgeService.adminRevokeBadge(userId, "lucky_star")).thenReturn(true);
        when(badgeService.getAdminUserBadges(userId)).thenReturn(new java.util.LinkedHashMap<>(Map.of(
                "success", true,
                "unlockedCount", 4,
                "totalCount", 37
        )));

        mockMvc.perform(get("/admin/badges/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.totalDefinitions").value(37));

        mockMvc.perform(get("/admin/badges/users/search").param("q", "hal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users[0].nickname").value("halit"));

        mockMvc.perform(post("/admin/badges/grant")
                        .contentType("application/json")
                        .content("{\"userId\":\"" + userId + "\",\"badgeCode\":\"lucky_star\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.newlyGranted").value(true));

        mockMvc.perform(post("/admin/badges/revoke")
                        .contentType("application/json")
                        .content("{\"userId\":\"" + userId + "\",\"badgeCode\":\"lucky_star\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.removed").value(true));

        mockMvc.perform(post("/admin/badges/bulk-grant")
                        .contentType("application/json")
                        .content("{\"badgeCode\":\"lucky_star\",\"nicknames\":\"halit, olmayan\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.grantedUsers[0]").value("halit"))
                .andExpect(jsonPath("$.notFoundUsers[0]").value("olmayan"));
    }

    @Test
    void adminBadgeControlEndpointsRouteBlDiziPlatformCorrectly() throws Exception {
        UUID userId = UUID.randomUUID();
        Person user = new Person();
        user.setId(userId);
        user.setNickname("blfan");

        when(personRepository.findById(userId)).thenReturn(Optional.of(user));
        when(badgeService.getAdminUserBadges(userId, "bldizi")).thenReturn(new java.util.LinkedHashMap<>(Map.of(
                "success", true,
                "platform", "bldizi",
                "unlockedCount", 2,
                "totalCount", 37
        )));
        when(badgeService.adminGrantBadge(userId, "lucky_star", "bldizi")).thenReturn(true);
        when(badgeService.adminRevokeBadge(userId, "lucky_star", "bldizi")).thenReturn(true);

        mockMvc.perform(get("/admin/badges/user/" + userId).param("platform", "bldizi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.platform").value("bldizi"));

        mockMvc.perform(post("/admin/badges/grant")
                        .contentType("application/json")
                        .content("{\"userId\":\"" + userId + "\",\"badgeCode\":\"lucky_star\",\"platform\":\"bldizi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.newlyGranted").value(true));

        mockMvc.perform(post("/admin/badges/revoke")
                        .contentType("application/json")
                        .content("{\"userId\":\"" + userId + "\",\"badgeCode\":\"lucky_star\",\"platform\":\"bldizi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.removed").value(true));

        mockMvc.perform(post("/admin/badges/recalculate/" + userId).param("platform", "bldizi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.platform").value("bldizi"));

        verify(badgeService).evaluateUserBadges(userId, "bldizi");
    }
}
