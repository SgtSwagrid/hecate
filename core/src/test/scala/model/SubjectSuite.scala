package com.alecdorrington.hecate
package model

import io.circe.parser.decode
import io.circe.syntax.*
import munit.FunSuite

class SubjectSuite extends FunSuite:

  test("a subject is sent as its spelled kind, and read back as any case"):
    List[(Subject, String)](
      Subject.User(7)  -> "user",
      Subject.Group(7) -> "group",
      Subject.System   -> "system",
    ).foreach: (subject, kind) =>
      assertEquals(
        subject.asJson.hcursor.downField("kind").as[String],
        Right(kind),
      )
      assertEquals(
        subject.asJson.as[Subject],
        Right(subject),
      )

  test("every kind is restored from what it is stored as, and nothing else"):
    List(
      Subject.User(5),
      Subject.Group(5),
      Subject.System,
    ).foreach(subject =>
      assertEquals(
        Subject.of(subject.kind, subject.id),
        Some(subject),
      ),
    )
    // The system is one subject, never another identifier.
    assertEquals(Subject.System.id, 0L)
    assertEquals(Subject.of("system", 1), None)
    // A kind this version does not know is refused rather than guessed at.
    assertEquals(Subject.of("robot", 1), None)
    assert(
      decode[Subject]("""{"kind":"robot","id":1}""").isLeft,
      "an unknown kind decoded to something",
    )

  test("a user is managed through their account, a group through itself"):
    assertEquals(
      Subject.User(4).resource,
      Some(Resource.user(4)),
    )
    assertEquals(
      Subject.Group(4).resource,
      Some(Resource.group(4)),
    )
    // Nobody manages the system.
    assertEquals(Subject.System.resource, None)
