START TRANSACTION;

-- Create lookup tables
CREATE TABLE sensor_names (
                              id INT NOT NULL PRIMARY KEY AUTO_INCREMENT,
                              name CHAR(20),
                              display CHAR(20)
) ENGINE=InnoDB;

CREATE TABLE sensor_types (
                              id INT NOT NULL PRIMARY KEY AUTO_INCREMENT,
                              name CHAR(20),
                              display CHAR(20)
) ENGINE=InnoDB;

-- Populate distinct sensor names (part before first '_')
-- Falls back to full sensor value if no '_' is present
INSERT INTO sensor_names (name, display)
SELECT DISTINCT
    CASE
        WHEN LOCATE('_', sensor) > 0 THEN LEFT(sensor, LOCATE('_', sensor) - 1)
        ELSE sensor
        END AS name,
    CASE
        WHEN LOCATE('_', sensor) > 0 THEN LEFT(sensor, LOCATE('_', sensor) - 1)
        ELSE sensor
        END AS display
FROM readings
WHERE sensor IS NOT NULL AND TRIM(sensor) <> '';

-- Populate distinct sensor types (part after first '_')
-- Uses 'unknown' if no '_' is present or suffix is empty
INSERT INTO sensor_types (name, display)
SELECT DISTINCT
    CASE
        WHEN LOCATE('_', sensor) > 0 AND CHAR_LENGTH(SUBSTRING(sensor, LOCATE('_', sensor) + 1)) > 0
            THEN SUBSTRING(sensor, LOCATE('_', sensor) + 1)
        ELSE 'unknown'
        END AS name,
    CASE
        WHEN LOCATE('_', sensor) > 0 AND CHAR_LENGTH(SUBSTRING(sensor, LOCATE('_', sensor) + 1)) > 0
            THEN SUBSTRING(sensor, LOCATE('_', sensor) + 1)
        ELSE 'unknown'
        END AS display
FROM readings
WHERE sensor IS NOT NULL AND TRIM(sensor) <> '';

-- Create the new readings table with foreign keys to both lookup tables
CREATE TABLE readings_new (
                              sensor_name_id INT NOT NULL,
                              sensor_type_id INT NOT NULL,
                              reading FLOAT NOT NULL,
                              timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                              INDEX idx_sensor_timestamp (sensor_name_id, sensor_type_id, timestamp),
                              CONSTRAINT fk_readings_sensor_name
                                  FOREIGN KEY (sensor_name_id) REFERENCES sensor_names(id)
                                      ON DELETE RESTRICT
                                      ON UPDATE CASCADE,
                              CONSTRAINT fk_readings_sensor_type
                                  FOREIGN KEY (sensor_type_id) REFERENCES sensor_types(id)
                                      ON DELETE RESTRICT
                                      ON UPDATE CASCADE
) ENGINE=InnoDB;

-- Copy and map existing readings to sensor_name_id and sensor_type_id
INSERT INTO readings_new (sensor_name_id, sensor_type_id, reading, timestamp)
SELECT
    sn.id AS sensor_name_id,
    st.id AS sensor_type_id,
    r.reading,
    r.timestamp
FROM readings r
         INNER JOIN sensor_names sn
                    ON sn.name = CASE
                                     WHEN LOCATE('_', r.sensor) > 0 THEN LEFT(r.sensor, LOCATE('_', r.sensor) - 1)
                                     ELSE r.sensor
                        END
         INNER JOIN sensor_types st
                    ON st.name = CASE
                                     WHEN LOCATE('_', r.sensor) > 0 AND CHAR_LENGTH(SUBSTRING(r.sensor, LOCATE('_', r.sensor) + 1)) > 0
                                         THEN SUBSTRING(r.sensor, LOCATE('_', r.sensor) + 1)
                                     ELSE 'unknown'
                        END;

-- Swap tables (keep old table as backup until verified)
RENAME TABLE
    readings TO readings_old,
    readings_new TO readings;

-- Create the new daily table with foreign keys and unique constraint
CREATE TABLE daily_new (
                           sensor_name_id INT NOT NULL,
                           sensor_type_id INT NOT NULL,
                           date DATE NOT NULL,
                           high FLOAT NOT NULL,
                           low FLOAT NOT NULL,
                           CONSTRAINT idx_date_sensor UNIQUE (date, sensor_name_id, sensor_type_id),
                           CONSTRAINT fk_daily_sensor_name
                               FOREIGN KEY (sensor_name_id) REFERENCES sensor_names(id)
                                   ON DELETE RESTRICT
                                   ON UPDATE CASCADE,
                           CONSTRAINT fk_daily_sensor_type
                               FOREIGN KEY (sensor_type_id) REFERENCES sensor_types(id)
                                   ON DELETE RESTRICT
                                   ON UPDATE CASCADE
) ENGINE=InnoDB;

-- Copy and map existing daily rows to sensor_name_id and sensor_type_id
INSERT INTO daily_new (sensor_name_id, sensor_type_id, date, high, low)
SELECT
    sn.id AS sensor_name_id,
    st.id AS sensor_type_id,
    d.date,
    d.high,
    d.low
FROM daily d
         INNER JOIN sensor_names sn
                    ON sn.name = CASE
                                     WHEN LOCATE('_', d.sensor) > 0 THEN LEFT(d.sensor, LOCATE('_', d.sensor) - 1)
                                     ELSE d.sensor
                        END
         INNER JOIN sensor_types st
                    ON st.name = CASE
                                     WHEN LOCATE('_', d.sensor) > 0 AND CHAR_LENGTH(SUBSTRING(d.sensor, LOCATE('_', d.sensor) + 1)) > 0
                                         THEN SUBSTRING(d.sensor, LOCATE('_', d.sensor) + 1)
                                     ELSE 'unknown'
                        END;

-- Swap tables (keep old table as backup until verified)
RENAME TABLE
    daily TO daily_old,
    daily_new TO daily;

COMMIT;
