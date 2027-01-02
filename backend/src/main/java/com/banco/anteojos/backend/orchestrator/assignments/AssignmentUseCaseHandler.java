package com.banco.anteojos.backend.orchestrator.assignments;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.banco.anteojos.backend.business.applicants.ApplicantService;
import com.banco.anteojos.backend.business.applicants.dto.response.ApplicantResponseDto;
import com.banco.anteojos.backend.business.applicants.dto.response.EligibilityResponseDto;
import com.banco.anteojos.backend.business.assignments.AssignmentService;
import com.banco.anteojos.backend.business.assignments.ContributionService;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionListItemResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionRecordDto;
import com.banco.anteojos.backend.business.assignments.FrameReservationService;
import com.banco.anteojos.backend.business.assignments.dto.request.AssignmentCreationRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.request.DeliveryPhotoUploadRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentCreationResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentDeliveryResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentDetailResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentListItemResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.DeliveryPhotoResponseDto;
import com.banco.anteojos.backend.business.common.dto.response.PageResponseDto;
import com.banco.anteojos.backend.business.donors.DonorService;
import com.banco.anteojos.backend.business.donors.dto.response.DonorResponseDto;
import com.banco.anteojos.backend.business.frames.FrameService;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentResponsibleIdsDto;
import com.banco.anteojos.backend.business.security.SecurityService;
import com.banco.anteojos.backend.business.frames.dto.response.FrameResponseDto;
import com.banco.anteojos.backend.thirdPartyServiceComunication.notifications.NotificationClient;

import lombok.RequiredArgsConstructor;

/**
 * Coordina los cuatro dominios que toca el circuito. Cada caso de uso que mueve la asignación
 * mueve también el marco, así que va en una transacción: si falla el segundo paso, el marco no
 * puede quedar reservado por una asignación que no se creó.
 */
@Component
@RequiredArgsConstructor
public class AssignmentUseCaseHandler implements AssignmentUseCaseOrchestrator {

	private final AssignmentService assignmentService;
	private final ContributionService contributionService;
	private final FrameReservationService frameReservationService;
	private final ApplicantService applicantService;
	private final FrameService frameService;
	private final DonorService donorService;
	private final SecurityService securityService;
	private final NotificationClient notificationClient;

	@Override
	@Transactional
	public AssignmentCreationResponseDto createAssignment(Long applicantId, AssignmentCreationRequestDto request,
			Long userId) {
		// Pertenencia primero: que la receta sea de este solicitante y no de otro.
		applicantService.getPrescription(applicantId, request.prescriptionId());
		// La reserva del beneficiario se cierra al asignarle un marco: se concreta si es el que
		// eligió en el probador y, si el operador le asigna otro, el reservado vuelve al inventario.
		Long reservedFrameId = frameReservationService.closeForAssignment(applicantId, request.frameId());
		// Mover el marco antes de crear la asignación: es el paso que puede fallar por estado (ya
		// asignado, reservado por otro) y así no queda una asignación colgada.
		frameService.markAsAssigned(request.frameId(), reservedFrameId);
		EligibilityResponseDto eligibility = applicantService.checkEligibility(applicantId);
		AssignmentCreationResponseDto created = assignmentService.createAssignment(applicantId, request,
				eligibility.warning(), userId);
		// En la misma transacción: no hay solicitud confirmada sin su bono o eximición.
		contributionService.register(created.assignment().id(), request.contribution(), userId);
		return created;
	}

	@Override
	public AssignmentDetailResponseDto getAssignment(Long assignmentId) {
		AssignmentResponseDto assignment = assignmentService.getAssignment(assignmentId);
		ApplicantResponseDto applicant = applicantService.getApplicant(assignment.applicantId());
		FrameResponseDto frame = frameService.getFrame(assignment.frameId());
		AssignmentResponsibleIdsDto responsibleIds = assignmentService.getResponsibleIds(assignmentId);
		return assignmentService.buildDetail(assignment, applicant, frame, donorService.getDonor(frame.donorId()),
				responsibleIds, securityService.getUserNames(responsibleIds.distinctValues()),
				contributionService.findByAssignment(assignmentId));
	}

