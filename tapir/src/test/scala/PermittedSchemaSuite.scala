package com.alecdorrington.hecate
package tapir

import com.alecdorrington.hecate.api.Protocol
import com.alecdorrington.hecate.model.{
  Action, Gated, Grant, Permitted, Resource, ResourceKind, Role, Subject,
}
import com.alecdorrington.hecate.tapir.Schemas.given
import munit.FunSuite
import sttp.tapir.{Schema, SchemaType}

/** What may be done to a memo, the actions of a host's own kind. */
enum MemoAction extends Action.Named[MemoAction] derives Action.Names:
  case Read, File

/**
  * Tests that the schemas of the generic types of the model serve a host's own
  * endpoints, describing the shapes their codecs send.
  */
class PermittedSchemaSuite extends FunSuite:

  private val memos =
    ResourceKind.of("memo")(Role.Owner.owning(MemoAction.values*))

  /** The names of the fields a schema describes. */
  private def fields(schema: Schema[?]): List[String] = schema.schemaType match
    case product: SchemaType.SProduct[?] => product.fields.map(_.name.name)
    case _                               => Nil

  test("a permitted value, a subject and a gated part name their fields"):
    assertEquals(
      fields(summon[Schema[Permitted[Grant, Action.Standard]]]),
      List("value", "actions"),
    )
    assertEquals(
      fields(summon[Schema[Subject]]),
      List("kind", "id"),
    )
    assertEquals(
      fields(summon[Schema[Gated[String]]]),
      List("state", "value"),
    )

  test("a resource and an action are described alike for every kind"):
    assertEquals(
      fields(summon[Schema[Resource[?]]]),
      List("kind", "id"),
    )
    assertEquals(
      fields(summon[Schema[Resource[MemoAction]]]),
      List("kind", "id"),
    )
    assertEquals(
      fields(summon[Schema[Permitted[Resource[MemoAction], MemoAction]]]),
      List("value", "actions"),
    )
    assertEquals(
      summon[Schema[Action[MemoAction]]].schemaType,
      SchemaType.SString[Action[MemoAction]](),
    )

  test("a kind is shared beneath its name, or a group's or account's paths"):
    def paths(kind: ResourceKind[?]): List[String] =
      val api = SharingApi.of(kind)
      List(
        api.list.showPathTemplate(),
        api.relink.showPathTemplate(),
      )
    assertEquals(
      paths(memos),
      List(
        "/api/memo/{id}/grants",
        "/api/memo/{id}/invite-link",
      ),
    )
    assertEquals(
      paths(ResourceKind.Group).head,
      "/api/groups/{id}/grants",
    )
    assertEquals(
      paths(ResourceKind.User).head,
      "/api/accounts/{id}/grants",
    )
    assertEquals(Protocol.sharingSegment(memos), "memo")
    assertEquals(
      SharingApi.of(memos, "memos").list.showPathTemplate(),
      "/api/memos/{id}/grants",
    )
