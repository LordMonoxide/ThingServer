DROP DATABASE IF EXISTS weather;

CREATE DATABASE IF NOT EXISTS weather
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'weather'@'localhost' IDENTIFIED BY 'weather';

GRANT ALL PRIVILEGES ON weather.* TO 'weather'@'localhost';

USE weather;

CREATE TABLE sensor_names (
    id INT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    name char(20),
    display char(20)
) ENGINE=InnoDB;

CREATE TABLE sensor_types (
    id INT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    name char(20),
    display char(20)
) ENGINE=InnoDB;

CREATE TABLE readings (
    sensor_name_id INT NOT NULL,
    sensor_type_id INT NOT NULL,
    reading FLOAT NOT NULL,
    timestamp TIMESTAMP DEFAULT current_timestamp() NOT NULL,
    INDEX idx_sensor_timestamp (sensor_name_id, sensor_type_id, timestamp),
    CONSTRAINT fk_readings_sensor_name FOREIGN KEY (sensor_name_id) REFERENCES sensor_names(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_readings_sensor_type FOREIGN KEY (sensor_type_id) REFERENCES sensor_types(id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE daily (
    sensor_name_id INT NOT NULL,
    sensor_type_id INT NOT NULL,
    date DATE NOT NULL,
    high FLOAT NOT NULL,
    low FLOAT NOT NULL,
    CONSTRAINT idx_date_sensor UNIQUE (date, sensor_name_id, sensor_type_id),
    CONSTRAINT fk_daily_sensor_name FOREIGN KEY (sensor_name_id) REFERENCES sensor_names(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_daily_sensor_type FOREIGN KEY (sensor_type_id) REFERENCES sensor_types(id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;
