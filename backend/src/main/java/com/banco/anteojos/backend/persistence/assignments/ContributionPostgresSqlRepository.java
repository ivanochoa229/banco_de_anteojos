package com.banco.anteojos.backend.persistence.assignments;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.banco.anteojos.backend.business.assignments.dto.response.ContributionRecordDto;
import com.banco.anteojos.backend.business.assignments.entities.Contribution;

public interface ContributionPostgresSqlRepository extends JpaRepository<Contribution, Long> {

	Optional<Contribution> findByAssignmentId(Long assignmentId);

	@Query(value = """
			SELECT new com.banco.anteojos.backend.business.assignments.dto.response.ContributionRecordDto(
			       c.id, c.assignmentId, a.applicantId, a.frameId, c.amount, c.paymentMethod, c.exempt,
			       c.exemptionReason, c.registeredAt, c.registeredByUserId, a.cancelledAt)
			FROM Contribution c JOIN Assignment a ON a.id = c.assignmentId
			WHERE c.registeredAt >= :from AND c.registeredAt < :to
			ORDER BY c.registeredAt DESC, c.id DESC
			""",
			countQuery = "SELECT COUNT(c) FROM Contribution c WHERE c.registeredAt >= :from AND c.registeredAt < :to")
	Page<ContributionRecordDto> findRecords(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
			Pageable pageable);
}
