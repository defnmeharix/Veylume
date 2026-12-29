package com.fraudgpt.backend.user;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "default_model", length = 150)
    private String defaultModel;

    @Column(length = 20)
    private String theme = "dark";

    @Column(length = 10)
    private String language = "ta-IN";

    @Column(name = "voice_name", length = 150)
    private String voiceName;

    @Column(name = "hands_free")
    private boolean handsFree;

    @Column(name = "auto_speak")
    private boolean autoSpeak;

    @Column(name = "token_version", nullable = false)
    private long tokenVersion;

    public User() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getDefaultModel() { return defaultModel; }
    public void setDefaultModel(String defaultModel) { this.defaultModel = defaultModel; }
    public String getTheme() { return theme; }
    public void setTheme(String theme) { this.theme = theme; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getVoiceName() { return voiceName; }
    public void setVoiceName(String voiceName) { this.voiceName = voiceName; }
    public boolean isHandsFree() { return handsFree; }
    public void setHandsFree(boolean handsFree) { this.handsFree = handsFree; }
    public boolean isAutoSpeak() { return autoSpeak; }
    public void setAutoSpeak(boolean autoSpeak) { this.autoSpeak = autoSpeak; }
    public long getTokenVersion() { return tokenVersion; }
    public void incrementTokenVersion() { this.tokenVersion++; }
}