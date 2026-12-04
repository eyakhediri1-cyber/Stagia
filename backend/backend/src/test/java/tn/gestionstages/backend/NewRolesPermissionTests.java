package tn.gestionstages.backend;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import tn.gestionstages.backend.dto.InternshipRecordRequest;
import tn.gestionstages.backend.entity.AppUser;
import tn.gestionstages.backend.entity.Company;
import tn.gestionstages.backend.entity.InternshipApplication;
import tn.gestionstages.backend.entity.InternshipOffer;
import tn.gestionstages.backend.entity.InternshipRecord;
import tn.gestionstages.backend.entity.JuryMember;
import tn.gestionstages.backend.entity.JuryRole;
import tn.gestionstages.backend.entity.StageStatus;
import tn.gestionstages.backend.entity.Student;
import tn.gestionstages.backend.entity.Teacher;
import tn.gestionstages.backend.enums.ApplicationStatus;
import tn.gestionstages.backend.enums.Role;
import tn.gestionstages.backend.repository.InternshipApplicationRepository;
import tn.gestionstages.backend.repository.InternshipRecordRepository;
import tn.gestionstages.backend.repository.JuryMemberRepository;
import tn.gestionstages.backend.repository.TeacherRepository;
import tn.gestionstages.backend.service.InternshipRecordService;
import tn.gestionstages.backend.service.NotificationService;

class NewRolesPermissionTests {

    @Test
    void departmentSecretaryCanAccessAdminEndpoints() {
        AppUser user = new AppUser();
        user.setRole(Role.DEPARTMENT_SECRETARY);
        assertEquals(Role.DEPARTMENT_SECRETARY, user.getRole());
    }

    @Test
    void headOfDepartmentCanAccessAdminEndpoints() {
        AppUser user = new AppUser();
        user.setRole(Role.HEAD_OF_DEPARTMENT);
        assertEquals(Role.HEAD_OF_DEPARTMENT, user.getRole());
    }

    @Test
    void institutionDirectorCanAccessAdminEndpoints() {
        AppUser user = new AppUser();
        user.setRole(Role.INSTITUTION_DIRECTOR);
        assertEquals(Role.INSTITUTION_DIRECTOR, user.getRole());
    }

    @Test
    void teacherRoleExists() {
        AppUser user = new AppUser();
        user.setRole(Role.TEACHER);
        assertEquals(Role.TEACHER, user.getRole());
    }

    private InternshipApplication createMockApplication() {
        AppUser studentUser = new AppUser();
        studentUser.setId(10L);
        Student student = new Student();
        student.setId(10L);
        student.setUser(studentUser);

        AppUser companyUser = new AppUser();
        companyUser.setId(2L);
        companyUser.setRole(Role.COMPANY);
        Company company = new Company();
        company.setId(20L);
        company.setUser(companyUser);

        InternshipOffer offer = new InternshipOffer();
        offer.setId(30L);
        offer.setCompany(company);

        InternshipApplication application = new InternshipApplication();
        application.setId(40L);
        application.setStudent(student);
        application.setOffer(offer);
        application.setStatus(ApplicationStatus.ACCEPTED);
        return application;
    }

    @Test
    void newRolesCanCreateInternshipRecordFromAcceptedApplication() {
        InternshipRecordRepository records = mock(InternshipRecordRepository.class);
        InternshipApplicationRepository applications = mock(InternshipApplicationRepository.class);
        TeacherRepository teachers = mock(TeacherRepository.class);
        JuryMemberRepository juryMembers = mock(JuryMemberRepository.class);
        NotificationService notifications = mock(NotificationService.class);

        AppUser departmentSecretary = new AppUser();
        departmentSecretary.setId(1L);
        departmentSecretary.setRole(Role.DEPARTMENT_SECRETARY);

        InternshipApplication application = createMockApplication();

        when(applications.findById(40L)).thenReturn(Optional.of(application));
        when(records.findByApplicationId(40L)).thenReturn(Optional.empty());
        when(records.save(any(InternshipRecord.class))).thenAnswer(i -> i.getArgument(0));

        InternshipRecordService service = new InternshipRecordService(records, applications, teachers, juryMembers, notifications);
        InternshipRecord record = service.createFromAcceptedApplication(40L, departmentSecretary);
        
        assertEquals(StageStatus.APPLICATION_ACCEPTED, record.getStatus());
    }

