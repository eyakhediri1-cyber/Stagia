package tn.gestionstages.backend.service;

import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityNotFoundException;
import tn.gestionstages.backend.dto.InternshipRecordRequest;
import tn.gestionstages.backend.entity.AppUser;
import tn.gestionstages.backend.entity.InternshipApplication;
import tn.gestionstages.backend.entity.InternshipRecord;
import tn.gestionstages.backend.entity.JuryMember;
import tn.gestionstages.backend.entity.JuryRole;
import tn.gestionstages.backend.entity.StageStatus;
import tn.gestionstages.backend.entity.Teacher;
import tn.gestionstages.backend.enums.ApplicationStatus;
import tn.gestionstages.backend.enums.Role;
import tn.gestionstages.backend.repository.InternshipApplicationRepository;
import tn.gestionstages.backend.repository.InternshipRecordRepository;
import tn.gestionstages.backend.repository.JuryMemberRepository;
import tn.gestionstages.backend.repository.TeacherRepository;

@Service
@Transactional
public class InternshipRecordService {
    private final InternshipRecordRepository recordRepository;
    private final InternshipApplicationRepository applicationRepository;
    private final TeacherRepository teacherRepository;
    private final JuryMemberRepository juryMemberRepository;
    private final NotificationService notificationService;

    public InternshipRecordService(InternshipRecordRepository recordRepository,
                                   InternshipApplicationRepository applicationRepository,
                                   TeacherRepository teacherRepository,
                                   JuryMemberRepository juryMemberRepository,
                                   NotificationService notificationService) {
        this.recordRepository = recordRepository;
        this.applicationRepository = applicationRepository;
        this.teacherRepository = teacherRepository;
        this.juryMemberRepository = juryMemberRepository;
        this.notificationService = notificationService;
    }

    public InternshipRecord createFromAcceptedApplication(Long applicationId, AppUser user){
        InternshipApplication application=applicationRepository.findById(applicationId).orElseThrow(()->new EntityNotFoundException("Candidature introuvable"));
        if(application.getStatus()!=ApplicationStatus.ACCEPTED) throw new IllegalStateException("Seule une candidature acceptée peut créer un dossier de stage");
        boolean owner=application.getStudent().getUser().getId().equals(user.getId());
        boolean company=application.getOffer().getCompany().getUser().getId().equals(user.getId());
        boolean adminLike = user.getRole() == Role.ADMIN
                || user.getRole() == Role.DEPARTMENT_SECRETARY
                || user.getRole() == Role.HEAD_OF_DEPARTMENT
                || user.getRole() == Role.INSTITUTION_DIRECTOR;
        if(!owner&&!company&&!adminLike) throw new AccessDeniedException("Accès refusé");
        if(recordRepository.findByApplicationId(applicationId).isPresent()) throw new IllegalStateException("Dossier de stage déjà créé");
        InternshipRecord record=new InternshipRecord();record.setApplication(application);record.setStatus(StageStatus.APPLICATION_ACCEPTED);
        return recordRepository.save(record);
    }

    public InternshipRecord updateStudentInformation(Long recordId, AppUser user, InternshipRecordRequest request){
        if (request.studentInformation()==null || request.studentInformation().isBlank()) throw new IllegalArgumentException("Les informations du stage sont obligatoires");
        InternshipRecord record=findRecord(recordId);
        requireStudent(record,user);
        requireStatus(record, StageStatus.APPLICATION_ACCEPTED);
        record.setStudentInformation(request.studentInformation().trim());record.setStatus(StageStatus.INFORMATION_COMPLETED);
        notificationService.create(record.getApplication().getOffer().getCompany().getUser(),"STAGE_INFORMATION","Informations du stage renseignées.","/company/applications");
        return recordRepository.save(record);
    }

    public InternshipRecord assignSupervisor(Long recordId, AppUser user, InternshipRecordRequest request){
        if(request.academicSupervisor()==null || request.academicSupervisor().isBlank()) throw new IllegalArgumentException("L'encadrant pédagogique est obligatoire");
        InternshipRecord record=findRecord(recordId);requireCompanyOrAdmin(record,user);requireStatus(record,StageStatus.INFORMATION_COMPLETED);
        record.setAcademicSupervisor(request.academicSupervisor().trim());record.setStatus(StageStatus.SUPERVISOR_ASSIGNED);return recordRepository.save(record);
    }

    public InternshipRecord directorValidate(Long recordId, AppUser user, InternshipRecordRequest request){
        if(request.directorValidation()==null || request.directorValidation().isBlank()) throw new IllegalArgumentException("La validation du directeur est obligatoire");
        InternshipRecord record=findRecord(recordId);
        if(!isAdminLike(user)) throw new AccessDeniedException("Réservé à l’administration/direction");
        requireStatus(record,StageStatus.SUPERVISOR_ASSIGNED);
        record.setDirectorValidation(request.directorValidation().trim());record.setStatus(StageStatus.DIRECTOR_VALIDATED);return recordRepository.save(record);
    }

