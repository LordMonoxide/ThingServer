package weather;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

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
  private final PreparedStatement addSensorName;
  private final PreparedStatement addSensorType;
  private final PreparedStatement getSensorNames;
  private final PreparedStatement getSensorTypes;
  private final PreparedStatement addReading;
  private final PreparedStatement fetchDaily;
  private final PreparedStatement addDaily;
  private final PreparedStatement updateDaily;

  private final Map<String, Integer> sensorNames = new HashMap<>();
  private final Map<String, Integer> sensorTypes = new HashMap<>();

  public Database(final String host, final int port, final String user, final String pass, final String db) throws SQLException {
    this.connection = DriverManager.getConnection("jdbc:mariadb://" + host + ':' + port + '/' + db, user, pass);

    this.addSensorName = this.connection.prepareStatement("""
      INSERT INTO sensor_names (name, display)
      VALUES (?, ?)
    """, Statement.RETURN_GENERATED_KEYS);

    this.addSensorType = this.connection.prepareStatement("""
      INSERT INTO sensor_types (name, display)
      VALUES (?, ?)
    """, Statement.RETURN_GENERATED_KEYS);

    this.getSensorNames = this.connection.prepareStatement("""
      SELECT * FROM sensor_names;
    """);

    this.getSensorTypes = this.connection.prepareStatement("""
      SELECT * FROM sensor_types;
    """);

    this.addReading = this.connection.prepareStatement("""
      INSERT INTO readings (sensor_name_id, sensor_type_id, reading)
      VALUES (?, ?, ?)
    """);

    this.fetchDaily = this.connection.prepareStatement("""
      SELECT * FROM daily
      WHERE sensor_name_id = ? AND sensor_type_id = ? AND date = ?
    """);

    this.addDaily = this.connection.prepareStatement("""
      INSERT INTO daily (sensor_name_id, sensor_type_id, date, high, low)
      VALUES (?, ?, ?, ?, ?)
    """);

    this.updateDaily = this.connection.prepareStatement("""
      UPDATE daily
      SET high = ?, low = ?
      WHERE sensor_name_id = ? AND sensor_type_id = ? AND date = ?
    """);

    this.loadSensors();
  }

  private void loadSensors() throws SQLException {
    try(final ResultSet resultSet = this.getSensorNames.executeQuery()) {
      while(resultSet.next()) {
        this.sensorNames.put(resultSet.getString("name"), resultSet.getInt("id"));
      }
    }

    try(final ResultSet resultSet = this.getSensorTypes.executeQuery()) {
      while(resultSet.next()) {
        this.sensorTypes.put(resultSet.getString("name"), resultSet.getInt("id"));
      }
    }
  }

  private SensorId getSensorId(final String sensorAggregateName) throws SQLException {
    final String[] parts = sensorAggregateName.split(":");
    final String sensorName = parts[0];
    final String sensorType = parts[1];

    if(!this.sensorNames.containsKey(sensorName)) {
      this.addSensorName.setString(1, sensorName);
      this.addSensorName.setString(2, sensorName);

      final int rowsAffected = this.addSensorName.executeUpdate();
      if(rowsAffected == 0) {
        throw new SQLException("Inserting row failed, no rows affected");
      }

      try(final ResultSet keys = this.addSensorName.getGeneratedKeys()) {
        if(!keys.next()) {
          throw new SQLException("Inserting row failed, no ID obtained");
        }

        this.sensorNames.put(sensorName, keys.getInt(1));
      }
    }

    if(!this.sensorTypes.containsKey(sensorType)) {
      this.addSensorType.setString(1, sensorType);
      this.addSensorType.setString(2, sensorType);

      final int rowsAffected = this.addSensorType.executeUpdate();
      if(rowsAffected == 0) {
        throw new SQLException("Inserting row failed, no rows affected");
      }

      try(final ResultSet keys = this.addSensorType.getGeneratedKeys()) {
        if(!keys.next()) {
          throw new SQLException("Inserting row failed, no ID obtained");
        }

        this.sensorTypes.put(sensorType, keys.getInt(1));
      }
    }

    return new SensorId(this.sensorNames.get(sensorName), this.sensorTypes.get(sensorType));
  }

  public int addReading(final String sensorName, final float reading) throws SQLException {
    final SensorId sensorId = this.getSensorId(sensorName);

    this.addReading.setInt(1, sensorId.name());
    this.addReading.setInt(2, sensorId.type());
    this.addReading.setFloat(3, reading);

    this.updateDaily(sensorId, reading);

    return this.addReading.executeUpdate();
  }

  private void updateDaily(final SensorId sensorId, final float reading) throws SQLException {
    this.fetchDaily.setInt(1, sensorId.name());
    this.fetchDaily.setInt(2, sensorId.type());
    this.fetchDaily.setDate(3, Date.valueOf(LocalDate.now()));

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
          this.updateDaily.setInt(3, sensorId.name());
          this.updateDaily.setInt(4, sensorId.type());
          this.updateDaily.setDate(5, Date.valueOf(LocalDate.now()));

          if(this.updateDaily.executeUpdate() == 0) {
            LOGGER.warn("Failed to update daily cache");
          }
        }
      } else {
        this.addDaily.setInt(1, sensorId.name());
        this.addDaily.setInt(2, sensorId.type());
        this.addDaily.setDate(3, Date.valueOf(LocalDate.now()));
        this.addDaily.setFloat(4, reading);
        this.addDaily.setFloat(5, reading);

        if(this.addDaily.executeUpdate() == 0) {
          LOGGER.warn("Failed to add daily cache");
        }
      }
    }
  }
}
