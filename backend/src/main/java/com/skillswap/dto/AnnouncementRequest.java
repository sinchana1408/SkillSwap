package com.skillswap.dto;
import com.skillswap.entity.SystemAnnouncement.Kind;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
public record AnnouncementRequest(@NotNull UUID requestKey,@NotNull Kind kind) {}
