package com.banco.anteojos.backend.useCase.frames.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.banco.anteojos.backend.business.common.dto.response.PageResponseDto;
import com.banco.anteojos.backend.business.frames.FrameServiceHandler;
import com.banco.anteojos.backend.business.frames.dto.request.FrameCreationRequestDto;
import com.banco.anteojos.backend.business.frames.dto.request.FrameImageUploadRequestDto;
import com.banco.anteojos.backend.business.frames.dto.response.FrameImageResponseDto;
import com.banco.anteojos.backend.business.frames.dto.response.FrameResponseDto;
import com.banco.anteojos.backend.business.frames.entities.Frame;
import com.banco.anteojos.backend.business.frames.entities.FrameMaterial;
import com.banco.anteojos.backend.business.frames.entities.FrameStatus;
import com.banco.anteojos.backend.business.frames.entities.FrameType;
import com.banco.anteojos.backend.business.frames.exception.FrameImageNotFoundException;
import com.banco.anteojos.backend.business.frames.exception.FrameNotFoundException;
import com.banco.anteojos.backend.business.frames.exception.InvalidFrameImageException;
import com.banco.anteojos.backend.business.frames.exception.InvalidFrameTransitionException;
import com.banco.anteojos.backend.business.frames.exception.SealCodeAlreadyExistsException;
import com.banco.anteojos.backend.persistence.frames.FramePostgresSqlRepository;
import com.banco.anteojos.backend.thirdPartyServiceComunication.storage.PresignedUrl;
import com.banco.anteojos.backend.thirdPartyServiceComunication.storage.R2StorageClient;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class FrameServiceHandlerTest {

	@Mock
	private FramePostgresSqlRepository frameRepository;

	@Mock
	private R2StorageClient r2StorageClient;

	@InjectMocks
	private FrameServiceHandler frameServiceHandler;

	private static final Pageable PAGE = PageRequest.of(0, 20);

	private Frame frame(String sealCode) {
		return new Frame(1L, sealCode, FrameType.FULL_RIM, FrameMaterial.ACETATE, 52, 18, 140);
	}

	@Test
	void CreateFrame_Successful() {
		when(frameRepository.findBySealCode("A-1001")).thenReturn(Optional.empty());
		when(frameRepository.save(any(Frame.class))).thenAnswer(inv -> inv.getArgument(0));

		FrameResponseDto response = frameServiceHandler.createFrame(1L, new FrameCreationRequestDto(
				"a-1001", FrameType.FULL_RIM, FrameMaterial.ACETATE, 52, 18, 140));

		assertThat(response.donorId()).isEqualTo(1L);
		assertThat(response.lensWidthMm()).isEqualTo(52);
		// Nace disponible: el resto de las transiciones las maneja assignments.
		assertThat(response.status()).isEqualTo(FrameStatus.AVAILABLE);
	}

	@Test
	void CreateFrame_NormalizesSealCode() {
		when(frameRepository.findBySealCode("A-1001")).thenReturn(Optional.empty());
		when(frameRepository.save(any(Frame.class))).thenAnswer(inv -> inv.getArgument(0));

		FrameResponseDto response = frameServiceHandler.createFrame(1L, new FrameCreationRequestDto(
				"  a-1001  ", FrameType.RIMLESS, FrameMaterial.TITANIUM, null, null, null));

		assertThat(response.sealCode()).isEqualTo("A-1001");
	}

	@Test
	void CreateFrame_WhenSealCodeAlreadyExists() {
		when(frameRepository.findBySealCode("A-1001")).thenReturn(Optional.of(frame("A-1001")));

		assertThatThrownBy(() -> frameServiceHandler.createFrame(1L, new FrameCreationRequestDto(
				"A-1001", FrameType.FULL_RIM, FrameMaterial.METAL, null, null, null)))
				.isInstanceOf(SealCodeAlreadyExistsException.class);
		verify(frameRepository, never()).save(any());
	}

	@Test
	void UpdateFrame_Successful() {
		mockFind(frame("A-1001"));
		when(frameRepository.findBySealCode("A-2002")).thenReturn(Optional.empty());

		FrameResponseDto response = frameServiceHandler.updateFrame(1L, new FrameCreationRequestDto(
				"a-2002", FrameType.RIMLESS, FrameMaterial.METAL, 54, 20, 145));

		assertThat(response.sealCode()).isEqualTo("A-2002");
		assertThat(response.frameType()).isEqualTo(FrameType.RIMLESS);
		assertThat(response.lensWidthMm()).isEqualTo(54);
	}

	@Test
	void UpdateFrame_KeepingSameSealCodeDoesNotConflictWithItself() {
		mockFind(frame("A-1001"));

		FrameResponseDto response = frameServiceHandler.updateFrame(1L, new FrameCreationRequestDto(
				"A-1001", FrameType.FULL_RIM, FrameMaterial.ACETATE, null, null, null));

		assertThat(response.sealCode()).isEqualTo("A-1001");
		verify(frameRepository, never()).findBySealCode(any());
	}

	@Test
	void UpdateFrame_WhenSealCodeBelongsToAnotherFrame() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame("A-1001")));
		Frame other = frame("A-2002");
		when(frameRepository.findBySealCode("A-2002")).thenReturn(Optional.of(other));

		assertThatThrownBy(() -> frameServiceHandler.updateFrame(1L, new FrameCreationRequestDto(
				"A-2002", FrameType.FULL_RIM, FrameMaterial.ACETATE, null, null, null)))
				.isInstanceOf(SealCodeAlreadyExistsException.class);
		verify(frameRepository, never()).save(any());
	}

	@Test
	void UpdateFrame_WhenFrameDoesNotExist() {
		when(frameRepository.findById(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> frameServiceHandler.updateFrame(999L, new FrameCreationRequestDto(
				"A-1001", FrameType.FULL_RIM, FrameMaterial.ACETATE, null, null, null)))
				.isInstanceOf(FrameNotFoundException.class);
	}

	@Test
	void DiscardFrame_Successful() {
		mockFind(frameAt(FrameStatus.AVAILABLE));

		assertThat(frameServiceHandler.discardFrame(1L).status()).isEqualTo(FrameStatus.DISCARDED);
	}

	@Test
	void DiscardFrame_WhenFrameIsNotAvailable() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frameAt(FrameStatus.ASSIGNED)));

		assertThatThrownBy(() -> frameServiceHandler.discardFrame(1L))
				.isInstanceOf(InvalidFrameTransitionException.class)
				.hasMessageContaining("disponible");
		verify(frameRepository, never()).save(any());
	}

	@Test
	void GetFrame_WhenNotFound() {
		when(frameRepository.findById(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> frameServiceHandler.getFrame(999L))
				.isInstanceOf(FrameNotFoundException.class);
	}

	@Test
	void ListFrames_WithoutFiltersReturnsWholeInventory() {
		when(frameRepository.search(null, false, "", PAGE))
				.thenReturn(new PageImpl<>(List.of(frame("A-1001"), frame("A-1002")), PAGE, 2));

		PageResponseDto<FrameResponseDto> response = frameServiceHandler.listFrames(null, null, false, PAGE);

		assertThat(response.content()).hasSize(2);
	}

	@Test
	void ListFrames_PassesFiltersAndNormalizedSearch() {
		when(frameRepository.search(FrameStatus.AVAILABLE, true, "a-10", PAGE))
				.thenReturn(new PageImpl<>(List.of(frame("A-1001")), PAGE, 1));

		PageResponseDto<FrameResponseDto> response = frameServiceHandler.listFrames(FrameStatus.AVAILABLE, " A-10 ",
				true, PAGE);

		assertThat(response.content()).singleElement()
				.satisfies(frame -> assertThat(frame.sealCode()).isEqualTo("A-1001"));
	}

	@Test
	void ListFramesByDonor_Successful() {
		when(frameRepository.findByDonor(1L, null, PAGE)).thenReturn(new PageImpl<>(List.of(frame("A-1001")), PAGE, 1));

		PageResponseDto<FrameResponseDto> response = frameServiceHandler.listFramesByDonor(1L, null, PAGE);

		assertThat(response.content()).hasSize(1);
		assertThat(response.content().get(0).sealCode()).isEqualTo("A-1001");
	}

	@Test
	void GetSealCodes_Successful() {
		Frame frame = frame("A-1001");
		ReflectionTestUtils.setField(frame, "id", 7L);
		when(frameRepository.findAllById(Set.of(7L))).thenReturn(List.of(frame));

		assertThat(frameServiceHandler.getSealCodes(Set.of(7L))).containsExactly(Map.entry(7L, "A-1001"));
	}

	/** Deja el marco en el estado pedido recorriendo el circuito desde AVAILABLE. */
	private Frame frameAt(FrameStatus status) {
		Frame frame = frame("A-1001");
		if (status == FrameStatus.AVAILABLE) {
			return frame;
		}
		if (status == FrameStatus.RESERVED) {
			frame.reserve();
			return frame;
		}
		frame.markAsAssigned();
		if (status == FrameStatus.ASSIGNED) {
			return frame;
		}
		frame.markAsAtOptician();
		if (status == FrameStatus.AT_OPTICIAN) {
			return frame;
		}
		frame.markAsReady();
		if (status == FrameStatus.READY) {
			return frame;
		}
		frame.markAsDelivered();
		return frame;
	}

	private void mockFind(Frame frame) {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame));
		when(frameRepository.save(any(Frame.class))).thenAnswer(inv -> inv.getArgument(0));
	}

	@Test
	void MarkAsAssigned_Successful() {
		mockFind(frameAt(FrameStatus.AVAILABLE));

		assertThat(frameServiceHandler.markAsAssigned(1L, null).status()).isEqualTo(FrameStatus.ASSIGNED);
	}

	@Test
	void MarkAsAssigned_WhenFrameIsNotAvailable() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frameAt(FrameStatus.ASSIGNED)));

		// Es el chequeo que evita que dos beneficiarios se lleven el mismo marco.
		assertThatThrownBy(() -> frameServiceHandler.markAsAssigned(1L, null))
				.isInstanceOf(InvalidFrameTransitionException.class)
				.hasMessageContaining("no está disponible");
		verify(frameRepository, never()).save(any());
	}

	@Test
	void MarkAsAssigned_WhenFrameDoesNotExist() {
		when(frameRepository.findById(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> frameServiceHandler.markAsAssigned(999L, null))
				.isInstanceOf(FrameNotFoundException.class);
	}

	@Test
	void MarkAsAssigned_WhenApplicantHadReservedIt() {
		mockFind(frameAt(FrameStatus.RESERVED));

		assertThat(frameServiceHandler.markAsAssigned(1L, 1L).status()).isEqualTo(FrameStatus.ASSIGNED);
	}

	@Test
	void MarkAsAssigned_WhenReservedByAnotherApplicant() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frameAt(FrameStatus.RESERVED)));

		assertThatThrownBy(() -> frameServiceHandler.markAsAssigned(1L, null))
				.isInstanceOf(InvalidFrameTransitionException.class)
				.hasMessageContaining("reservado por otro beneficiario");
		verify(frameRepository, never()).save(any());
	}

	// El operador le asignó otro marco: el que había elegido en el probador vuelve al inventario.
	@Test
	void MarkAsAssigned_ReleasesTheFrameTheApplicantHadReserved() {
		Frame reserved = frameAt(FrameStatus.RESERVED);
		mockFind(frameAt(FrameStatus.AVAILABLE));
		when(frameRepository.findById(2L)).thenReturn(Optional.of(reserved));

		assertThat(frameServiceHandler.markAsAssigned(1L, 2L).status()).isEqualTo(FrameStatus.ASSIGNED);
		assertThat(reserved.getStatus()).isEqualTo(FrameStatus.AVAILABLE);
	}

	@Test
	void Reserve_Successful() {
		mockFind(frameAt(FrameStatus.AVAILABLE));

		assertThat(frameServiceHandler.reserve(1L).status()).isEqualTo(FrameStatus.RESERVED);
	}

	@Test
	void Reserve_WhenFrameIsNotAvailable() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frameAt(FrameStatus.RESERVED)));

		assertThatThrownBy(() -> frameServiceHandler.reserve(1L))
				.isInstanceOf(InvalidFrameTransitionException.class)
				.hasMessageContaining("ya no está disponible");
	}

	@Test
	void ReleaseReservations_ReturnsFramesToInventory() {
		Frame reserved = frameAt(FrameStatus.RESERVED);
		when(frameRepository.findAllById(List.of(1L))).thenReturn(List.of(reserved));

		frameServiceHandler.releaseReservations(List.of(1L));

		assertThat(reserved.getStatus()).isEqualTo(FrameStatus.AVAILABLE);
		verify(frameRepository).saveAll(List.of(reserved));
	}

	@Test
	void MarkAsAtOptician_Successful() {
		mockFind(frameAt(FrameStatus.ASSIGNED));

		assertThat(frameServiceHandler.markAsAtOptician(1L).status()).isEqualTo(FrameStatus.AT_OPTICIAN);
	}

	@Test
	void MarkAsReady_Successful() {
		mockFind(frameAt(FrameStatus.AT_OPTICIAN));

		assertThat(frameServiceHandler.markAsReady(1L).status()).isEqualTo(FrameStatus.READY);
	}

	@Test
	void MarkAsDelivered_Successful() {
		mockFind(frameAt(FrameStatus.READY));

		assertThat(frameServiceHandler.markAsDelivered(1L).status()).isEqualTo(FrameStatus.DELIVERED);
	}

	@Test
	void MarkAsDelivered_WhenFrameIsStillAtOptician() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frameAt(FrameStatus.AT_OPTICIAN)));

		assertThatThrownBy(() -> frameServiceHandler.markAsDelivered(1L))
				.isInstanceOf(InvalidFrameTransitionException.class)
				.hasMessageContaining("cristales");
	}

	@Test
	void ReturnToInventory_Successful() {
		mockFind(frameAt(FrameStatus.AT_OPTICIAN));

		// Cancelar la asignación devuelve el marco al stock desde cualquier punto del circuito.
		assertThat(frameServiceHandler.returnToInventory(1L).status()).isEqualTo(FrameStatus.AVAILABLE);
	}

	@Test
	void ReturnToInventory_WhenFrameWasAlreadyDelivered() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frameAt(FrameStatus.DELIVERED)));

		assertThatThrownBy(() -> frameServiceHandler.returnToInventory(1L))
				.isInstanceOf(InvalidFrameTransitionException.class)
				.hasMessageContaining("no vuelve al inventario");
	}

	// --- Foto del marco para el probador virtual (RF-18) ---

	private FrameImageUploadRequestDto imageRequest(String contentType) {
		return new FrameImageUploadRequestDto(new byte[] { 1, 2, 3 }, contentType, "marco.png");
	}

	private FrameImageUploadRequestDto sourceRequest() {
		return new FrameImageUploadRequestDto(new byte[] { 4, 5, 6 }, "image/jpeg", "foto.jpg");
	}

	@Test
	void UploadFrameImage_Successful() {
		mockFind(frame("A-1001"));

		FrameResponseDto response = frameServiceHandler.uploadFrameImage(1L, imageRequest("image/png"), sourceRequest());

		assertThat(response.imageOriginalName()).isEqualTo("marco.png");
		assertThat(response.sourcePhotoName()).isEqualTo("foto.jpg");
		verify(r2StorageClient).upload(startsWith("frames/1/source/"), any(), eq("image/jpeg"));
		// La key va prefijada por marco para poder mover el prefijo de bucket más adelante.
		verify(r2StorageClient).upload(startsWith("frames/1/"), any(), eq("image/png"));
	}

	@Test
	void UploadFrameImage_WithoutTryOnImage() {
		Frame frame = frame("A-1001");
		frame.attachImage("frames/1/vieja.png", "image/png", "vieja.png", "frames/1/source/vieja.jpg", "image/jpeg",
				"vieja.jpg");
		mockFind(frame);

		FrameResponseDto response = frameServiceHandler.uploadFrameImage(1L, null, sourceRequest());

		assertThat(response.imageOriginalName()).isNull();
		assertThat(response.sourcePhotoName()).isEqualTo("foto.jpg");
		verify(r2StorageClient).upload(startsWith("frames/1/source/"), any(), eq("image/jpeg"));
		verify(r2StorageClient, never()).upload(any(), any(), eq("image/png"));
		// El recorte viejo era de la foto reemplazada: el marco sale del probador.
		verify(r2StorageClient).delete("frames/1/vieja.png");
		verify(r2StorageClient).delete("frames/1/source/vieja.jpg");
	}

	@Test
	void UploadFrameImage_OnlyCutOut() {
		Frame frame = frame("A-1001");
		frame.attachImage("frames/1/vieja.png", "image/png", "vieja.png", "frames/1/source/foto.jpg", "image/jpeg",
				"foto.jpg");
		mockFind(frame);

		FrameResponseDto response = frameServiceHandler.uploadFrameImage(1L, imageRequest("image/png"), null);

		assertThat(response.sourcePhotoName()).isEqualTo("foto.jpg");
		assertThat(frame.getSourcePhotoKey()).isEqualTo("frames/1/source/foto.jpg");
		verify(r2StorageClient).delete("frames/1/vieja.png");
		verify(r2StorageClient, never()).delete("frames/1/source/foto.jpg");
	}

	@Test
	void UploadFrameImage_OnlyCutOutWhenFrameHasNone() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame("A-1001")));

		assertThatThrownBy(() -> frameServiceHandler.uploadFrameImage(1L, imageRequest("image/png"), null))
				.isInstanceOf(InvalidFrameImageException.class);
		verify(r2StorageClient, never()).upload(any(), any(), any());
	}

	@Test
	void UploadFrameImage_WhenFileIsJpeg() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame("A-1001")));

		// Sin canal alfa el marco taparía media cara: se rechaza antes de subirlo a R2.
		assertThatThrownBy(() -> frameServiceHandler.uploadFrameImage(1L, imageRequest("image/jpeg"), sourceRequest()))
				.isInstanceOf(InvalidFrameImageException.class)
				.hasMessageContaining("PNG o WEBP");
		verify(r2StorageClient, never()).upload(any(), any(), any());
	}

	@Test
	void UploadFrameImage_WhenFileIsEmpty() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame("A-1001")));

		assertThatThrownBy(() -> frameServiceHandler.uploadFrameImage(1L,
				new FrameImageUploadRequestDto(new byte[0], "image/png", "marco.png"), sourceRequest()))
				.isInstanceOf(InvalidFrameImageException.class)
				.hasMessageContaining("vacío");
		verify(r2StorageClient, never()).upload(any(), any(), any());
	}

	@Test
	void UploadFrameImage_ReplacesPreviousImage() {
		Frame frame = frame("A-1001");
		frame.attachImage("frames/1/vieja.png", "image/png", "vieja.png", "frames/1/source/vieja.jpg", "image/jpeg",
				"vieja.jpg");
		mockFind(frame);

		frameServiceHandler.uploadFrameImage(1L, imageRequest("image/png"), sourceRequest());

		verify(r2StorageClient).delete("frames/1/vieja.png");
		verify(r2StorageClient).delete("frames/1/source/vieja.jpg");
	}

	@Test
	void UploadFrameImage_WhenDeletingPreviousImageFails() {
		Frame frame = frame("A-1001");
		frame.attachImage("frames/1/vieja.png", "image/png", "vieja.png", "frames/1/source/vieja.jpg", "image/jpeg",
				"vieja.jpg");
		mockFind(frame);
		doThrow(new RuntimeException("R2 caído")).when(r2StorageClient).delete(any());

		// Borrar la foto vieja no es crítico: queda huérfana en R2 pero el marco ya apunta a la nueva.
		assertThat(frameServiceHandler.uploadFrameImage(1L, imageRequest("image/png"), sourceRequest())
				.imageOriginalName()).isEqualTo("marco.png");
	}

	@Test
	void GetFrameImage_Successful() {
		Frame frame = frame("A-1001");
		frame.attachImage("frames/1/foto.png", "image/png", "foto.png", "frames/1/source/foto.jpg", "image/jpeg",
				"foto.jpg");
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame));
		LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(15);
		when(r2StorageClient.presignedGetUrl("frames/1/foto.png"))
				.thenReturn(new PresignedUrl("https://r2/firmada", expiresAt));

		FrameImageResponseDto response = frameServiceHandler.getFrameImage(1L);

		assertThat(response.url()).isEqualTo("https://r2/firmada");
		assertThat(response.expiresAt()).isEqualTo(expiresAt);
		assertThat(response.fileName()).isEqualTo("foto.png");
	}

	@Test
	void GetFrameImage_WhenFrameHasNoImage() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame("A-1001")));

		assertThatThrownBy(() -> frameServiceHandler.getFrameImage(1L))
				.isInstanceOf(FrameImageNotFoundException.class);
	}

	@Test
	void UploadFrameImage_WhenSourcePhotoIsNotAnImage() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame("A-1001")));

		assertThatThrownBy(() -> frameServiceHandler.uploadFrameImage(1L, imageRequest("image/png"),
				new FrameImageUploadRequestDto(new byte[] { 1 }, "application/pdf", "foto.pdf")))
				.isInstanceOf(InvalidFrameImageException.class)
				.hasMessageContaining("original");
		verify(r2StorageClient, never()).upload(any(), any(), any());
	}

	@Test
	void GetFrameSourcePhoto_Successful() {
		Frame frame = frame("A-1001");
		frame.attachImage("frames/1/foto.png", "image/png", "foto.png", "frames/1/source/foto.jpg", "image/jpeg",
				"foto.jpg");
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame));
		when(r2StorageClient.presignedGetUrl("frames/1/source/foto.jpg"))
				.thenReturn(new PresignedUrl("https://r2/original", LocalDateTime.now().plusMinutes(15)));

		FrameImageResponseDto response = frameServiceHandler.getFrameSourcePhoto(1L);

		assertThat(response.url()).isEqualTo("https://r2/original");
		assertThat(response.fileName()).isEqualTo("foto.jpg");
	}

	@Test
	void GetFrameSourcePhoto_WhenFrameHasNone() {
		when(frameRepository.findById(1L)).thenReturn(Optional.of(frame("A-1001")));

		assertThatThrownBy(() -> frameServiceHandler.getFrameSourcePhoto(1L))
				.isInstanceOf(FrameImageNotFoundException.class)
				.hasMessageContaining("original");
	}

	@Test
	void CountReceived_DelegatesToRepository() {
		LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
		LocalDateTime to = LocalDateTime.of(2026, 2, 1, 0, 0);
		when(frameRepository.countByReceivedAtBetween(from, to)).thenReturn(3L);

		assertThat(frameServiceHandler.countReceived(from, to)).isEqualTo(3L);
	}
}
