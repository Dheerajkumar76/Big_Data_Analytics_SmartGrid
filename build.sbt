name := "smart-grid-spark"
version := "1.0"
scalaVersion := "2.12.18"

// Spark 3.5.1 — must match your installed Spark version exactly
val sparkVersion = "3.5.1"

libraryDependencies ++= Seq(
  // Core Spark — "provided" means Spark is already on your machine,
  // SBT won't bundle it into your jar (avoids 300MB jar files)
  "org.apache.spark" %% "spark-core" % sparkVersion % "provided",
  "org.apache.spark" %% "spark-sql" % sparkVersion % "provided",
  "org.apache.spark" %% "spark-mllib" % sparkVersion % "provided",

  // MongoDB Spark Connector 10.4.0 — certified for Spark 3.x + MongoDB 7.x
  // This gives you df.write.format("mongodb") in one line
  "org.mongodb.spark" %% "mongo-spark-connector" % "10.4.0"
)

// Fat jar assembly — needed to bundle MongoDB connector when submitting to Spark
assembly / assemblyMergeStrategy := {
  // Keep META-INF/services — the MongoDB connector registers itself via ServiceLoader
  case PathList("META-INF", "services", _*) => MergeStrategy.concat
  case PathList("META-INF", _*)             => MergeStrategy.discard
  case _                                    => MergeStrategy.first
}

// Include "provided" Spark jars when using `sbt run`
Compile / run := Defaults.runTask(
  Compile / fullClasspath,
  Compile / run / mainClass,
  Compile / run / runner
).evaluated

// Run Spark in its own JVM with enough memory
Compile / run / fork := true
Compile / run / javaOptions ++= Seq("-Xmx4g") ++ Seq(
  "java.lang", "java.lang.invoke", "java.lang.reflect", "java.io",
  "java.net", "java.nio", "java.util", "java.util.concurrent",
  "java.util.concurrent.atomic", "sun.nio.ch", "sun.nio.cs",
  "sun.security.action", "sun.util.calendar"
).map(p => s"--add-opens=java.base/$p=ALL-UNNAMED")