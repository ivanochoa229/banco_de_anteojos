package com.banco.anteojos.backend.business.assignments.dto.request;

import java.math.BigDecimal;

import com.banco.anteojos.backend.business.assignments.entities.PaymentMethod;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Con {@code exempt} viaja solo el motivo; sin él, importe y medio de pago. */
public record ContributionRequestDto(
		@Positive(message = "el importe tiene que ser mayor a cero")
		@Digits(integer = 10, fraction = 2, message = "el importe admite hasta dos decimales") BigDecimal amount,
		PaymentMethod paymentMethod,
		Boolean exempt,
		@Size(max = 255, message = "no puede superar los 255 caracteres") String exemptionReason) {
}
