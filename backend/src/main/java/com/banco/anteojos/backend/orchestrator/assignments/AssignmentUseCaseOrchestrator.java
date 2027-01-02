package com.banco.anteojos.backend.orchestrator.assignments;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;

import com.banco.anteojos.backend.business.assignments.dto.request.AssignmentCreationRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.request.DeliveryPhotoUploadRequestDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentCreationResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentDetailResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentListItemResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.AssignmentResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.ContributionListItemResponseDto;
import com.banco.anteojos.backend.business.assignments.dto.response.DeliveryPhotoResponseDto;
import com.banco.anteojos.backend.business.common.dto.response.PageResponseDto;

public interface AssignmentUseCaseOrchestrator {

	AssignmentCreationResponseDto createAssignment(Long applicantId, AssignmentCreationRequestDto request, Long userId);

	AssignmentDetailResponseDto getAssignment(Long assignmentId);

	PageResponseDto<AssignmentListItemResponseDto> listAssignments(boolean onlyLive, boolean pendingDispatch, Pageable pageable);

	PageResponseDto<ContributionListItemResponseDto> listContributions(LocalDate from, LocalDate to, Pageable pageable);

	List<AssignmentResponseDto> listAssignmentsByApplicant(Long applicantId);

	AssignmentResponseDto sendToOptician(Long assignmentId, Long userId);

	List<AssignmentResponseDto> sendAllToOptician(List<Long> assignmentIds, Long userId);

	AssignmentResponseDto returnFromOptician(Long assignmentId, Long userId);

	AssignmentResponseDto deliver(Long assignmentId, DeliveryPhotoUploadRequestDto photo, boolean photoConsent, Long userId);

	DeliveryPhotoResponseDto getDeliveryPhoto(Long assignmentId);

	AssignmentResponseDto cancel(Long assignmentId, String reason, Long userId);
}
