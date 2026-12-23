import sbt.*
import sbt.Keys.*

object Dependencies:

  object V:

    val tapir           = "1.14.5"
    val circe           = "0.14.17"
    val catsEffect      = "3.7.1"
    val slick           = "3.6.1"
    val h2              = "2.6.260"
    val scalajs         = "2.8.1"
    val laminar         = "18.0.0-M5"
    val munitCatsEffect = "2.2.1"
    val sttpClient      = "3.11.1"
    val angusMail       = "2.0.5"
    val greenMail       = "2.1.18"

    // My own libraries, each built from source at this commit of its repository
    // (see `Sources`). Before a release, each must be the commit of a release.
    val laminarComponents = "604fb2566825877ad4a93d442351010b3e0d8308"
    val megalingual       = "113f321c855535b7c729d62081c2648e2267c31b"

  lazy val tapir = libraryDependencies ++= Seq(
    "com.softwaremill.sttp.tapir" %% "tapir-core"       % V.tapir,
    "com.softwaremill.sttp.tapir" %% "tapir-json-circe" % V.tapir,
  )

  lazy val tapirStub = libraryDependencies ++= Seq(
    "com.softwaremill.sttp.tapir" %% "tapir-sttp-stub-server" % V.tapir % Test,
    "com.softwaremill.sttp.client3" %% "cats" % V.sttpClient % Test,
  )

  lazy val circe = libraryDependencies ++= Seq(
    "io.circe" %% "circe-core"   % V.circe,
    "io.circe" %% "circe-parser" % V.circe,
  )

  lazy val catsEffect = libraryDependencies ++=
    Seq("org.typelevel" %% "cats-effect" % V.catsEffect)

  lazy val database = libraryDependencies ++= Seq(
    "com.typesafe.slick" %% "slick" % V.slick,
    "com.h2database"      % "h2"    % V.h2 % Test,
  )

  lazy val mail = libraryDependencies ++= Seq(
    "org.eclipse.angus" % "angus-mail" % V.angusMail,
    "com.icegreen"      % "greenmail"  % V.greenMail % Test,
  )

  lazy val scalajs = libraryDependencies ++=
    Seq("org.scala-js" %% "scalajs-dom" % V.scalajs)

  lazy val laminar = libraryDependencies ++=
    Seq("com.raquo" %% "laminar" % V.laminar)

  // My own libraries are built from source, at the commits given in `V`.

  lazy val laminarComponents: ProjectRef = Sources.project(
    "SgtSwagrid/laminar-components",
    V.laminarComponents,
    "laminar-components",
  )

  /** Megalingual's core, as built for JavaScript. */
  lazy val megalingual: ProjectRef = Sources.project(
    "SgtSwagrid/megalingual",
    V.megalingual,
    "megalingualJS",
  )

  lazy val munitCatsEffect = libraryDependencies ++=
    Seq("org.typelevel" %% "munit-cats-effect" % V.munitCatsEffect % Test)
