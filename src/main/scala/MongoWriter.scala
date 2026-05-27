import org.apache.spark.sql._
import org.apache.spark.sql.functions._

object MongoWriter {

  def write(predictions: DataFrame, mongoUri: String): Unit = {

    // Select and rename columns for clean MongoDB documents
    val outputDF = predictions.select(
      col("LCLid").alias("household_id"),
      col("timestamp"),
      col("energy_kwh").alias("actual_kwh"),
      col("prediction").alias("predicted_kwh"),
      col("pred_lr").alias("lr_prediction"),
      col("pred_rf").alias("rf_prediction"),
      col("pred_gbt").alias("gbt_prediction"),
      col("is_anomaly"),
      col("hour"),
      col("dow").alias("day_of_week"),
      col("is_weekend"),
      // Compute error for each prediction — useful for downstream analysis
      abs(col("energy_kwh") - col("prediction")).alias("absolute_error")
    )

    // Write to MongoDB — one line with the Spark connector
    // This creates the collection automatically if it doesn't exist
    outputDF.write
      .format("mongodb")
      .option("spark.mongodb.connection.uri", mongoUri)
      .option("database", "smart_grid")
      .option("collection", "predictions")
      .mode("overwrite")
      .save()

    println(
      s"Written ${outputDF.count()} records to MongoDB smart_grid.predictions"
    )
  }
}
