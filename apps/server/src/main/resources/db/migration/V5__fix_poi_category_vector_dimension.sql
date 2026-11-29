-- CategoryVector dropped its 9th ("other") dimension; align the already
-- imported data with the 8-category vector now used in code. Existing
-- rows keep their first 8 values (nature..urban_life in that order), the
-- trailing "other" value is discarded.
ALTER TABLE poi_catalog.poi
    ALTER COLUMN category_vector TYPE vector(8)
    USING (category_vector::real[])[1:8]::vector(8);
