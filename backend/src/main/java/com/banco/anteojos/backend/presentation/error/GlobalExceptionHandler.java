package com.banco.anteojos.backend.presentation.error;

import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.banco.anteojos.backend.business.applicants.exception.AnsesCertificateNotFoundException;
import com.banco.anteojos.backend.business.applicants.exception.ApplicantNotFoundException;
import com.banco.anteojos.backend.business.applicants.exception.DniAlreadyExistsException;
import com.banco.anteojos.backend.business.applicants.exception.InvalidAnsesCertificateException;
import com.banco.anteojos.backend.business.applicants.exception.InvalidPrescriptionFileException;
import com.banco.anteojos.backend.business.applicants.exception.PrescriptionFileNotFoundException;
import com.banco.anteojos.backend.business.applicants.exception.PrescriptionNotFoundException;
import com.banco.anteojos.backend.business.appointments.exception.AppointmentDayNotFoundException;
import com.banco.anteojos.backend.business.appointments.exception.AppointmentDayUnavailableException;
import com.banco.anteojos.backend.business.appointments.exception.AppointmentNotFoundException;
import com.banco.anteojos.backend.business.appointments.exception.AppointmentReceiptNotFoundException;
import com.banco.anteojos.backend.business.appointments.exception.InvalidAppointmentDayException;
import com.banco.anteojos.backend.business.appointments.exception.InvalidAppointmentReceiptException;
import com.banco.anteojos.backend.business.appointments.exception.InvalidAppointmentTransitionException;
import com.banco.anteojos.backend.business.assignments.exception.AssignmentNotFoundException;
import com.banco.anteojos.backend.business.assignments.exception.DeliveryPhotoNotFoundException;
import com.banco.anteojos.backend.business.assignments.exception.FrameReservationNotAllowedException;
import com.banco.anteojos.backend.business.assignments.exception.FrameReservationNotFoundException;
import com.banco.anteojos.backend.business.assignments.exception.InvalidContributionException;
import com.banco.anteojos.backend.business.assignments.exception.InvalidDeliveryPhotoException;
import com.banco.anteojos.backend.business.assignments.exception.InvalidAssignmentTransitionException;
import com.banco.anteojos.backend.business.catalog.exception.InvalidProductImageException;
import com.banco.anteojos.backend.business.catalog.exception.InvalidProductTransitionException;
import com.banco.anteojos.backend.business.catalog.exception.ProductImageNotFoundException;
import com.banco.anteojos.backend.business.catalog.exception.ProductNotFoundException;
import com.banco.anteojos.backend.business.catalog.exception.SaleNotFoundException;
import com.banco.anteojos.backend.business.donors.exception.DonorNotFoundException;
import com.banco.anteojos.backend.business.frames.exception.FrameImageNotFoundException;
import com.banco.anteojos.backend.business.frames.exception.InvalidFrameImageException;
import com.banco.anteojos.backend.business.frames.exception.FrameNotFoundException;
import com.banco.anteojos.backend.business.frames.exception.InvalidFrameTransitionException;
import com.banco.anteojos.backend.business.frames.exception.SealCodeAlreadyExistsException;
import com.banco.anteojos.backend.business.indicators.exception.InvalidIndicatorsRangeException;
import com.banco.anteojos.backend.business.security.exception.EmailAlreadyExistsException;
import com.banco.anteojos.backend.business.security.exception.InvalidCredentialsException;
import com.banco.anteojos.backend.business.shipments.exception.FrameFromAnotherDonorException;
import com.banco.anteojos.backend.business.shipments.exception.InvalidShipmentTransitionException;
import com.banco.anteojos.backend.business.shipments.exception.InvalidWebhookPayloadException;
import com.banco.anteojos.backend.business.shipments.exception.InvalidWebhookSignatureException;
import com.banco.anteojos.backend.business.shipments.exception.ShipmentNotFoundException;
import com.banco.anteojos.backend.business.shipments.exception.TrackingNumberAlreadyExistsException;
import com.banco.anteojos.backend.thirdPartyServiceComunication.storage.StorageException;
import com.banco.anteojos.backend.thirdPartyServiceComunication.tracking.TrackingException;
import com.banco.anteojos.backend.thirdPartyServiceComunication.tracking.TrackingRejectedException;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

	@ExceptionHandler(InvalidCredentialsException.class)
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	public ErrorResponseDto invalidCredentials(InvalidCredentialsException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.UNAUTHORIZED, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(ApplicantNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto applicantNotFound(ApplicantNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(DniAlreadyExistsException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	public ErrorResponseDto dniAlreadyExists(DniAlreadyExistsException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.CONFLICT, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(EmailAlreadyExistsException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	public ErrorResponseDto emailAlreadyExists(EmailAlreadyExistsException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.CONFLICT, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(DonorNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto donorNotFound(DonorNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(FrameNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto frameNotFound(FrameNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(SealCodeAlreadyExistsException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	public ErrorResponseDto sealCodeAlreadyExists(SealCodeAlreadyExistsException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.CONFLICT, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(FrameImageNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto frameImageNotFound(FrameImageNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(InvalidFrameImageException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidFrameImage(InvalidFrameImageException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(PrescriptionNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto prescriptionNotFound(PrescriptionNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(PrescriptionFileNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto prescriptionFileNotFound(PrescriptionFileNotFoundException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(InvalidPrescriptionFileException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidPrescriptionFile(InvalidPrescriptionFileException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(AssignmentNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto assignmentNotFound(AssignmentNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(FrameReservationNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto frameReservationNotFound(FrameReservationNotFoundException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(DeliveryPhotoNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto deliveryPhotoNotFound(DeliveryPhotoNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(InvalidContributionException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidContribution(InvalidContributionException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(InvalidDeliveryPhotoException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidDeliveryPhoto(InvalidDeliveryPhotoException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
	}

	// 409 y no 400: el request está bien formado, lo que no encaja es el momento del circuito
	// en el que está el marco o la asignación, o el estado del turno, del envío o del producto,
	// o el cupo y los turnos ya dados de un día de atención, o lo que le falta al beneficiario
	// para reservar un marco.
	@ExceptionHandler({ InvalidAssignmentTransitionException.class, InvalidFrameTransitionException.class,
			FrameReservationNotAllowedException.class,
			InvalidAppointmentTransitionException.class, InvalidShipmentTransitionException.class,
			InvalidProductTransitionException.class,
			InvalidAppointmentDayException.class, AppointmentDayUnavailableException.class })
	@ResponseStatus(HttpStatus.CONFLICT)
	public ErrorResponseDto invalidTransition(RuntimeException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.CONFLICT, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(ProductNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto productNotFound(ProductNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(SaleNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto saleNotFound(SaleNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(ProductImageNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto productImageNotFound(ProductImageNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(InvalidProductImageException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidProductImage(InvalidProductImageException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(AppointmentNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto appointmentNotFound(AppointmentNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(AppointmentDayNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto appointmentDayNotFound(AppointmentDayNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(AppointmentReceiptNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto appointmentReceiptNotFound(AppointmentReceiptNotFoundException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(InvalidAppointmentReceiptException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidAppointmentReceipt(InvalidAppointmentReceiptException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(ShipmentNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto shipmentNotFound(ShipmentNotFoundException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(TrackingNumberAlreadyExistsException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	public ErrorResponseDto trackingNumberAlreadyExists(TrackingNumberAlreadyExistsException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.CONFLICT, e.getMessage(), request.getRequestURI());
	}

	// 401 del webhook público de 17TRACK: firma ausente o que no coincide (ver RF-24).
	@ExceptionHandler(InvalidWebhookSignatureException.class)
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	public ErrorResponseDto invalidWebhookSignature(InvalidWebhookSignatureException e,
			HttpServletRequest request) {
		// Endpoint público: una firma inválida es un intento de suplantar a 17TRACK.
		log.warn("Webhook de 17TRACK rechazado por firma inválida");
		return ErrorResponseDto.of(HttpStatus.UNAUTHORIZED, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(InvalidWebhookPayloadException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidWebhookPayload(InvalidWebhookPayloadException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
	}

	// 422: el operador eligió marcos de otro donante al recibir una donación; que lo corrija.
	@ExceptionHandler(FrameFromAnotherDonorException.class)
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	public ErrorResponseDto frameFromAnotherDonor(FrameFromAnotherDonorException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage(), request.getRequestURI());
	}

	// 422: el número no es un tracking válido para 17TRACK; que el operador lo revise.
	@ExceptionHandler(TrackingRejectedException.class)
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	public ErrorResponseDto trackingRejected(TrackingRejectedException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage(), request.getRequestURI());
	}

	// El detalle del fallo de 17TRACK va al log; al operador solo le sirve saber que reintente.
	@ExceptionHandler(TrackingException.class)
	@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
	public ErrorResponseDto trackingUnavailable(TrackingException e, HttpServletRequest request) {
		log.error("Fallo de 17TRACK en {}", request.getRequestURI(), e);
		return ErrorResponseDto.of(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(AnsesCertificateNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponseDto ansesCertificateNotFound(AnsesCertificateNotFoundException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.NOT_FOUND, e.getMessage(), request.getRequestURI());
	}

	// 422 y no 400: el archivo llegó bien pero el documento no pasa la validación de negocio
	// (ilegible, de otra persona o vencido). No se persiste nada.
	@ExceptionHandler(InvalidAnsesCertificateException.class)
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	public ErrorResponseDto invalidAnsesCertificate(InvalidAnsesCertificateException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(InvalidIndicatorsRangeException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidIndicatorsRange(InvalidIndicatorsRangeException e, HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	@ResponseStatus(HttpStatus.CONTENT_TOO_LARGE)
	public ErrorResponseDto fileTooLarge(HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.CONTENT_TOO_LARGE, "El archivo supera los 10 MB",
				request.getRequestURI());
	}

	// El detalle del fallo de R2 va al log; al operador solo le sirve saber que reintente.
	@ExceptionHandler(StorageException.class)
	@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
	public ErrorResponseDto storageUnavailable(StorageException e, HttpServletRequest request) {
		log.error("Fallo de almacenamiento en {}", request.getRequestURI(), e);
		return ErrorResponseDto.of(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), request.getRequestURI());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto validationError(MethodArgumentNotValidException e, HttpServletRequest request) {
		String message = e.getBindingResult().getFieldErrors().stream()
				.map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
				.sorted()
				.collect(Collectors.joining("; "));
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, message, request.getRequestURI());
	}

	// ?size=500 o ?page=-1: lo rechazan las restricciones del parámetro en el controller.
	@ExceptionHandler(HandlerMethodValidationException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto invalidParameter(HandlerMethodValidationException e, HttpServletRequest request) {
		String parameters = e.getParameterValidationResults().stream()
				.map(result -> "«" + result.getMethodParameter().getParameterName() + "»")
				.sorted()
				.collect(Collectors.joining(", "));
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, "Parámetro inválido: " + parameters,
				request.getRequestURI());
	}

	// ?page=abc o ?status=INEXISTENTE: el valor no se puede convertir al tipo del parámetro. Sin
	// este handler terminaba en 500, y el detalle de la conversión expone tipos internos.
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto parameterTypeMismatch(MethodArgumentTypeMismatchException e,
			HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, "Parámetro inválido: «" + e.getName() + "»",
				request.getRequestURI());
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponseDto unreadableBody(HttpServletRequest request) {
		return ErrorResponseDto.of(HttpStatus.BAD_REQUEST, "Cuerpo de la petición inválido", request.getRequestURI());
	}

	// Nunca filtrar detalles internos (stacktrace, SQL) en la respuesta: van al log.
	@ExceptionHandler(Exception.class)
	@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
	public ErrorResponseDto internalError(Exception e, HttpServletRequest request) {
		log.error("Error no manejado en {}", request.getRequestURI(), e);
		return ErrorResponseDto.of(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor",
				request.getRequestURI());
	}
}
