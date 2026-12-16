package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.*;
import com.ses.whodatidols.service.*;
import com.ses.whodatidols.util.FFmpegUtils;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminCommentReplyControllerTest {

    private PersonRepository personRepository;
    private CommentRepository commentRepository;
    private WebPushOutboxService webPushOutboxService;
    private CommentReplyNotificationService commentReplyNotificationService;
    private BadgeService badgeService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        personRepository = mock(PersonRepository.class);
        commentRepository = mock(CommentRepository.class);
        webPushOutboxService = mock(WebPushOutboxService.class);
        commentReplyNotificationService = mock(CommentReplyNotificationService.class);
        badgeService = mock(BadgeService.class);

        AdminController controller = new AdminController(
                mock(MovieService.class),
                mock(SeriesService.class),
                mock(TvMazeService.class),
                mock(JdbcTemplate.class),
                mock(VideoSourceRepository.class),
                personRepository,
                commentRepository,
                mock(HeroRepository.class),
                mock(TranslationService.class),
                mock(FeedbackRepository.class),
                mock(SecurityViolationRepository.class),
                mock(BannedIpRepository.class),
                mock(MessageRepository.class),
                mock(SystemSettingRepository.class),
                mock(CacheManager.class),
                mock(SeriesRepository.class),
                mock(TrafficStatsService.class),
                mock(FFmpegUtils.class),
                mock(AdService.class),
                mock(CastSyncService.class),
                mock(ContentRequestRepository.class),
                mock(StreamLiveService.class)
        );
        ReflectionTestUtils.setField(controller, "webPushOutboxService", webPushOutboxService);
        ReflectionTestUtils.setField(controller, "commentReplyNotificationService", commentReplyNotificationService);
        ReflectionTestUtils.setField(controller, "badgeService", badgeService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void replyToPendingCommentApprovesParentInsertsAdminReplyAndDispatchesNotifications() throws Exception {
        UUID parentId = UUID.randomUUID();
        UUID contentId = UUID.randomUUID();
        UUID parentUserId = UUID.randomUUID();
        UUID adminUserId = UUID.randomUUID();
        UUID replyId = UUID.randomUUID();

        Map<String, Object> parentSummary = new HashMap<>();
        parentSummary.put("ID", parentId.toString());
        parentSummary.put("ContentId", contentId.toString());
        parentSummary.put("UserId", parentUserId.toString());
        parentSummary.put("IsApproved", false);
        parentSummary.put("Nickname", "merakli");

        Person founder = new Person();
        founder.setId(adminUserId);
        founder.setNickname("Stayberry");
        founder.setRole("KURUCU");
        founder.setBanned(false);

        when(commentRepository.findCommentSummary(parentId)).thenReturn(parentSummary);
        when(personRepository.findUserIdByCookie("staff-cookie")).thenReturn(adminUserId);
        when(personRepository.findById(adminUserId)).thenReturn(Optional.of(founder));
        when(commentRepository.addAdminReply(contentId, adminUserId, "Stayberry", "Bu hafta eklenecek!", false, parentId))
                .thenReturn(replyId);

        mockMvc.perform(post("/admin/comment-moderation/reply")
                        .principal(new TestingAuthenticationToken("admin", null, "ROLE_SUPER_ADMIN"))
                        .cookie(new Cookie("wdiAuth", "staff-cookie"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":\"" + parentId + "\",\"text\":\"Bu hafta eklenecek!\",\"spoiler\":false,\"approveParent\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.replyId").value(replyId.toString()))
                .andExpect(jsonPath("$.replierNickname").value("Stayberry"))
                .andExpect(jsonPath("$.approvedParent").value(true));

        verify(commentRepository).approveComment(parentId);
        verify(badgeService).evaluateUserBadges(parentUserId);
        verify(webPushOutboxService).enqueueCommentReplyNotification(replyId);
        verify(commentReplyNotificationService).notifyInSiteAndRealtime(replyId);
        verify(badgeService).evaluateUserBadges(adminUserId);
    }

    @Test
    void replyRejectsBlankText() throws Exception {
        UUID parentId = UUID.randomUUID();

        mockMvc.perform(post("/admin/comment-moderation/reply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":\"" + parentId + "\",\"text\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
