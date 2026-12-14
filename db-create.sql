DROP DATABASE IF EXISTS weather;

CREATE DATABASE IF NOT EXISTS weather
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'weather'@'localhost' IDENTIFIED BY 'weather';

GRANT ALL PRIVILEGES ON weather.* TO 'weather'@'localhost';

USE weather;

CREATE TABLE daily (
    date DATE NOT NULL,
    sensor CHAR(20) NOT NULL,
    high FLOAT NOT NULL,
    low FLOAT NOT NULL,
    CONSTRAINT idx_date_sensor UNIQUE (date, sensor)
) ENGINE=InnoDB;

CREATE TABLE readings (
    sensor CHAR(20) NOT NULL,
    reading FLOAT NOT NULL,
    timestamp TIMESTAMP DEFAULT current_timestamp() NOT NULL,
    INDEX idx_timestamp (timestamp)
) ENGINE=InnoDB;
