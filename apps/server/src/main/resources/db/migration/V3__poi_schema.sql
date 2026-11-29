CREATE SCHEMA IF NOT EXISTS poi_catalog;

create table poi_catalog.poi
(
    popularity_score       float(53)    not null,
    visit_duration_minutes integer,
    category               varchar(255) check ((category in
                                                ('NATURE', 'ART', 'HISTORY', 'ARCHITECTURE',
                                                 'RELIGION', 'LEISURE', 'GASTRONOMY',
                                                 'URBAN_LIFE'))),
    description            varchar(255),
    display_name           varchar(255),
    id                     varchar(255) not null,
    category_vector        vector(9),
    item_embedding         vector(1024),
    location               geometry(Point, 4326),
    primary key (id)
);
create table poi_catalog.poi_photo
(
    attribution varchar(255),
    poi_id      varchar(255) not null,
    url         varchar(255)
);
alter table if exists poi_catalog.poi_photo
    add constraint FKlvebqq66vddm4ios471ysfpxc foreign key (poi_id) references poi_catalog.poi;

create index idx_poi_location on poi_catalog.poi using gist (location);