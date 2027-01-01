package com.banco.anteojos.backend.business.assignments.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.banco.anteojos.backend.business.assignments.entities.PaymentMethod;

public record ContributionResponseDto(
		Long assignmentId,
		BigDecimal amount,
		PaymentMethod paymentMethod,
		boolean exempt,
		String exemptionReason,
		LocalDateTime registeredAt) {
}
