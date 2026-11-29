-- V4__widen_poi_photo_text_columns.sql
alter table poi_catalog.poi_photo alter column url type text;
alter table poi_catalog.poi_photo alter column attribution type text;