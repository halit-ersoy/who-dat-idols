package com.ses.whodatidols.controller;

import com.ses.whodatidols.repository.BadgeRepository;
import com.ses.whodatidols.repository.CommentRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.service.BadgeService;
import com.ses.whodatidols.service.CommentModerationService;
import com.ses.whodatidols.service.CommentReplyNotificationService;
import com.ses.whodatidols.service.WebPushOutboxService;
import com.ses.whodatidols.service.WhatsAppAlertService;
import com.ses.whodatidols.viewmodel.CommentViewModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/video")
public class CommentController {

    private final CommentRepository commentRepository;
    private final WebPushOutboxService webPushOutboxService;
    private final BadgeService badgeService;
    private final BadgeRepository badgeRepository;
    private final PersonRepository personRepository;
    private final CommentModerationService commentModerationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CommentReplyNotificationService commentReplyNotificationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private WhatsAppAlertService whatsAppAlertService;

    public CommentController(CommentRepository commentRepository,
                             WebPushOutboxService webPushOutboxService,
                             BadgeService badgeService,
                             BadgeRepository badgeRepository,
                             PersonRepository personRepository) {
        this(commentRepository, webPushOutboxService, badgeService, badgeRepository, personRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CommentController(CommentRepository commentRepository,
                             WebPushOutboxService webPushOutboxService,
                             BadgeService badgeService,
                             BadgeRepository badgeRepository,
                             PersonRepository personRepository,
                             CommentModerationService commentModerationService) {
        this.commentRepository = commentRepository;
        this.webPushOutboxService = webPushOutboxService;
        this.badgeService = badgeService;
        this.badgeRepository = badgeRepository;
        this.personRepository = personRepository;
        this.commentModerationService = commentModerationService;
    }

    @GetMapping("/comments")
    public ResponseEntity<List<CommentViewModel>> getComments(
            @RequestParam("id") String id,
            @CookieValue(value = "wdiAuth", required = false) String cookie) {
        try {
            List<CommentViewModel> comments = commentRepository.getComments(id, cookie);
            enrichCommentsWithBadges(comments);
            return ResponseEntity.ok(comments);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private void enrichCommentsWithBadges(List<CommentViewModel> comments) {
        if (comments == null || comments.isEmpty()) return;
        Set<UUID> authorIds = new HashSet<>();
        collectAuthorIds(comments, authorIds);
        if (authorIds.isEmpty()) return;

        Map<UUID, List<Map<String, Object>>> badgesMap = badgeRepository.getShowcaseBadgesForUsers(authorIds, 2);
        applyBadgesToTree(comments, badgesMap);
    }

    private void collectAuthorIds(List<CommentViewModel> list, Set<UUID> out) {
        for (CommentViewModel c : list) {
            if (c.getAuthorId() != null) out.add(c.getAuthorId());
            if (c.getReplies() != null && !c.getReplies().isEmpty()) {
                collectAuthorIds(c.getReplies(), out);
            }
        }
    }

    private void applyBadgesToTree(List<CommentViewModel> list, Map<UUID, List<Map<String, Object>>> badgesMap) {
        for (CommentViewModel c : list) {
            if (c.getAuthorId() != null) {
                c.setBadges(badgesMap.getOrDefault(c.getAuthorId(), Collections.emptyList()));
            } else {
                c.setBadges(Collections.emptyList());
            }
            if (c.getReplies() != null && !c.getReplies().isEmpty()) {
                applyBadgesToTree(c.getReplies(), badgesMap);
            }
        }
    }

    @PostMapping("/comment")
    public ResponseEntity<Void> addComment(
            @RequestParam("id") String id,
            @RequestParam(value = "spoiler", defaultValue = "false") boolean spoiler,
            @RequestParam(value = "parentId", required = false) UUID parentId,
            @RequestBody String text,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {

        if (cookie == null || cookie.trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        try {
            UUID uid = personRepository.findUserIdByCookie(cookie);
            UUID newCommentId;
            boolean approvedImmediately;
            if (commentModerationService != null) {
                CommentModerationService.PreFilterResult pre = commentModerationService.evaluatePreFilter(uid, text);
                approvedImmediately = pre.approved();
                newCommentId = commentRepository.addCommentWithModeration(
                        id, cookie, text, spoiler, parentId,
                        pre.approved(), pre.status(), pre.reason(), pre.note(), pre.confidence());
            } else {
                newCommentId = commentRepository.addComment(id, cookie, text, spoiler, parentId);
                approvedImmediately = false;
            }
            if (parentId != null) {
                // If comment is auto-approved (e.g. staff), dispatch Web Push & in-site notifications
                webPushOutboxService.enqueueCommentReplyNotification(newCommentId);
                if (approvedImmediately && commentReplyNotificationService != null) {
                    commentReplyNotificationService.notifyInSiteAndRealtime(newCommentId);
                }
            }
            if (uid != null && approvedImmediately) badgeService.evaluateUserBadges(uid);
            if (whatsAppAlertService != null) {
                whatsAppAlertService.notifyCommentIfAdminDirectedAsync(uid, id, parentId, text);
            }
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            if (e.getMessage() != null && e.getMessage().contains("Unauthorized or Banned")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/comment/like")
    public ResponseEntity<Void> likeComment(
            @RequestParam("commentId") UUID commentId,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {

        if (cookie == null || cookie.trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        try {
            commentRepository.likeComment(commentId, cookie);
            UUID uid = personRepository.findUserIdByCookie(cookie);
            if (uid != null) badgeService.evaluateUserBadges(uid);
            return ResponseEntity.ok().build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @DeleteMapping("/comment")
    public ResponseEntity<Void> deleteComment(
            @RequestParam("commentId") UUID commentId,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {

        if (cookie == null || cookie.trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        try {
            boolean deleted = commentRepository.deleteComment(commentId, cookie);
            if (deleted) {
                return ResponseEntity.ok().build();
            } else {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
