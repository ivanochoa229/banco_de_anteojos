package com.banco.anteojos.backend.business.frames.entities;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import com.banco.anteojos.backend.business.frames.exception.InvalidFrameTransitionException;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

@Entity
@Table(name = "frames")
@Getter
public class Frame {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** FK plana, sin @ManyToOne: mantiene el dominio frames aislado de la entidad Donor. */
	private Long donorId;

	private String sealCode;

	@Enumerated(EnumType.STRING)
	private FrameType frameType;

	@Enumerated(EnumType.STRING)
	private FrameMaterial material;

	/** Ancho del cristal en mm. */
	private Integer lensWidthMm;

	/** Ancho del puente en mm. */
	private Integer bridgeWidthMm;

	/** Largo de la patilla en mm. */
	private Integer templeLengthMm;

	@Enumerated(EnumType.STRING)
	private FrameStatus status;

	/** Foto recortada del marco para el probador virtual. Null mientras nadie le saque una. */
	private String imageKey;

	private String imageContentType;

	private String imageOriginalName;

	/** La misma foto antes del recorte, tal como la subió el operador. */
	private String sourcePhotoKey;

	private String sourcePhotoContentType;

	private String sourcePhotoName;

	private LocalDateTime receivedAt;

	protected Frame() {
	}

	public Frame(Long donorId, String sealCode, FrameType frameType, FrameMaterial material,
			Integer lensWidthMm, Integer bridgeWidthMm, Integer templeLengthMm) {
		this.donorId = donorId;
		// El precinto se escribe a mano sobre el marco; normalizar a mayúsculas evita que
		// "a-100" y "A-100" convivan como dos marcos distintos.
		this.sealCode = sealCode.trim().toUpperCase();
		this.frameType = frameType;
		this.material = material;
		this.lensWidthMm = lensWidthMm;
		this.bridgeWidthMm = bridgeWidthMm;
		this.templeLengthMm = templeLengthMm;
		this.status = FrameStatus.AVAILABLE;
		this.receivedAt = LocalDateTime.now();
	}

	public static String normalizeSealCode(String sealCode) {
		return sealCode.trim().toUpperCase();
	}

	/**
	 * Adjunta la foto del marco (recortada y original) y devuelve las keys que reemplazó, para que
	 * quien llama pueda borrar esos objetos en R2. Los datos de la recortada van en null cuando el
	 * marco no se carga para el probador.
	 */
	public List<String> attachImage(String key, String contentType, String originalName, String sourceKey,
			String sourceContentType, String sourceName) {
		List<String> previousKeys = Stream.of(this.imageKey, this.sourcePhotoKey).filter(Objects::nonNull).toList();
		this.imageKey = key;
		this.imageContentType = contentType;
		this.imageOriginalName = originalName;
		this.sourcePhotoKey = sourceKey;
		this.sourcePhotoContentType = sourceContentType;
		this.sourcePhotoName = sourceName;
		return previousKeys;
	}

	/** Cambia solo la recortada y devuelve la key que reemplazó. La original queda como está. */
	public String replaceImage(String key, String contentType, String originalName) {
		String previousKey = this.imageKey;
		this.imageKey = key;
		this.imageContentType = contentType;
		this.imageOriginalName = originalName;
		return previousKey;
	}

	public boolean hasImage() {
		return imageKey != null;
	}

	public boolean hasSourcePhoto() {
		return sourcePhotoKey != null;
	}

	/** Corrige atributos cargados a mano (precinto, tipo, material, medidas). No toca el estado. */
	public void updateDetails(String sealCode, FrameType frameType, FrameMaterial material,
			Integer lensWidthMm, Integer bridgeWidthMm, Integer templeLengthMm) {
		this.sealCode = normalizeSealCode(sealCode);
		this.frameType = frameType;
		this.material = material;
		this.lensWidthMm = lensWidthMm;
		this.bridgeWidthMm = bridgeWidthMm;
		this.templeLengthMm = templeLengthMm;
	}

	/** Lo reserva un beneficiario desde el probador: solo se puede sacar del inventario disponible. */
	public void reserve() {
		requireStatus(FrameStatus.AVAILABLE, "El marco ya no está disponible");
		this.status = FrameStatus.RESERVED;
	}

	/** La reserva se canceló o venció: el marco vuelve al inventario. */
	public void releaseReservation() {
		requireStatus(FrameStatus.RESERVED, "El marco no está reservado");
		this.status = FrameStatus.AVAILABLE;
	}

	/** Lo asigna el operador sacándolo del inventario disponible. */
	public void markAsAssigned() {
		if (status == FrameStatus.RESERVED) {
			throw new InvalidFrameTransitionException("El marco está reservado por otro beneficiario");
		}
		requireStatus(FrameStatus.AVAILABLE, "El marco no está disponible en el inventario");
		this.status = FrameStatus.ASSIGNED;
	}

	/** Se le asigna al beneficiario que lo había reservado: la reserva se concreta. */
	public void assignReserved() {
		requireStatus(FrameStatus.RESERVED, "El marco no está reservado");
		this.status = FrameStatus.ASSIGNED;
	}

	public void markAsAtOptician() {
		requireStatus(FrameStatus.ASSIGNED, "El marco no está asignado a un beneficiario");
		this.status = FrameStatus.AT_OPTICIAN;
	}

	public void markAsReady() {
		requireStatus(FrameStatus.AT_OPTICIAN, "El marco no está en la óptica");
		this.status = FrameStatus.READY;
	}

	public void markAsDelivered() {
		requireStatus(FrameStatus.READY, "El marco todavía no tiene los cristales colocados");
		this.status = FrameStatus.DELIVERED;
	}

	/**
	 * Vuelve al inventario cuando se cancela la asignación. Un marco ya entregado no vuelve:
	 * está puesto en la cara de alguien.
	 *
	 * <p>Cancelar con el marco en la óptica también lo deja disponible, a propósito: la
	 * fundación puede pedirlo de vuelta, y el inventario refleja a qué marco se le puede dar
	 * otro destino, no dónde está parado físicamente en este momento.
	 */
	public void returnToInventory() {
		if (status == FrameStatus.DELIVERED || status == FrameStatus.DISCARDED) {
			throw new InvalidFrameTransitionException("El marco ya salió de circulación y no vuelve al inventario");
		}
		this.status = FrameStatus.AVAILABLE;
	}

	/**
	 * Baja definitiva (rotura, deterioro). Solo desde AVAILABLE: uno en curso por una
	 * asignación primero tiene que volver al inventario con {@link #returnToInventory()}.
	 */
	public void discard() {
		requireStatus(FrameStatus.AVAILABLE, "Solo se puede dar de baja un marco disponible en el inventario");
		this.status = FrameStatus.DISCARDED;
	}

	private void requireStatus(FrameStatus expected, String message) {
		if (status != expected) {
			throw new InvalidFrameTransitionException(message);
		}
	}
}
