package com.banco.anteojos.backend.business.frames;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.banco.anteojos.backend.business.common.SearchTerms;
import com.banco.anteojos.backend.business.common.dto.response.PageResponseDto;
import com.banco.anteojos.backend.business.frames.dto.request.FrameCreationRequestDto;
import com.banco.anteojos.backend.business.frames.dto.request.FrameImageUploadRequestDto;
import com.banco.anteojos.backend.business.frames.dto.response.FrameImageResponseDto;
import com.banco.anteojos.backend.business.frames.dto.response.FrameResponseDto;
import com.banco.anteojos.backend.business.frames.entities.Frame;
import com.banco.anteojos.backend.business.frames.entities.FrameStatus;
import com.banco.anteojos.backend.business.frames.exception.FrameImageNotFoundException;
import com.banco.anteojos.backend.business.frames.exception.FrameNotFoundException;
import com.banco.anteojos.backend.business.frames.exception.InvalidFrameImageException;
import com.banco.anteojos.backend.business.frames.exception.SealCodeAlreadyExistsException;
import com.banco.anteojos.backend.persistence.frames.FramePostgresSqlRepository;
import com.banco.anteojos.backend.thirdPartyServiceComunication.storage.PresignedUrl;
import com.banco.anteojos.backend.thirdPartyServiceComunication.storage.R2StorageClient;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class FrameServiceHandler implements FrameService {

	/**
	 * Solo formatos con canal alfa. El probador dibuja la foto del marco encima de la cara: un
	 * JPG no tiene transparencia y se superpondría como un rectángulo opaco tapando media cara.
	 */
	private static final Map<String, String> ALLOWED_IMAGE_TYPES = Map.of(
			"image/png", "png",
			"image/webp", "webp");

	/** La original no va al probador, así que además admite el JPG que sacan las cámaras. */
	private static final Map<String, String> ALLOWED_SOURCE_PHOTO_TYPES = Map.of(
			"image/jpeg", "jpg",
			"image/png", "png",
			"image/webp", "webp");

	private final FramePostgresSqlRepository frameRepository;
	private final R2StorageClient r2StorageClient;

	@Override
	public FrameResponseDto createFrame(Long donorId, FrameCreationRequestDto request) {
		String sealCode = Frame.normalizeSealCode(request.sealCode());
		if (frameRepository.findBySealCode(sealCode).isPresent()) {
			throw new SealCodeAlreadyExistsException();
		}
		Frame frame = frameRepository.save(new Frame(donorId, sealCode, request.frameType(),
				request.material(), request.lensWidthMm(), request.bridgeWidthMm(), request.templeLengthMm()));
		return toResponse(frame);
	}

	@Override
	public FrameResponseDto getFrame(Long frameId) {
		return toResponse(findFrame(frameId));
	}

	@Override
	public FrameResponseDto updateFrame(Long frameId, FrameCreationRequestDto request) {
		Frame frame = findFrame(frameId);
		String sealCode = Frame.normalizeSealCode(request.sealCode());
		// Solo choca contra otro marco si el precinto realmente cambió: conservarlo no debe
		// chocar contra el propio registro.
		if (!sealCode.equals(frame.getSealCode()) && frameRepository.findBySealCode(sealCode).isPresent()) {
			throw new SealCodeAlreadyExistsException();
		}
		frame.updateDetails(sealCode, request.frameType(), request.material(), request.lensWidthMm(),
				request.bridgeWidthMm(), request.templeLengthMm());
		return toResponse(frameRepository.save(frame));
	}

	@Override
	public FrameResponseDto discardFrame(Long frameId) {
		return transition(frameId, Frame::discard);
	}

	@Override
	public List<FrameResponseDto> getFrames(List<Long> frameIds) {
		List<Frame> frames = frameRepository.findAllById(frameIds);
		// findAllById ignora en silencio los ids inexistentes: la diferencia de tamaño los delata.
		if (frames.size() != Set.copyOf(frameIds).size()) {
			throw new FrameNotFoundException();
		}
		return frames.stream().map(this::toResponse).toList();
	}

	@Override
	public FrameResponseDto uploadFrameImage(Long frameId, FrameImageUploadRequestDto image,
			FrameImageUploadRequestDto sourcePhoto) {
		Frame frame = findFrame(frameId);
		if (sourcePhoto == null) {
			return replaceCutOut(frame, image);
		}
		// Se validan las dos antes de subir nada, para no dejar en R2 la mitad de un par rechazado.
		String extension = image == null ? null : validateImage(image);
		String sourceExtension = validateSourcePhoto(sourcePhoto);

		String key = null;
		if (image != null) {
			key = "frames/%d/%s.%s".formatted(frameId, UUID.randomUUID(), extension);
			r2StorageClient.upload(key, image.content(), image.contentType());
		}
		String sourceKey = "frames/%d/source/%s.%s".formatted(frameId, UUID.randomUUID(), sourceExtension);
		r2StorageClient.upload(sourceKey, sourcePhoto.content(), sourcePhoto.contentType());

		List<String> previousKeys = frame.attachImage(key, image == null ? null : image.contentType(),
				image == null ? null : image.originalName(), sourceKey, sourcePhoto.contentType(),
				sourcePhoto.originalName());
		FrameResponseDto response = toResponse(frameRepository.save(frame));

		deleteReplaced(frameId, previousKeys);
		return response;
	}

	/** Corrige el recorte de un marco que ya está en el probador: la foto original no cambia. */
	private FrameResponseDto replaceCutOut(Frame frame, FrameImageUploadRequestDto image) {
		if (image == null || !frame.hasImage()) {
			throw new InvalidFrameImageException("Falta la foto original del marco");
		}
		String key = "frames/%d/%s.%s".formatted(frame.getId(), UUID.randomUUID(), validateImage(image));
		r2StorageClient.upload(key, image.content(), image.contentType());

		String previousKey = frame.replaceImage(key, image.contentType(), image.originalName());
		FrameResponseDto response = toResponse(frameRepository.save(frame));
		deleteReplaced(frame.getId(), List.of(previousKey));
		return response;
	}

	// Limpiar las fotos reemplazadas no es crítico: si falla queda un huérfano en R2, pero el
	// marco ya apunta a las nuevas y el operador no tiene por qué enterarse.
	private void deleteReplaced(Long frameId, List<String> previousKeys) {
		for (String previousKey : previousKeys) {
			try {
				r2StorageClient.delete(previousKey);
			} catch (RuntimeException e) {
				log.warn("No se pudo borrar la foto reemplazada {} del marco {}", previousKey, frameId, e);
			}
		}
	}

	@Override
	public FrameImageResponseDto getFrameImage(Long frameId) {
		Frame frame = findFrame(frameId);
		if (!frame.hasImage()) {
			throw new FrameImageNotFoundException();
		}
		return toImageResponse(frame.getImageKey(), frame.getImageOriginalName(), frame.getImageContentType());
	}

	@Override
	public FrameImageResponseDto getFrameSourcePhoto(Long frameId) {
		Frame frame = findFrame(frameId);
		if (!frame.hasSourcePhoto()) {
			throw new FrameImageNotFoundException("El marco no tiene guardada la foto original");
		}
		return toImageResponse(frame.getSourcePhotoKey(), frame.getSourcePhotoName(),
				frame.getSourcePhotoContentType());
	}

	private FrameImageResponseDto toImageResponse(String key, String fileName, String contentType) {
		PresignedUrl presigned = r2StorageClient.presignedGetUrl(key);
		return new FrameImageResponseDto(presigned.url(), presigned.expiresAt(), fileName, contentType);
	}

	/** Devuelve la extensión que corresponde al content type, ya validado. */
	private String validateImage(FrameImageUploadRequestDto request) {
		return validateFile(request, ALLOWED_IMAGE_TYPES,
				"La foto del marco debe ser PNG o WEBP con el fondo recortado: un JPG no tiene "
						+ "transparencia y en el probador se vería como un recuadro sobre la cara");
	}

	private String validateSourcePhoto(FrameImageUploadRequestDto request) {
		return validateFile(request, ALLOWED_SOURCE_PHOTO_TYPES, "La foto original debe ser JPG, PNG o WEBP");
	}

	private String validateFile(FrameImageUploadRequestDto request, Map<String, String> allowedTypes,
			String typeError) {
		if (request.content() == null || request.content().length == 0) {
			throw new InvalidFrameImageException("El archivo está vacío");
		}
		// Map.of no admite buscar una clave null, y un multipart puede venir sin content type.
		String extension = request.contentType() == null ? null : allowedTypes.get(request.contentType());
		if (extension == null) {
			throw new InvalidFrameImageException(typeError);
		}
		return extension;
	}

	@Override
	public PageResponseDto<FrameResponseDto> listFrames(FrameStatus status, String search, boolean withImage,
			Pageable pageable) {
		return PageResponseDto.from(frameRepository
				.search(status, withImage, SearchTerms.normalize(search), pageable).map(this::toResponse));
	}

	@Override
	public PageResponseDto<FrameResponseDto> listFramesByDonor(Long donorId, FrameStatus status,
			Pageable pageable) {
		return PageResponseDto.from(frameRepository.findByDonor(donorId, status, pageable).map(this::toResponse));
	}

	@Override
	public Map<Long, String> getSealCodes(Collection<Long> frameIds) {
		return frameRepository.findAllById(frameIds).stream()
				.collect(Collectors.toMap(Frame::getId, Frame::getSealCode));
	}

	@Override
	public long countReceived(LocalDateTime from, LocalDateTime to) {
		return frameRepository.countByReceivedAtBetween(from, to);
	}

	@Override
	public FrameResponseDto markAsAssigned(Long frameId, Long applicantReservedFrameId) {
		if (frameId.equals(applicantReservedFrameId)) {
			return transition(frameId, Frame::assignReserved);
		}
		if (applicantReservedFrameId != null) {
			transition(applicantReservedFrameId, Frame::releaseReservation);
		}
		return transition(frameId, Frame::markAsAssigned);
	}

	@Override
	public FrameResponseDto reserve(Long frameId) {
		return transition(frameId, Frame::reserve);
	}

	@Override
	public void releaseReservations(Collection<Long> frameIds) {
		List<Frame> frames = frameRepository.findAllById(frameIds);
		frames.forEach(Frame::releaseReservation);
		frameRepository.saveAll(frames);
	}

	@Override
	public FrameResponseDto markAsAtOptician(Long frameId) {
		return transition(frameId, Frame::markAsAtOptician);
	}

	@Override
	public FrameResponseDto markAsReady(Long frameId) {
		return transition(frameId, Frame::markAsReady);
	}

	@Override
	public FrameResponseDto markAsDelivered(Long frameId) {
		return transition(frameId, Frame::markAsDelivered);
	}

	@Override
	public FrameResponseDto returnToInventory(Long frameId) {
		return transition(frameId, Frame::returnToInventory);
	}

	/** Cada transición valida su estado de origen dentro de la entidad y falla si no encaja. */
	private FrameResponseDto transition(Long frameId, Consumer<Frame> transition) {
		Frame frame = findFrame(frameId);
		transition.accept(frame);
		return toResponse(frameRepository.save(frame));
	}

	private Frame findFrame(Long frameId) {
		return frameRepository.findById(frameId).orElseThrow(FrameNotFoundException::new);
	}

	private FrameResponseDto toResponse(Frame frame) {
		return new FrameResponseDto(frame.getId(), frame.getDonorId(), frame.getSealCode(),
				frame.getFrameType(), frame.getMaterial(), frame.getLensWidthMm(), frame.getBridgeWidthMm(),
				frame.getTempleLengthMm(), frame.getStatus(), frame.getImageOriginalName(), frame.getSourcePhotoName(),
				frame.getReceivedAt());
	}
}