    public InternshipRecord scheduleDefense(Long recordId, AppUser user, InternshipRecordRequest request){
        if(request.juryPresidentTeacherId()==null || request.juryReporterTeacherId()==null) throw new IllegalArgumentException("Le président et le rapporteur sont obligatoires");
        if(request.defenseDate()==null) throw new IllegalArgumentException("La date de soutenance est obligatoire");
        InternshipRecord record=findRecord(recordId);if(!isAdminLike(user)) throw new AccessDeniedException("Réservé à l’administration");requireStatus(record,StageStatus.DIRECTOR_VALIDATED);

        Teacher presidentTeacher = teacherRepository.findById(request.juryPresidentTeacherId())
                .orElseThrow(() -> new EntityNotFoundException("Enseignant président introuvable"));
        Teacher reporterTeacher = teacherRepository.findById(request.juryReporterTeacherId())
                .orElseThrow(() -> new EntityNotFoundException("Enseignant rapporteur introuvable"));

        if (presidentTeacher.getId().equals(reporterTeacher.getId())) {
            throw new IllegalArgumentException("Le président et le rapporteur doivent être des enseignants différents");
        }

        // Remove existing jury members for this record
        juryMemberRepository.deleteByInternshipRecordId(record.getId());

        // Create jury president
        JuryMember presidentMember = new JuryMember();
        presidentMember.setInternshipRecord(record);
        presidentMember.setTeacher(presidentTeacher);
        presidentMember.setRole(JuryRole.PRESIDENT);
        juryMemberRepository.save(presidentMember);

        // Create jury reporter
        JuryMember reporterMember = new JuryMember();
        reporterMember.setInternshipRecord(record);
        reporterMember.setTeacher(reporterTeacher);
        reporterMember.setRole(JuryRole.REPORTER);
        juryMemberRepository.save(reporterMember);

        // Update record with new references (keep deprecated fields for backward compatibility)
        record.setJuryPresidentMember(presidentMember);
        record.setJuryReporterMember(reporterMember);
        record.setJuryPresident(presidentTeacher.getUser().getFullName());
        record.setJuryReporter(reporterTeacher.getUser().getFullName());
        record.setDefenseDate(request.defenseDate());
        record.setDefenseLocation(request.defenseLocation());
        record.setStatus(StageStatus.DEFENSE_SCHEDULED);

        return recordRepository.save(record);
    }

    public InternshipRecord finalize(Long recordId, AppUser user, InternshipRecordRequest request){
        if(request.finalDecision()==null || request.finalDecision().isBlank()) throw new IllegalArgumentException("La décision finale est obligatoire");
        InternshipRecord record=findRecord(recordId);if(!isAdminLike(user)) throw new AccessDeniedException("Réservé à l’administration");requireStatus(record,StageStatus.DEFENSE_SCHEDULED);
        record.setFinalDecision(request.finalDecision().trim());record.setStatus(StageStatus.COMPLETED);return recordRepository.save(record);
    }

    @Transactional(readOnly=true) public InternshipRecord getMyRecord(AppUser user){return recordRepository.findByApplicationStudentUserId(user.getId()).orElseThrow(()->new EntityNotFoundException("Aucun dossier de stage"));}
    @Transactional(readOnly=true) public List<InternshipRecord> getCompanyRecords(AppUser user){return recordRepository.findByApplicationOfferCompanyUserId(user.getId());}
    @Transactional(readOnly=true) public List<InternshipRecord> getAllRecords(){return recordRepository.findAll();}

    private InternshipRecord findRecord(Long id){return recordRepository.findById(id).orElseThrow(()->new EntityNotFoundException("Dossier de stage introuvable"));}
    private void requireStudent(InternshipRecord record,AppUser user){if(!record.getApplication().getStudent().getUser().getId().equals(user.getId()))throw new AccessDeniedException("Accès refusé");}
    private void requireCompanyOrAdmin(InternshipRecord record,AppUser user){boolean company=record.getApplication().getOffer().getCompany().getUser().getId().equals(user.getId());if(!company&&!isAdminLike(user))throw new AccessDeniedException("Accès refusé");}
    private void requireStatus(InternshipRecord record, StageStatus expected){
        if(record.getStatus()!=expected){
            throw new IllegalStateException("Étape pédagogique non autorisée depuis l'état " + record.getStatus());
        }
    }

    private boolean isAdminLike(AppUser user) {
        Role role = user.getRole();
        return role == Role.ADMIN
                || role == Role.DEPARTMENT_SECRETARY
                || role == Role.HEAD_OF_DEPARTMENT
                || role == Role.INSTITUTION_DIRECTOR;
    }
}
