package com.banco.anteojos.backend.business.assignments.dto.response;

/** Fila del registro de bonos. */
public record ContributionListItemResponseDto(
		ContributionRecordDto contribution,
		String applicantName,
		String frameSealCode,
		String registeredByName) {
}