	@Override
	public PageResponseDto<AssignmentListItemResponseDto> listAssignments(boolean onlyLive, boolean pendingDispatch,
			Pageable pageable) {
		PageResponseDto<AssignmentResponseDto> assignments = assignmentService.listAssignments(onlyLive, pendingDispatch,
				pageable);
		return assignmentService.buildListItems(assignments,
				applicantService.getFullNames(assignments.distinctValues(AssignmentResponseDto::applicantId)),
				frameService.getSealCodes(assignments.distinctValues(AssignmentResponseDto::frameId)));
	}

	@Override
	public PageResponseDto<ContributionListItemResponseDto> listContributions(LocalDate from, LocalDate to,
			Pageable pageable) {
		PageResponseDto<ContributionRecordDto> records = contributionService.list(from, to, pageable);
		return contributionService.buildListItems(records,
				applicantService.getFullNames(records.distinctValues(ContributionRecordDto::applicantId)),
				frameService.getSealCodes(records.distinctValues(ContributionRecordDto::frameId)),
				securityService.getUserNames(records.distinctValues(ContributionRecordDto::registeredByUserId)));
	}

	@Override
	public List<AssignmentResponseDto> listAssignmentsByApplicant(Long applicantId) {
		applicantService.getApplicant(applicantId);
		return assignmentService.listAssignmentsByApplicant(applicantId);
	}

	@Override
	@Transactional
	public AssignmentResponseDto sendToOptician(Long assignmentId, Long userId) {
		AssignmentResponseDto assignment = assignmentService.sendToOptician(assignmentId, userId);
		frameService.markAsAtOptician(assignment.frameId());
		return assignment;
	}

	@Override
	@Transactional
	public List<AssignmentResponseDto> sendAllToOptician(List<Long> assignmentIds, Long userId) {
		List<AssignmentResponseDto> assignments = assignmentService.sendAllToOptician(assignmentIds, userId);
		frameService.markAllAsAtOptician(assignments.stream().map(AssignmentResponseDto::frameId).toList());
		return assignments;
	}

	@Override
	@Transactional
	public AssignmentResponseDto returnFromOptician(Long assignmentId, Long userId) {
		AssignmentResponseDto assignment = assignmentService.returnFromOptician(assignmentId, userId);
		frameService.markAsReady(assignment.frameId());
		return assignment;
	}

	// El aviso al donante va después de persistir la entrega y el marco: es best effort y
	// nunca la corta (sin email o con el SMTP caído, la entrega queda registrada igual).
	@Override
	@Transactional
	public AssignmentResponseDto deliver(Long assignmentId, DeliveryPhotoUploadRequestDto photo,
			boolean photoConsent, Long userId) {
		AssignmentDeliveryResponseDto delivery = assignmentService.deliver(assignmentId, photo, photoConsent, userId);
		FrameResponseDto frame = frameService.markAsDelivered(delivery.assignment().frameId());
		DonorResponseDto donor = donorService.getDonor(frame.donorId());
		notificationClient.sendFrameDelivered(donor.email(), donor.name(), frame.sealCode(),
				delivery.photoForDonor());
		return delivery.assignment();
	}

	@Override
	public DeliveryPhotoResponseDto getDeliveryPhoto(Long assignmentId) {
		return assignmentService.getDeliveryPhoto(assignmentId);
	}

	@Override
	@Transactional
	public AssignmentResponseDto cancel(Long assignmentId, String reason, Long userId) {
		AssignmentResponseDto assignment = assignmentService.cancel(assignmentId, reason, userId);
		frameService.returnToInventory(assignment.frameId());
		return assignment;
	}
}
