package weather;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.common.returnsreceiver.qual.This;

import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class Database {
  private static final Logger LOGGER = LogManager.getFormatterLogger(Database.class);

  private final Connection connection;
  private final PreparedStatement addSensor;
  private final PreparedStatement getSensors;
  private final PreparedStatement addReading;
  private final PreparedStatement fetchDaily;
  private final PreparedStatement addDaily;
  private final PreparedStatement updateDaily;

  private final Map<String, Integer> sensors = new HashMap<>();

  public Database(final String host, final int port, final String user, final String pass, final String db) throws SQLException {
    this.connection = DriverManager.getConnection("jdbc:mariadb://" + host + ':' + port + '/' + db, user, pass);

    this.addSensor = this.connection.prepareStatement("""
      INSERT INTO sensor_names (name, display)
      VALUES (?, ?)
    """, Statement.RETURN_GENERATED_KEYS);

    this.getSensors = this.connection.prepareStatement("""
      SELECT * FROM sensor_names;
    """);

    this.addReading = this.connection.prepareStatement("""
      INSERT INTO readings (sensor_id, reading)
      VALUES (?, ?)
    """);

    this.fetchDaily = this.connection.prepareStatement("""
      SELECT * FROM daily
      WHERE sensor_id = ? AND date = ?
    """);

    this.addDaily = this.connection.prepareStatement("""
      INSERT INTO daily (sensor_id, date, high, low)
      VALUES (?, ?, ?, ?)
    """);

    this.updateDaily = this.connection.prepareStatement("""
      UPDATE daily
      SET high = ?, low = ?
      WHERE sensor_id = ? AND date = ?
    """);

    this.loadSensors();
  }

  private void loadSensors() throws SQLException {
    try(final ResultSet resultSet = this.getSensors.executeQuery()) {
      while(resultSet.next()) {
        this.sensors.put(resultSet.getString("name"), resultSet.getInt("id"));
      }
    }
  }

  private int getSensorId(final String sensorName) throws SQLException {
    if(!this.sensors.containsKey(sensorName)) {
      this.addSensor.setString(1, sensorName);
      this.addSensor.setString(2, sensorName);

      final int rowsAffected = this.addSensor.executeUpdate();
      if(rowsAffected == 0) {
        throw new SQLException("Inserting row failed, no rows affected.");
      }

      try(final ResultSet keys = this.addSensor.getGeneratedKeys()) {
        if(!keys.next()) {
          throw new SQLException("Inserting row failed, no ID obtained.");
        }

        this.sensors.put(sensorName, keys.getInt(1));
      }
    }

    return this.sensors.get(sensorName);
  }

  public int addReading(final String sensorName, final float reading) throws SQLException {
    final int sensorId = this.getSensorId(sensorName);

    this.addReading.setInt(1, sensorId);
    this.addReading.setFloat(2, reading);

    this.updateDaily(sensorId, reading);

    return this.addReading.executeUpdate();
  }

  private void updateDaily(final int sensorId, final float reading) throws SQLException {
    this.fetchDaily.setInt(1, sensorId);
    this.fetchDaily.setDate(2, Date.valueOf(LocalDate.now()));

    try(final ResultSet results = this.fetchDaily.executeQuery()) {
      final boolean exists = results.first();

      if(exists) {
        float high = results.getFloat("high");
        float low = results.getFloat("low");

        boolean update = false;

        if(high < reading) {
          high = reading;
          update = true;
        }

        if(low > reading) {
          low = reading;
          update = true;
        }

        if(update) {
          this.updateDaily.setFloat(1, high);
          this.updateDaily.setFloat(2, low);
          this.updateDaily.setInt(3, sensorId);
          this.updateDaily.setDate(4, Date.valueOf(LocalDate.now()));

          if(this.updateDaily.executeUpdate() == 0) {
            LOGGER.warn("Failed to update daily cache");
          }
        }
      } else {
        this.addDaily.setInt(1, sensorId);
        this.addDaily.setDate(2, Date.valueOf(LocalDate.now()));
        this.addDaily.setFloat(3, reading);
        this.addDaily.setFloat(4, reading);

        if(this.addDaily.executeUpdate() == 0) {
          LOGGER.warn("Failed to add daily cache");
        }
      }
    }
  }
}
