package tn.gestionstages.backend.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InternshipRecordRequest(
    @NotBlank(message = "Student information is mandatory")
    @Size(max = 255, message = "Student information must not exceed 255 characters")
    String studentInformation,

    @NotBlank(message = "Academic supervisor is mandatory")
    @Size(max = 255, message = "Academic supervisor must not exceed 255 characters")
    String academicSupervisor,

    @NotBlank(message = "Director validation is mandatory")
    @Size(max = 255, message = "Director validation must not exceed 255 characters")
    String directorValidation,

    @NotNull(message = "Jury president teacher ID is mandatory")
    Long juryPresidentTeacherId,

    @NotNull(message = "Jury reporter teacher ID is mandatory")
    Long juryReporterTeacherId,

    @NotNull(message = "Defense date is mandatory")
    LocalDate defenseDate,

    @NotBlank(message = "Defense location is mandatory")
    @Size(max = 255, message = "Defense location must not exceed 255 characters")
    String defenseLocation,

    @NotBlank(message = "Final decision is mandatory")
    @Size(max = 255, message = "Final decision must not exceed 255 characters")
    String finalDecision
) {}
