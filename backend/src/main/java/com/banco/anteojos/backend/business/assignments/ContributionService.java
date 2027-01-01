package com.banco.anteojos.backend.business.assignments;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.data.domain.Pageable;

import com.banco.anteojos.backend.business.assignments.dto.request.ContributionRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionListItemResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionRecordDto;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionResponseDto;
import com.banco.anteojos.backend.business.common.dto.response.PageResponseDto;

public interface ContributionService {

	void register(Long assignmentId, ContributionRequestDto request, Long userId);

	/** Null en las asignaciones anteriores al registro de bonos. */
	ContributionResponseDto findByAssignment(Long assignmentId);

	/** Del más nuevo al más viejo. {@code from} y {@code to} son inclusivos y opcionales. */
	PageResponseDto<ContributionRecordDto> list(LocalDate from, LocalDate to, Pageable pageable);

	PageResponseDto<ContributionListItemResponseDto> buildListItems(PageResponseDto<ContributionRecordDto> records,
			Map<Long, String> applicantNames, Map<Long, String> frameSealCodes, Map<Long, String> userNames);
}
