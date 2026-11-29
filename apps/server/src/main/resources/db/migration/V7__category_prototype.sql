-- Imported from import.category_prototype (see CategoryPrototypeImportService),
-- excluding "other" - only the 8 PoiCategory values have a slider.
CREATE TABLE user_profiling.category_prototype
(
    category       VARCHAR(255) PRIMARY KEY CHECK (category IN
                    ('NATURE', 'ART', 'HISTORY', 'ARCHITECTURE',
                     'RELIGION', 'LEISURE', 'GASTRONOMY', 'URBAN_LIFE')),
    item_embedding VECTOR(1024) NOT NULL
);
