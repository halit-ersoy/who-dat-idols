package com.ses.whodatidols.model;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonProperty;

public class Person {
    private UUID id;
    private String nickname;
    private String name;
    private String surname;
    private String email;
    private String password;
    private boolean isBanned;
    private String banReason;
    private String role;
    private boolean allowMessages = true;
    private boolean isVerified = false;
    private String bio;
    private Instant createdAt;
    private boolean showWatchHistory = true;
    private boolean showLists = true;
    private boolean showComments = true;
    private boolean showRequests = true;
    private boolean isProfilePublic = true;
    private String avatarFrame;
    private String profileTitle;
    private String frameColor;
    private String bannerTheme;
    private String bannerColor1;
    private String bannerColor2;
    private String nickColor;
    private String nickGlow;
    private boolean isDeleted = false;
    private Instant deletedAt;
    private Instant deletionScheduledFor;

    // Default constructor
    public Person() {
    }

    public Person(String nickname, String name, String surname, String email, String password) {
        this.nickname = nickname;
        this.name = name;
        this.surname = surname;
        this.email = email;
        this.password = password;
    }

    // Getters and setters
    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSurname() {
        return surname;
    }

    public void setSurname(String surname) {
        this.surname = surname;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    @JsonProperty("isBanned")
    public boolean isBanned() {
        return isBanned;
    }

    public void setBanned(boolean banned) {
        isBanned = banned;
    }

    public String getBanReason() {
        return banReason;
    }

    public void setBanReason(String banReason) {
        this.banReason = banReason;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public boolean isAllowMessages() {
        return allowMessages;
    }

    public void setAllowMessages(boolean allowMessages) {
        this.allowMessages = allowMessages;
    }

    @JsonProperty("isVerified")
    public boolean isVerified() {
        return isVerified;
    }

    public void setVerified(boolean verified) {
        isVerified = verified;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isShowWatchHistory() {
        return showWatchHistory;
    }

    public void setShowWatchHistory(boolean showWatchHistory) {
        this.showWatchHistory = showWatchHistory;
    }

    public boolean isShowLists() {
        return showLists;
    }

    public void setShowLists(boolean showLists) {
        this.showLists = showLists;
    }

    public boolean isShowComments() {
        return showComments;
    }

    public void setShowComments(boolean showComments) {
        this.showComments = showComments;
    }

    public boolean isShowRequests() {
        return showRequests;
    }

    public void setShowRequests(boolean showRequests) {
        this.showRequests = showRequests;
    }

    @JsonProperty("isProfilePublic")
    public boolean isProfilePublic() {
        return isProfilePublic;
    }

    public void setProfilePublic(boolean profilePublic) {
        isProfilePublic = profilePublic;
    }

    public String getAvatarFrame() {
        return avatarFrame;
    }

    public void setAvatarFrame(String avatarFrame) {
        this.avatarFrame = avatarFrame;
    }

    public String getProfileTitle() {
        return profileTitle;
    }

    public void setProfileTitle(String profileTitle) {
        this.profileTitle = profileTitle;
    }

    public String getFrameColor() {
        return frameColor;
    }

    public void setFrameColor(String frameColor) {
        this.frameColor = frameColor;
    }

    public String getBannerTheme() {
        return bannerTheme;
    }

    public void setBannerTheme(String bannerTheme) {
        this.bannerTheme = bannerTheme;
    }

    public String getBannerColor1() {
        return bannerColor1;
    }

    public void setBannerColor1(String bannerColor1) {
        this.bannerColor1 = bannerColor1;
    }

    public String getBannerColor2() {
        return bannerColor2;
    }

    public void setBannerColor2(String bannerColor2) {
        this.bannerColor2 = bannerColor2;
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

    @JsonProperty("isDeleted")
    public boolean isDeleted() {
        return isDeleted;
    }

    public void setDeleted(boolean deleted) {
        isDeleted = deleted;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Instant deletedAt) {
        this.deletedAt = deletedAt;
    }

    public Instant getDeletionScheduledFor() {
        return deletionScheduledFor;
    }

    public void setDeletionScheduledFor(Instant deletionScheduledFor) {
        this.deletionScheduledFor = deletionScheduledFor;
    }
}