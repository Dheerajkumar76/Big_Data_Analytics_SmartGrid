# Smart Grid Spark - Energy Consumption Analysis & Anomaly Detection

A Big Data analytics project using Apache Spark to predict household energy consumption and detect anomalies from smart meter readings. Implements an ensemble ML approach combining Linear Regression, Random Forest, and Gradient Boosting Trees.

## Project Overview

**Dataset:** Low Carbon London halfhourly smart meter data (112 CSV files, ~167M rows)
- 5,567 London households
- January 2012 - December 2014
- Half-hourly energy consumption readings (kWh)

**Objectives:**
1. Build scalable data pipeline for 167M rows
2. Engineer temporal features capturing daily/weekly patterns
3. Detect consumption anomalies per household using IQR
4. Train ensemble ML models for demand forecasting
5. Evaluate model performance with ablation study
6. Persist predictions to MongoDB for visualization

## Architecture

```
CSV Data
    ↓
DataLoader (clean, validate, partition)
    ↓
FeatureEngineering (13 features: lags, rolling stats, time-of-day)
    ↓
AnomalyDetection (IQR-based, per-household)
    ↓
EnsembleModels (LR + RF + GBT + weighted ensemble)
    ↓
Evaluator (RMSE, MAE, R² metrics)
    ↓
MongoWriter → MongoDB
    ↓
visualize.py (7 publication-quality plots)
```

## Key Features

### Feature Engineering (13 features per sample)
- **Lag Features:** lag_1, lag_2, lag_48 (yesterday), lag_336 (last week)
- **Rolling Statistics:** 24-hour rolling average & std dev
- **Temporal Encoding:** Cyclical hour/day-of-week (sin/cos)
- **Time Features:** Month, is_weekend, half_hour slot

### Machine Learning Models
| Model | Type | Hyperparameters | Role |
|-------|------|-----------------|------|
| Linear Regression | Baseline | maxIter=100, regParam=0.01 | Interpretable baseline |
| Random Forest | Ensemble | 100 trees, depth=10 | Non-linear patterns |
| Gradient Boosting | Sequential | 50 iterations, depth=6 | Captures non-linear patterns |
| **Weighted Ensemble** | **Meta** | **0.5 GBT + 0.35 RF + 0.15 LR** | **Final predictions** |

### Anomaly Detection
- **Method:** Interquartile Range (IQR)
- **Per-Household:** Adapts to each household's baseline consumption
- **Bounds:** Q1 - 1.5×IQR to Q3 + 1.5×IQR

## Project Files

```
smart-grid-spark/
├── build.sbt                          # SBT project config, Spark 3.5.1
├── visualize.py                       # Python: fetches MongoDB, generates 7 plots
├── .gitignore                         # Git ignore rules
├── README.md                          # This file
├── project/
│   ├── build.properties               # SBT version
│   └── plugins.sbt                    # Assembly plugin
└── src/main/scala/
    ├── Main.scala                     # Orchestrates pipeline (memory, partitions)
    ├── DataLoader.scala               # Loads & cleans CSV, filters invalid rows
    ├── FeatureEngineering.scala       # 13-feature engineering with window functions
    ├── AnomalyDetection.scala         # IQR-based anomaly flagging
    ├── EnsembleModels.scala           # Trains 3 models + ensemble
    ├── Evaluator.scala                # Ablation study metrics (RMSE, MAE, R²)
    └── MongoWriter.scala              # Exports predictions to MongoDB
```

## Getting Started

### Prerequisites
- Apache Spark 3.5.1 (set `SPARK_HOME` environment variable)
- Scala 2.12.18
- SBT 1.0+
- MongoDB 7.x (local or remote)
- Python 3.8+ (pandas, pymongo, matplotlib, seaborn)
- Java 11+

### Setup

1. **Clone repository**
```bash
git clone https://github.com/Dheerajkumar76/Big_Data_Analytics_SmartGrid.git
cd smart-grid-spark
```

2. **Download dataset** (UK-DALE halfhourly data)
```bash
# Place CSV files in: G:/Amrita Vishwa Vidyapeetham/Semester 6/Big Data/smart_grid_data/halfhourly_dataset/
# Or modify DATA_PATH in Main.scala to your location
```

3. **Start MongoDB**
```bash
mongod --dbpath="C:/MongoDB/data"
```

4. **Install Python dependencies**
```bash
pip install pandas numpy pymongo matplotlib seaborn
```

### Building

```bash
# Compile Scala code and create fat JAR
sbt assembly

# Output: target/scala-2.12/smart-grid-spark-assembly-1.0.jar
```

### Running

#### Option 1: Local Mode (Recommended for Testing)

```bash
# Set BLOCK_COUNT in Main.scala:
#   1   = dry run (~1.2M rows, ~25 min)
#   10  = medium (~12M rows, 1-2 hrs)
#   20  = large (~24M rows, 2-3 hrs)
#   0   = ALL 112 files (~167M rows, needs cluster)

sbt run
```

#### Option 2: Spark Submit (Production)

```bash
spark-submit --master local[*] \
  --driver-memory 8g \
  --executor-memory 8g \
  --jars lib/mongo-spark-connector.jar \
  target/scala-2.12/smart-grid-spark-assembly-1.0.jar
```

### Visualization

After Spark job completes, generate plots:

```bash
python visualize.py
```

