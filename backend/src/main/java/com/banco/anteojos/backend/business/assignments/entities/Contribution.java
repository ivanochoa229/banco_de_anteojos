package com.banco.anteojos.backend.business.assignments.entities;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.banco.anteojos.backend.business.assignments.exception.InvalidContributionException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

/**
 * Bono contribución de una solicitud de lente: se cobra en la sede al confirmar el marco, o se
 * exime dejando el motivo.
 */
@Entity
@Table(name = "contributions")
@Getter
public class Contribution {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long assignmentId;

	private BigDecimal amount;

	@Enumerated(EnumType.STRING)
	private PaymentMethod paymentMethod;

	@Column(name = "is_exempt")
	private boolean exempt;

	private String exemptionReason;

	private LocalDateTime registeredAt;

	private Long registeredByUserId;

	protected Contribution() {
	}

	private Contribution(Long assignmentId, Long userId) {
		this.assignmentId = assignmentId;
		this.registeredByUserId = userId;
		this.registeredAt = LocalDateTime.now();
	}

	public static Contribution paid(Long assignmentId, BigDecimal amount, PaymentMethod paymentMethod, Long userId) {
		if (amount == null || paymentMethod == null) {
			throw new InvalidContributionException(
					"Indicá el importe y el medio de pago del bono contribución, o marcalo como eximido");
		}
		Contribution contribution = new Contribution(assignmentId, userId);
		contribution.amount = amount;
		contribution.paymentMethod = paymentMethod;
		return contribution;
	}

	public static Contribution exempted(Long assignmentId, String reason, Long userId) {
		if (reason == null || reason.isBlank()) {
			throw new InvalidContributionException("Indicá el motivo de la eximición del bono contribución");
		}
		Contribution contribution = new Contribution(assignmentId, userId);
		contribution.exempt = true;
		contribution.exemptionReason = reason.trim();
		return contribution;
	}
}
