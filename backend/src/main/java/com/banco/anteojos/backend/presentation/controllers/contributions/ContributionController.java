package com.banco.anteojos.backend.presentation.controllers.contributions;

import java.time.LocalDate;

import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.banco.anteojos.backend.business.assignments.dto.response.ContributionListItemResponseDto;
import com.banco.anteojos.backend.business.common.dto.response.PageResponseDto;
import com.banco.anteojos.backend.orchestrator.assignments.AssignmentUseCaseOrchestrator;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;

/** Registro de bonos contribución, solo para el administrador. Se crean al confirmar la solicitud. */
@RestController
@RequestMapping("/v1/contributions")
@RequiredArgsConstructor
public class ContributionController {

	private final AssignmentUseCaseOrchestrator assignmentOrchestrator;

	@GetMapping
	public PageResponseDto<ContributionListItemResponseDto> list(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(defaultValue = "0") @PositiveOrZero int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return assignmentOrchestrator.listContributions(from, to, PageRequest.of(page, size));
	}
}
