package weather;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public class Database {
  private static final Logger LOGGER = LogManager.getFormatterLogger(Database.class);

  private final Connection connection;
  private final PreparedStatement addReading;
  private final PreparedStatement fetchDaily;
  private final PreparedStatement addDaily;
  private final PreparedStatement updateDaily;

  public Database(final String host, final int port, final String user, final String pass, final String db) throws SQLException {
    this.connection = DriverManager.getConnection("jdbc:mariadb://" + host + ':' + port + '/' + db, user, pass);

    this.addReading = this.connection.prepareStatement("""
      INSERT INTO readings (sensor, reading)
      VALUES (?, ?)
    """);

    this.fetchDaily = this.connection.prepareStatement("""
      SELECT * FROM daily
      WHERE sensor = ? AND date = ?
    """);

    this.addDaily = this.connection.prepareStatement("""
      INSERT INTO daily (date, sensor, high, low)
      VALUES (?, ?, ?, ?)
    """);

    this.updateDaily = this.connection.prepareStatement("""
      UPDATE daily
      SET high = ?, low = ?
      WHERE sensor = ? AND date = ?
    """);
  }

  public int addReading(final Sensor sensor, final float reading) throws SQLException {
    this.addReading.setString(1, sensor.toString());
    this.addReading.setFloat(2, reading);

    this.updateDaily(sensor, reading);

    return this.addReading.executeUpdate();
  }

  private void updateDaily(final Sensor sensor, final float reading) throws SQLException {
    this.fetchDaily.setString(1, sensor.name());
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
          this.updateDaily.setString(3, sensor.name());
          this.updateDaily.setDate(4, Date.valueOf(LocalDate.now()));

          if(this.updateDaily.executeUpdate() == 0) {
            LOGGER.warn("Failed to update daily cache");
          }
        }
      } else {
        this.addDaily.setDate(1, Date.valueOf(LocalDate.now()));
        this.addDaily.setString(2, sensor.name());
        this.addDaily.setFloat(3, reading);
        this.addDaily.setFloat(4, reading);

        if(this.addDaily.executeUpdate() == 0) {
          LOGGER.warn("Failed to add daily cache");
        }
      }
    }
  }
}
