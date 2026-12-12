package com.radr.job.dto;
import com.radr.job.entity.Job;
import jakarta.validation.constraints.*;
public final class Requests {
    private Requests() {}
    public record Profile(@NotNull @Size(max=200) String degree, @Min(1950) @Max(2200) Integer batch,
                   @NotNull @Size(max=2000) String skills, @NotNull @Size(max=200) String preferredLocation, boolean emailReminders) {}
    public record StatusUpdate(@NotNull Job.Status status) {}
    public record Credentials(@NotBlank @Email @Size(max=254) String email, @NotBlank @Size(min=10,max=72) String password) {}
    public record Create(@NotBlank @Size(max=512) String careersUrl,boolean emailAlerts) {}
    public record Settings(boolean enabled,boolean emailAlerts) {}
    public record Input(@NotBlank @Size(max=20000) String text) {}
}
