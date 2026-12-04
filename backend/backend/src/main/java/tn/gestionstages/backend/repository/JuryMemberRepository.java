package tn.gestionstages.backend.repository;

import tn.gestionstages.backend.entity.JuryMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface JuryMemberRepository extends JpaRepository<JuryMember, Long> {

    List<JuryMember> findByInternshipRecordId(Long internshipRecordId);

    Optional<JuryMember> findByInternshipRecordIdAndRole(Long internshipRecordId, tn.gestionstages.backend.entity.JuryRole role);

    @Modifying
    @Transactional
    @Query("DELETE FROM JuryMember jm WHERE jm.internshipRecord.id = :recordId")
    void deleteByInternshipRecordId(Long recordId);
}