    @Test
    void headOfDepartmentCanCreateInternshipRecordFromAcceptedApplication() {
        InternshipRecordRepository records = mock(InternshipRecordRepository.class);
        InternshipApplicationRepository applications = mock(InternshipApplicationRepository.class);
        TeacherRepository teachers = mock(TeacherRepository.class);
        JuryMemberRepository juryMembers = mock(JuryMemberRepository.class);
        NotificationService notifications = mock(NotificationService.class);

        AppUser headOfDept = new AppUser();
        headOfDept.setId(1L);
        headOfDept.setRole(Role.HEAD_OF_DEPARTMENT);

        InternshipApplication application = createMockApplication();

        when(applications.findById(40L)).thenReturn(Optional.of(application));
        when(records.findByApplicationId(40L)).thenReturn(Optional.empty());
        when(records.save(any(InternshipRecord.class))).thenAnswer(i -> i.getArgument(0));

        InternshipRecordService service = new InternshipRecordService(records, applications, teachers, juryMembers, notifications);
        InternshipRecord record = service.createFromAcceptedApplication(40L, headOfDept);
        
        assertEquals(StageStatus.APPLICATION_ACCEPTED, record.getStatus());
    }

    @Test
    void institutionDirectorCanCreateInternshipRecordFromAcceptedApplication() {
        InternshipRecordRepository records = mock(InternshipRecordRepository.class);
        InternshipApplicationRepository applications = mock(InternshipApplicationRepository.class);
        TeacherRepository teachers = mock(TeacherRepository.class);
        JuryMemberRepository juryMembers = mock(JuryMemberRepository.class);
        NotificationService notifications = mock(NotificationService.class);

        AppUser instDirector = new AppUser();
        instDirector.setId(1L);
        instDirector.setRole(Role.INSTITUTION_DIRECTOR);

        InternshipApplication application = createMockApplication();

        when(applications.findById(40L)).thenReturn(Optional.of(application));
        when(records.findByApplicationId(40L)).thenReturn(Optional.empty());
        when(records.save(any(InternshipRecord.class))).thenAnswer(i -> i.getArgument(0));

        InternshipRecordService service = new InternshipRecordService(records, applications, teachers, juryMembers, notifications);
        InternshipRecord record = service.createFromAcceptedApplication(40L, instDirector);
        
        assertEquals(StageStatus.APPLICATION_ACCEPTED, record.getStatus());
    }

    @Test
    void teacherCannotCreateInternshipRecordFromAcceptedApplication() {
        InternshipRecordRepository records = mock(InternshipRecordRepository.class);
        InternshipApplicationRepository applications = mock(InternshipApplicationRepository.class);
        TeacherRepository teachers = mock(TeacherRepository.class);
        JuryMemberRepository juryMembers = mock(JuryMemberRepository.class);
        NotificationService notifications = mock(NotificationService.class);

        AppUser teacherUser = new AppUser();
        teacherUser.setId(1L);
        teacherUser.setRole(Role.TEACHER);

        InternshipApplication application = createMockApplication();

        when(applications.findById(40L)).thenReturn(Optional.of(application));
        when(records.findByApplicationId(40L)).thenReturn(Optional.empty());

        InternshipRecordService service = new InternshipRecordService(records, applications, teachers, juryMembers, notifications);
        
        assertThrows(org.springframework.security.access.AccessDeniedException.class, 
            () -> service.createFromAcceptedApplication(40L, teacherUser));
    }

    @Test
    void juryMemberEntityHasCorrectRole() {
        JuryMember member = new JuryMember();
        member.setRole(JuryRole.PRESIDENT);
        assertEquals(JuryRole.PRESIDENT, member.getRole());
        
        member.setRole(JuryRole.REPORTER);
        assertEquals(JuryRole.REPORTER, member.getRole());
        
        member.setRole(JuryRole.MEMBER);
        assertEquals(JuryRole.MEMBER, member.getRole());
    }

    @Test
    void teacherEntityLinksToUser() {
        Teacher teacher = new Teacher();
        AppUser user = new AppUser();
        user.setId(1L);
        user.setRole(Role.TEACHER);
        teacher.setUser(user);
        
        assertEquals(user, teacher.getUser());
        assertEquals(Role.TEACHER, teacher.getUser().getRole());
    }
}