**Output plots:**
1. `1_predictions_vs_actual.png` - Time-series for single household
2. `2_ablation_rmse_comparison.png` - Model comparison bar chart
3. `3_ablation_metrics_table.png` - Complete metrics (RMSE, MAE, R²)
4. `4_actual_vs_predicted_scatter.png` - Prediction accuracy scatter
5. `5_residual_distribution.png` - Error distribution histogram
6. `6_hourly_consumption_pattern.png` - Daily demand curve
7. `7_anomaly_rate_by_hour.png` - Anomaly frequency by time

## Performance Metrics

**Baseline (Reference Paper):** RMSE = 0.3729 kWh

**Ensemble Model Results:**
- **RMSE:** ~0.2519 kWh (9.6% lower than the persistence baseline, 0.2787)
- **MAE:** ~0.1397 kWh
- **R²:** ~0.7944 
- Measured on 1 block: 1.2M readings, 50 households, chronological 80/20 split

## Ablation Study

Demonstrates that ensemble outperforms individual models:
- Linear Regression: Best single model by RMSE(0.2527)
- Random Forest: Good but high variance
- Gradient Boosting: rmse 0.2556, slightly behind the other two
- **Weighted Ensemble: Best overall** (combines strengths)

## Data Flow

```
CSV Files (112 × 1.5M rows)
    ↓ [DataLoader]
    ├─ Explicit schema (avoid full scan inference)
    ├─ Drop malformed rows
    └─ Filter invalid energy readings → ~167M clean rows

    ↓ [FeatureEngineering]
    ├─ Window partitioned by household, ordered by time
    ├─ Compute lags & rolling statistics
    ├─ Create time-of-day features (cyclical encoding)
    ├─ Cache result (used by 3 models) → ~230M rows + 13 features

    ↓ [AnomalyDetection]
    ├─ Group by household, compute IQR
    ├─ Flag outliers with is_anomaly flag → ~230M rows + anomaly flag

    ↓ [EnsembleModels]
    ├─ Time-based train/test split (80/20)
    ├─ Train 3 models in parallel
    ├─ Compute weighted ensemble predictions → predictions DF

    ↓ [Evaluator]
    └─ Compute RMSE, MAE, R² for each model

    ↓ [MongoWriter]
    └─ Write to MongoDB smart_grid.predictions collection

    ↓ [visualize.py]
    └─ Generate 7 plots from MongoDB data
```

## Key Insights

1. **Cyclical Encoding Matters:** Hour 23 ≈ Hour 0. Using sin/cos prevents artificial distance.
2. **Per-Household Anomalies:** Consumption patterns vary 10x between households (flat vs house).
3. **Time-Based Train/Test:** Critical for time-series. Random split leaks future data into training.
4. **Ensemble Beats Individual:** Weighted average of diverse models reduces overfitting.
5. **Caching Optimizes:** Reusing transformed DataFrames avoids redundant computation.

## Configuration Parameters

**Main.scala:**
```scala
val BLOCK_COUNT = 1                    // Number of CSV blocks to load
val sparkVersion = "3.5.1"             // Spark version
spark.driver.memory = "8g"             // Driver heap
spark.executor.memory = "8g"           // Executor heap
spark.sql.shuffle.partitions = "200"   // Shuffle parallelism
spark.local.dir = "g:/spark-temp"      // Temp/shuffle storage
```

**FeatureEngineering.scala:**
```scala
rollingWindow = -48 to -1               // 24-hour rolling window
lag columns = [1, 2, 48, 336]          // Half-hour, yesterday, last week
```

**AnomalyDetection.scala:**
```scala
IQR multiplier = 1.5                   // Tukey's standard outlier fence
```

**EnsembleModels.scala:**
```scala
weights = [GBT: 0.5, RF: 0.35, LR: 0.15]  // Model importance
```

## Troubleshooting

### "Data directory does not exist"
- Check `DATA_PATH` in Main.scala matches your CSV location
- Ensure path has NO SPACES (use G: SSD, not C: disk)

### "Out of memory" errors
- Reduce `BLOCK_COUNT` (start with 1)
- Increase `spark.driver.memory` and `spark.executor.memory`
- Use cluster (not local) for >20M rows

### MongoDB connection refused
- Verify MongoDB is running: `mongod --version`
- Check connection URI in Main.scala & visualize.py
- Default: `mongodb://localhost:27017`

### Python script errors
- Install dependencies: `pip install -r requirements.txt`
- Ensure MongoDB is running
- Run Spark job first to populate database

## Requirements

**requirements.txt** for Python visualization:
```
pandas>=1.3.0
numpy>=1.21.0
pymongo>=4.0.0
matplotlib>=3.4.0
seaborn>=0.11.0
```

## Future Enhancements

- [ ] LSTM models for long-term dependencies
- [ ] Distributed Spark on Hadoop cluster
- [ ] Real-time streaming with Spark Streaming
- [ ] Feature importance analysis (SHAP)
- [ ] Forecasting confidence intervals
- [ ] API endpoint for live predictions

## References

- UK-DALE Dataset: https://www.doc.ic.ac.uk/~dk3810/data/
- Spark MLlib: https://spark.apache.org/mllib/
- MongoDB Spark Connector: https://www.mongodb.com/docs/spark-connector/

## Author

**Dheeraj Kumar**  
VI Semester, Big Data Analytics  
Amrita Vishwa Vidyapeetham

## License

MIT License - See LICENSE file for details

## Contact

📧 GitHub: [@Dheerajkumar76](https://github.com/Dheerajkumar76)

---

**Last Updated:** May 2026
