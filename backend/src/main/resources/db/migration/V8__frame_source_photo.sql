-- Foto tal como la subió el operador, antes de recortar el fondo. image_key sigue siendo la foto
-- procesada (la que usa el probador). Nullable: los marcos cargados antes no la tienen.
ALTER TABLE frames ADD COLUMN source_photo_key VARCHAR(255);
ALTER TABLE frames ADD COLUMN source_photo_content_type VARCHAR(100);
ALTER TABLE frames ADD COLUMN source_photo_name VARCHAR(255);
