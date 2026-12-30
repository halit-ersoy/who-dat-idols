package com.ses.whodatidols.viewmodel;

import java.time.Instant;

public class CommentViewModel {
    private java.util.UUID id;
    private java.util.UUID parentId;
    private String nickname;
    private String comment;
    private Instant date;
    private boolean spoiler;
    private int likeCount;
    private boolean likedByCurrentUser;
    private boolean author;
    private boolean verified;
    private java.util.List<CommentViewModel> replies;
    private java.util.List<java.util.Map<String, Object>> badges;

    public java.util.UUID getId() {
        return id;
    }

    public void setId(java.util.UUID id) {
        this.id = id;
    }

    public java.util.UUID getParentId() {
        return parentId;
    }

    public void setParentId(java.util.UUID parentId) {
        this.parentId = parentId;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Instant getDate() {
        return date;
    }

    public void setDate(Instant date) {
        this.date = date;
    }

    public boolean isSpoiler() {
        return spoiler;
    }

    public void setSpoiler(boolean spoiler) {
        this.spoiler = spoiler;
    }

    public int getLikeCount() {
        return likeCount;
    }

    public void setLikeCount(int likeCount) {
        this.likeCount = likeCount;
    }

    public boolean isLikedByCurrentUser() {
        return likedByCurrentUser;
    }

    public void setLikedByCurrentUser(boolean likedByCurrentUser) {
        this.likedByCurrentUser = likedByCurrentUser;
    }

    public java.util.List<CommentViewModel> getReplies() {
        return replies;
    }

    public void setReplies(java.util.List<CommentViewModel> replies) {
        this.replies = replies;
    }

    public boolean isAuthor() {
        return author;
    }

    public void setAuthor(boolean author) {
        this.author = author;
    }

    private boolean approved;

    public boolean isApproved() {
        return approved;
    }

    public void setApproved(boolean approved) {
        this.approved = approved;
    }

    private java.util.UUID contentId;

    public java.util.UUID getContentId() {
        return contentId;
    }

    public void setContentId(java.util.UUID contentId) {
        this.contentId = contentId;
    }

    private String contentName;

    public String getContentName() {
        return contentName;
    }

    public void setContentName(String contentName) {
        this.contentName = contentName;
    }

    private String contentSlug;

    public String getContentSlug() {
        return contentSlug;
    }

    public void setContentSlug(String contentSlug) {
        this.contentSlug = contentSlug;
    }

    private String role;

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    private java.util.UUID authorId;

    public java.util.UUID getAuthorId() {
        return authorId;
    }

    public void setAuthorId(java.util.UUID authorId) {
        this.authorId = authorId;
    }

    public boolean isVerified() {
        return verified;
    }

    public void setVerified(boolean verified) {
        this.verified = verified;
    }

    public java.util.List<java.util.Map<String, Object>> getBadges() {
        return badges;
    }

    public void setBadges(java.util.List<java.util.Map<String, Object>> badges) {
        this.badges = badges;
    }

    private String moderationStatus;
    private String moderationReason;
    private String aiNote;
    private Double moderationConfidence;
    private String nickColor;
    private String nickGlow;
    private boolean orphan;
    private String contentTitleSnapshot;
    private String contentSlugSnapshot;

    public boolean isOrphan() {
        return orphan;
    }

    public void setOrphan(boolean orphan) {
        this.orphan = orphan;
    }

    public String getContentTitleSnapshot() {
        return contentTitleSnapshot;
    }

    public void setContentTitleSnapshot(String contentTitleSnapshot) {
        this.contentTitleSnapshot = contentTitleSnapshot;
    }

    public String getContentSlugSnapshot() {
        return contentSlugSnapshot;
    }

    public void setContentSlugSnapshot(String contentSlugSnapshot) {
        this.contentSlugSnapshot = contentSlugSnapshot;
    }

    public String getNickColor() {
        return nickColor;
    }

    public void setNickColor(String nickColor) {
        this.nickColor = nickColor;
    }

    public String getNickGlow() {
        return nickGlow;
    }

    public void setNickGlow(String nickGlow) {
        this.nickGlow = nickGlow;
    }

    public String getModerationStatus() {
        return moderationStatus;
    }

    public void setModerationStatus(String moderationStatus) {
        this.moderationStatus = moderationStatus;
    }

    public String getModerationReason() {
        return moderationReason;
    }

    public void setModerationReason(String moderationReason) {
        this.moderationReason = moderationReason;
    }

    public String getAiNote() {
        return aiNote;
    }

    public void setAiNote(String aiNote) {
        this.aiNote = aiNote;
    }

    public Double getModerationConfidence() {
        return moderationConfidence;
    }

    public void setModerationConfidence(Double moderationConfidence) {
        this.moderationConfidence = moderationConfidence;
    }
}
