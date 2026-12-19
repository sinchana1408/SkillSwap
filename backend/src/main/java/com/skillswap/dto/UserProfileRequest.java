package com.skillswap.dto;
import com.skillswap.entity.LearningMode;
import jakarta.validation.constraints.*;
import java.util.Set;
public record UserProfileRequest(@NotBlank @Size(max=100) String displayName,
    @Size(max=1000) String bio, @NotBlank @Size(max=64) String timezone,
    @Pattern(regexp="[A-Za-z0-9_]{3,32}") String username,
    @Size(max=20) Set<@NotBlank @Size(max=35) String> languages, LearningMode preferredLearningMode) {
    public UserProfileRequest(String name,String bio,String timezone) { this(name,bio,timezone,null,null,null); }
    @AssertTrue(message="must be a valid IANA timezone")
    public boolean isTimezoneValid() { return timezone!=null && java.time.ZoneId.getAvailableZoneIds().contains(timezone); }
}
