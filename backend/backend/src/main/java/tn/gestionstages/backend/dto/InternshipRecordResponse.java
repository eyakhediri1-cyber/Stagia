package tn.gestionstages.backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import tn.gestionstages.backend.entity.InternshipRecord;
import tn.gestionstages.backend.entity.JuryMember;
import tn.gestionstages.backend.entity.StageStatus;

public record InternshipRecordResponse(
    Long id,
    Long applicationId,
    String offerTitle,
    String studentName,
    StageStatus status,
    String studentInformation,
    String academicSupervisor,
    String directorValidation,
    String juryPresident,
    String juryReporter,
    Long juryPresidentTeacherId,
    Long juryReporterTeacherId,
    LocalDate defenseDate,
    String defenseLocation,
    String finalDecision,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
    public static InternshipRecordResponse from(InternshipRecord record) {
        JuryMember presidentMember = record.getJuryPresidentMember();
        JuryMember reporterMember = record.getJuryReporterMember();

        return new InternshipRecordResponse(
            record.getId(),
            record.getApplication().getId(),
            record.getApplication().getOffer().getTitle(),
            record.getApplication().getStudent().getUser().getFullName(),
            record.getStatus(),
            record.getStudentInformation(),
            record.getAcademicSupervisor(),
            record.getDirectorValidation(),
            record.getJuryPresidentName(),
            record.getJuryReporterName(),
            presidentMember != null ? presidentMember.getTeacher().getId() : null,
            reporterMember != null ? reporterMember.getTeacher().getId() : null,
            record.getDefenseDate(),
            record.getDefenseLocation(),
            record.getFinalDecision(),
            record.getCreatedAt(),
            record.getUpdatedAt()
        );
    }
}
