package com.banco.anteojos.backend.business.assignments.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Las asignaciones que salen juntas a la óptica. */
public record OpticianDispatchRequestDto(
		@NotEmpty(message = "elegí al menos una asignación")
		@Size(max = 100, message = "no se pueden enviar más de 100 por vez")
		List<@NotNull Long> assignmentIds) {
}
