package com.banco.anteojos.backend.presentation.controllers.assignments;

import java.io.IOException;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.banco.anteojos.backend.business.assignments.dto.request.AssignmentCancellationRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.request.DeliveryPhotoUploadRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.request.OpticianDispatchRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentDetailResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentListItemResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.DeliveryPhotoResponseDto;
import com.banco.anteojos.backend.business.assignments.exception.InvalidDeliveryPhotoException;
import com.banco.anteojos.backend.business.common.dto.response.PageResponseDto;
import com.banco.anteojos.backend.business.security.CurrentUserService;
import com.banco.anteojos.backend.orchestrator.assignments.AssignmentUseCaseOrchestrator;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;

/**
 * Cada paso del circuito es un sub-recurso en sustantivo y no un verbo en el path: la acción la
 * da el método HTTP. Son PUT porque marcar dos veces el mismo hito no debe duplicar nada.
 */
@RestController
@RequestMapping("/v1/assignments")
@RequiredArgsConstructor
public class AssignmentController {

	private final AssignmentUseCaseOrchestrator assignmentOrchestrator;
	private final CurrentUserService currentUserService;

	/**
	 * Con {@code ?live=true} devuelve solo las que están en curso: la cola de trabajo del día. Cada
	 * fila trae el nombre del beneficiario y el precinto para no tener que cruzarlos en el front.
	 */
	@GetMapping
	public PageResponseDto<AssignmentListItemResponseDto> list(@RequestParam(defaultValue = "false") boolean live,
			@RequestParam(defaultValue = "false") boolean pendingDispatch,
			@RequestParam(defaultValue = "0") @PositiveOrZero int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return assignmentOrchestrator.listAssignments(live, pendingDispatch, PageRequest.of(page, size));
	}

	/** Trazabilidad end-to-end del par de anteojos: donante, marco, beneficiario y cada hito (RF-16). */
	@GetMapping("/{assignmentId}")
	public AssignmentDetailResponseDto get(@PathVariable Long assignmentId) {
		return assignmentOrchestrator.getAssignment(assignmentId);
	}

	@PutMapping("/{assignmentId}/optician-dispatch")
	public AssignmentResponseDto sendToOptician(@PathVariable Long assignmentId) {
		return assignmentOrchestrator.sendToOptician(assignmentId, currentUserService.getUserId());
	}

	/** Envío de varios marcos juntos: salen todos o no sale ninguno. */
	@PutMapping("/optician-dispatch")
	public List<AssignmentResponseDto> sendAllToOptician(@Valid @RequestBody OpticianDispatchRequestDto request) {
		return assignmentOrchestrator.sendAllToOptician(request.assignmentIds(), currentUserService.getUserId());
	}

	@PutMapping("/{assignmentId}/optician-return")
	public AssignmentResponseDto returnFromOptician(@PathVariable Long assignmentId) {
		return assignmentOrchestrator.returnFromOptician(assignmentId, currentUserService.getUserId());
	}

	/**
	 * Multipart con la foto opcional del beneficiario con sus anteojos. Sin {@code photo} (o sin
	 * body) registra la entrega igual. {@code photoConsent} es el permiso del beneficiario para
	 * mandarle la foto al donante: sin él, la foto se guarda pero no se comparte.
	 */
	@PutMapping("/{assignmentId}/delivery")
	public AssignmentResponseDto deliver(@PathVariable Long assignmentId,
			@RequestParam(value = "photo", required = false) MultipartFile photo,
			@RequestParam(defaultValue = "false") boolean photoConsent) {
		return assignmentOrchestrator.deliver(assignmentId, toUploadRequest(photo), photoConsent,
				currentUserService.getUserId());
	}

	/** Devuelve la presigned URL, no el binario: el backend no proxea archivos de R2. */
	@GetMapping("/{assignmentId}/delivery-photo")
	public DeliveryPhotoResponseDto getDeliveryPhoto(@PathVariable Long assignmentId) {
		return assignmentOrchestrator.getDeliveryPhoto(assignmentId);
	}

	/** Cancelar devuelve el marco al inventario disponible. */
	@PutMapping("/{assignmentId}/cancellation")
	public AssignmentResponseDto cancel(@PathVariable Long assignmentId,
			@Valid @RequestBody AssignmentCancellationRequestDto request) {
		return assignmentOrchestrator.cancel(assignmentId, request.reason(), currentUserService.getUserId());
	}

	private DeliveryPhotoUploadRequestDto toUploadRequest(MultipartFile photo) {
		if (photo == null || photo.isEmpty()) {
			return null;
		}
		try {
			return new DeliveryPhotoUploadRequestDto(photo.getBytes(), photo.getContentType(),
					photo.getOriginalFilename());
		} catch (IOException e) {
			throw new InvalidDeliveryPhotoException("No se pudo leer el archivo");
		}
	}
}
