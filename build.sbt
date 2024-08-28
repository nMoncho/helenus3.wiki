lazy val dependencies = new {
  object Version {
    val helenus = "0.13.0"

    val scala = "3.4.2"

    val cassandraUnit = "4.3.1.0"
    val ossJavaDriver = "4.18.1"

    val alpakka = "4.0.0" // 5.x changed to business license

    val flink = "1.18.0"

    val pekkoConnector = "1.0.1"
  }

  val helenus     = "net.nmoncho" %% "helenus-core" % Version.helenus
  val helenusAkka = "net.nmoncho" %% "helenus-akka" % Version.helenus
  val helenusPekko = "net.nmoncho" %% "helenus-pekko" % Version.helenus excludeAll(ExclusionRule("com.typesafe", "ssl-config-core_3"))
  val helenusFlink = "net.nmoncho" %% "helenus-flink" % Version.helenus

  // 'core' dependencies
  val cassandraUnit = "org.cassandraunit" % "cassandra-unit"   % Version.cassandraUnit
  val ossJavaDriver = "org.apache.cassandra"  % "java-driver-core" % Version.ossJavaDriver

  // 'akka' dependencies
  val alpakka     = "com.lightbend.akka" %% "akka-stream-alpakka-cassandra" % Version.alpakka

  // 'flink' dependencies
  val flinkCore          = "org.apache.flink" % "flink-core"           % Version.flink
  val flinkStreamingJava = "org.apache.flink" % "flink-streaming-java" % Version.flink
  val flinkConnectorBase = "org.apache.flink" % "flink-connector-base" % Version.flink
  val flinkTestUtils     = "org.apache.flink" % "flink-test-utils"     % Version.flink

  // 'pekko' dependencies
  val pekkoConnector = "org.apache.pekko" %% "pekko-connectors-cassandra" % Version.pekkoConnector excludeAll(ExclusionRule("com.typesafe", "ssl-config-core_3"))
}

lazy val basicSettings = Seq(
  organization := "net.nmoncho",
  description := "Helenus is collection of Scala utilities for Apache Cassandra",
  scalaVersion := dependencies.Version.scala,
  startYear := Some(2021),
  homepage := Some(url("https://github.com/nMoncho/helenus")),
  licenses := Seq("MIT License" -> new URL("http://opensource.org/licenses/MIT")),
  headerLicense := Some(HeaderLicense.MIT("2021", "the original author or authors")),
  developers := List(
    Developer(
      "nMoncho",
      "Gustavo De Micheli",
      "gustavo.demicheli@gmail.com",
      url("https://github.com/nMoncho")
    )
  ),
  scalacOptions := Opts.compile.encoding("UTF-8") :+
    Opts.compile.deprecation :+
    Opts.compile.unchecked :+
    "-feature" :+
    "-Xlog-implicits",
  publish / skip := true
)

lazy val root = project
  .in(file("."))
  .settings(basicSettings)
  .aggregate(wiki)

lazy val wiki = project
  .in(file("helenus-wiki"))
  .enablePlugins(MdocPlugin)
  .settings(basicSettings)
  .settings(
    mdocVariables := Map(
      "VERSION" -> dependencies.Version.helenus
    ),
    mdocIn := file("wiki"),
    mdocOut := file("."),
    libraryDependencies ++= Seq(
      dependencies.ossJavaDriver,
      dependencies.cassandraUnit,
      dependencies.alpakka.cross(CrossVersion.for3Use2_13),
      dependencies.pekkoConnector,
      dependencies.helenus,
      dependencies.helenusAkka,
      dependencies.helenusPekko,
      // dependencies.helenusFlink,
      // dependencies.flinkCore,
      // dependencies.flinkStreamingJava,
      // dependencies.flinkConnectorBase,
      // dependencies.flinkTestUtils
    )
  )

addCommandAlias(
  "styleFix",
  "; scalafmtSbt; scalafmtAll; headerCreateAll"
)
