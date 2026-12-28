import IdeSettings.packagePrefix
import org.scalajs.jsenv.nodejs.NodeJSEnv
import org.scalajs.sbtplugin.ScalaJSPlugin
import sbtunidoc.ScalaUnidocPlugin

ThisBuild / description :=
  "User accounts, sessions, groups and permissions for full stack Scala websites."

ThisBuild / homepage := Some(uri("https://github.com/SgtSwagrid/hecate"))

// Stated, as the git remote is the host's when built there.
ThisBuild / scmInfo := Some(ScmInfo(
  uri("https://github.com/SgtSwagrid/hecate"),
  "scm:git:https://github.com/SgtSwagrid/hecate.git",
))

ThisBuild / organization         := "com.alecdorrington"
ThisBuild / organizationName     := "SgtSwagrid"
ThisBuild / organizationHomepage := Some(uri("https://github.com/SgtSwagrid"))

// Still in beta: anything may change between minor versions until 1.0.0.
ThisBuild / versionScheme := Some("early-semver")

ThisBuild / licenses :=
  List("MIT" -> uri("https://opensource.org/licenses/MIT"))

ThisBuild / developers := List(Developer(
  id = "SgtSwagrid",
  name = "Alec Dorrington",
  email = "alecdorrington@gmail.com",
  url = uri("https://github.com/SgtSwagrid"),
))

// Project ids carry the library's name, so as not to clash with a host's.

val scala3 = "3.9.0"

ThisBuild / scalaVersion := scala3

ThisBuild / scalacOptions ++= Seq(
  "-explain",
  "-explain-types",
  "-explain-cyclic",
)

val projectRoot = "com.alecdorrington.hecate"

// Whatever is compiled to JavaScript runs in the Node.js that sbt downloads
// itself (see `ManagedNode`), never in one on the `PATH`.
ThisBuild / jsEnv := Def.uncached {
  val node = ManagedNode.nodeExecutable.value.getAbsolutePath
  NodeJSEnv(NodeJSEnv.Config().withExecutable(node))
}

lazy val hecateCore = projectMatrix
  .in(file("core"))
  .settings(
    name          := "hecate-core",
    packagePrefix := projectRoot,

    // Pinned, as a matrix resolves sources against the working directory, not this build.
    sourceDirectory := (ThisBuild / baseDirectory).value / "core" / "src",
    Dependencies.circe,
    Dependencies.munitCatsEffect,
  )
  .jvmPlatform(scalaVersions = Seq(scala3))
  .jsPlatform(scalaVersions = Seq(scala3))

lazy val hecateTapir = projectMatrix
  .in(file("tapir"))
  .dependsOn(hecateCore)
  .settings(
    name          := "hecate-tapir",
    packagePrefix := s"$projectRoot.tapir",

    // Pinned to this build's own base, as for the core.
    sourceDirectory := (ThisBuild / baseDirectory).value / "tapir" / "src",
    Dependencies.tapir,
    Dependencies.circe,
    Dependencies.munitCatsEffect,
  )
  .jvmPlatform(scalaVersions = Seq(scala3))
  .jsPlatform(scalaVersions = Seq(scala3))

lazy val hecateServer = project
  .in(file("server"))
  .dependsOn(hecateCore.jvm(scala3))
  .settings(
    name          := "hecate-server",
    packagePrefix := s"$projectRoot.server",
    Dependencies.circe,
    Dependencies.catsEffect,
    Dependencies.database,
    Dependencies.munitCatsEffect,
  )

lazy val hecateServerTapir = project
  .in(file("server-tapir"))
  .dependsOn(
    hecateServer % "compile->compile;test->test",
    hecateTapir.jvm(scala3),
  )
  .settings(
    name          := "hecate-server-tapir",
    packagePrefix := s"$projectRoot.server.tapir",
    Dependencies.tapir,
    Dependencies.catsEffect,
    Dependencies.database,
    Dependencies.tapirStub,
    Dependencies.munitCatsEffect,
  )

lazy val hecateSmtp = project
  .in(file("smtp"))
  .dependsOn(hecateServer)
  .settings(
    name          := "hecate-smtp",
    packagePrefix := s"$projectRoot.smtp",
    Dependencies.catsEffect,
    Dependencies.mail,
    Dependencies.munitCatsEffect,
  )

lazy val hecateClient = project
  .in(file("client"))
  .dependsOn(hecateCore.js(scala3))
  .enablePlugins(ScalaJSPlugin)
  .settings(
    name          := "hecate-client",
    packagePrefix := s"$projectRoot.client",
    Dependencies.scalajs,
    Dependencies.laminar,
    Dependencies.circe,
    Dependencies.munitCatsEffect,
  )

// Views drawn with Laminar Components, apart from the headless client, so that a host drawing
// its own never needs them.
lazy val hecateLaminar = project
  .in(file("laminar"))
  .dependsOn(
    hecateClient,
    Dependencies.laminarComponents,
    Dependencies.megalingual,
  )
  .enablePlugins(ScalaJSPlugin)
  .settings(
    name          := "hecate-laminar",
    packagePrefix := s"$projectRoot.laminar",
    Dependencies.scalajs,
    Dependencies.laminar,
    Dependencies.munitCatsEffect,
  )

lazy val hecate = project
  .in(file("."))
  .enablePlugins(ScalaUnidocPlugin)
  .aggregate(
    (hecateCore.projectRefs ++ hecateTapir.projectRefs ++ Seq[ProjectReference](
      hecateServer,
      hecateServerTapir,
      hecateSmtp,
      hecateClient,
      hecateLaminar,
    )) *,
  )
  .settings(
    publish / skip := true,

    // The JVM side alone, as the JS side would document the shared sources twice.
    ScalaUnidoc / unidoc / unidocProjectFilter := inProjects(
      hecateCore.jvm(scala3),
      hecateTapir.jvm(scala3),
      hecateServer,
      hecateServerTapir,
      hecateSmtp,
    ),
    // sbt already names the project to Scaladoc, after its artifact, so that
    // name is replaced: an option given twice is warned of.
    ScalaUnidoc / unidoc / scalacOptions ~= { options =>
      val (before, after) = options.span(_ != "-project")
      before ++ Seq("-project", "Hecate") ++ after.drop(2)
    },
  )
