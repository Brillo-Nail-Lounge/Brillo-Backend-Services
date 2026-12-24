-- Creates one database per microservice. Runs once when the postgres volume
-- is first initialized (mounted at /docker-entrypoint-initdb.d).
CREATE DATABASE auth_db;
CREATE DATABASE catalog_db;
CREATE DATABASE booking_db;
CREATE DATABASE testimonial_db;
CREATE DATABASE staff_db;
