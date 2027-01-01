package com.banco.anteojos.backend.useCase.assignments.unit.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.banco.anteojos.backend.business.assignments.entities.Contribution;
import com.banco.anteojos.backend.business.assignments.entities.PaymentMethod;
import com.banco.anteojos.backend.business.assignments.exception.InvalidContributionException;

@Tag("unit")
class ContributionTest {

	@Test
	void Paid_Successful() {
		Contribution contribution = Contribution.paid(1L, new BigDecimal("5000"), PaymentMethod.TRANSFER, 2L);

		assertThat(contribution.isExempt()).isFalse();
		assertThat(contribution.getAmount()).isEqualByComparingTo("5000");
		assertThat(contribution.getRegisteredAt()).isNotNull();
	}

	@Test
	void Paid_WhenAmountOrMethodIsMissing() {
		assertThatThrownBy(() -> Contribution.paid(1L, null, PaymentMethod.CASH, 2L))
				.isInstanceOf(InvalidContributionException.class);
		assertThatThrownBy(() -> Contribution.paid(1L, BigDecimal.TEN, null, 2L))
				.isInstanceOf(InvalidContributionException.class);
	}

	@Test
	void Exempted_KeepsTheReasonAndNoAmount() {
		Contribution contribution = Contribution.exempted(1L, "  Sin ingresos ", 2L);

		assertThat(contribution.isExempt()).isTrue();
		assertThat(contribution.getExemptionReason()).isEqualTo("Sin ingresos");
		assertThat(contribution.getAmount()).isNull();
	}

	@Test
	void Exempted_WhenReasonIsBlank() {
		assertThatThrownBy(() -> Contribution.exempted(1L, " ", 2L))
				.isInstanceOf(InvalidContributionException.class);
	}
}
