package com.banco.anteojos.backend.business.assignments.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.banco.anteojos.backend.business.assignments.entities.PaymentMethod;

/** Un bono con los datos de su asignación, todavía sin los nombres de los otros dominios. */
public record ContributionRecordDto(
		Long id,
		Long assignmentId,
		Long applicantId,
		Long frameId,
		BigDecimal amount,
		PaymentMethod paymentMethod,
		boolean exempt,
		String exemptionReason,
		LocalDateTime registeredAt,
		Long registeredByUserId,
		LocalDateTime assignmentCancelledAt) {
}
