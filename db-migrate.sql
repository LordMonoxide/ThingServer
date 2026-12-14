START TRANSACTION;

-- Create the lookup table for sensor names and display labels
CREATE TABLE sensor_names (
                              id INT NOT NULL PRIMARY KEY AUTO_INCREMENT,
                              name CHAR(20),
                              display CHAR(20)
) ENGINE=InnoDB;

-- Populate sensor_names from distinct sensors in the existing readings table
INSERT INTO sensor_names (name, display)
SELECT DISTINCT
    sensor AS name,
    sensor AS display
FROM readings
WHERE sensor IS NOT NULL AND TRIM(sensor) <> ''
ORDER BY sensor;

-- Create the new readings table with foreign key to sensor_names(id)
CREATE TABLE readings_new (
                              sensor_id INT NOT NULL,
                              reading FLOAT NOT NULL,
                              timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                              INDEX idx_sensor_timestamp (sensor_id, timestamp),
                              CONSTRAINT fk_readings_sensor
                                  FOREIGN KEY (sensor_id) REFERENCES sensor_names(id)
                                      ON DELETE RESTRICT
                                      ON UPDATE CASCADE
) ENGINE=InnoDB;

-- Copy existing readings mapped to sensor_names.id
INSERT INTO readings_new (sensor_id, reading, timestamp)
SELECT
    sn.id,
    r.reading,
    r.timestamp
FROM readings r
         INNER JOIN sensor_names sn
                    ON sn.name = r.sensor;

-- Swap tables (keep old table as backup until verified)
RENAME TABLE
    readings TO readings_old,
    readings_new TO readings;

COMMIT;
