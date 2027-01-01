package com.banco.anteojos.backend.business.assignments;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.banco.anteojos.backend.business.assignments.dto.request.ContributionRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionListItemResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionRecordDto;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionResponseDto;
import com.banco.anteojos.backend.business.assignments.entities.Contribution;
import com.banco.anteojos.backend.business.common.dto.response.PageResponseDto;
import com.banco.anteojos.backend.persistence.assignments.ContributionPostgresSqlRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ContributionServiceHandler implements ContributionService {

	// Extremos para el filtro abierto: un parámetro null no le dice a Postgres de qué tipo es.
	private static final LocalDate OPEN_FROM = LocalDate.of(2000, 1, 1);
	private static final LocalDate OPEN_TO = LocalDate.of(9999, 1, 1);

	private final ContributionPostgresSqlRepository contributionRepository;

	@Override
	public void register(Long assignmentId, ContributionRequestDto request, Long userId) {
		contributionRepository.save(Boolean.TRUE.equals(request.exempt())
				? Contribution.exempted(assignmentId, request.exemptionReason(), userId)
				: Contribution.paid(assignmentId, request.amount(), request.paymentMethod(), userId));
	}

	@Override
	public ContributionResponseDto findByAssignment(Long assignmentId) {
		return contributionRepository.findByAssignmentId(assignmentId)
				.map(contribution -> new ContributionResponseDto(contribution.getAssignmentId(),
						contribution.getAmount(), contribution.getPaymentMethod(), contribution.isExempt(),
						contribution.getExemptionReason(), contribution.getRegisteredAt()))
				.orElse(null);
	}

	@Override
	public PageResponseDto<ContributionRecordDto> list(LocalDate from, LocalDate to, Pageable pageable) {
		LocalDate start = from == null ? OPEN_FROM : from;
		// El día "hasta" entra completo: se corta en el comienzo del siguiente.
		LocalDate end = to == null ? OPEN_TO : to.plusDays(1);
		return PageResponseDto.from(
				contributionRepository.findRecords(start.atStartOfDay(), end.atStartOfDay(), pageable));
	}

	@Override
	public PageResponseDto<ContributionListItemResponseDto> buildListItems(
			PageResponseDto<ContributionRecordDto> records, Map<Long, String> applicantNames,
			Map<Long, String> frameSealCodes, Map<Long, String> userNames) {
		return records.map(record -> new ContributionListItemResponseDto(record,
				applicantNames.get(record.applicantId()), frameSealCodes.get(record.frameId()),
				userNames.get(record.registeredByUserId())));
	}
}
