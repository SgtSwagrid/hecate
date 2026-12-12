package com.alecdorrington.hecate
package tapir

import com.alecdorrington.hecate.api.Protocol
import com.alecdorrington.hecate.model.{
  Grant, InviteLink, ResourceKind, Role, Subject,
}
import com.alecdorrington.hecate.tapir.Schemas.given
import sttp.tapir.*
import sttp.tapir.json.circe.*

/**
  * Endpoints for sharing a resource and its invite link, alike for every kind
  * of resource. Each needs the caller to share some action over it
  * ([[com.alecdorrington.hecate.model.Action.Share]]), and a change needs them
  * to share every action of the roles it grants or takes away. A resource the
  * caller may not see, or a subject they may not address, is reported as not
  * found; a grant may be withdrawn from anyone, such as someone who followed
  * the invite link.
  */
object SharingApi:

  /**
    * The sharing endpoints of one kind of resource.
    *
    * @param list
    *   Lists the grants over a resource.
    *
    * @param grant
    *   Replaces whatever role a subject holds over a resource.
    *
    * @param revoke
    *   Withdraws a subject's role over a resource.
    *
    * @param link
    *   Reads a resource's invite link, if any.
    *
    * @param setLink
    *   Makes a resource's invite link, or changes the role it grants.
    *
    * @param relink
    *   Gives a resource's invite link a new code, ending the old.
    *
    * @param unlink
    *   Turns off a resource's invite link.
    */
  final case class Endpoints
    (
      list: AuthApi.Secured[Long, List[Grant]],
      grant: AuthApi.Secured[(Long, Subject, Role), Unit],
      revoke: AuthApi.Secured[(Long, Subject), Unit],
      link: AuthApi.Secured[Long, Option[InviteLink]],
      setLink: AuthApi.Secured[(Long, Role), InviteLink],
      relink: AuthApi.Secured[Long, InviteLink],
      unlink: AuthApi.Secured[Long, Unit],
    )

  /**
    * The sharing endpoints of a kind of resource, beneath `/api/{kind}/{id}` by
    * the kind's name, or beneath `/api/groups/{id}` and `/api/accounts/{id}`
    * for groups and accounts ([[Protocol.sharingSegment]]).
    *
    * @param kind
    *   The kind of resource.
    *
    * @return
    *   The endpoints of that kind of resource.
    */
  def of(kind: ResourceKind[?]): Endpoints =
    of(kind, Protocol.sharingSegment(kind))

  /**
    * The sharing endpoints of a kind of resource, beneath `/api/{segment}/{id}`
    * by a path segment of the host's choosing (e.g. `documents`), which its
    * server and client are given too.
    *
    * @param kind
    *   The kind of resource.
    *
    * @param segment
    *   The path segment the kind's sharing is served beneath.
    *
    * @return
    *   The endpoints of that kind of resource.
    */
  def of(kind: ResourceKind[?], segment: String): Endpoints =
    val grants     = "api" / segment / path[Long]("id") / "grants"
    val inviteLink = "api" / segment / path[Long]("id") / "invite-link"
    Endpoints(
      AuthApi.secured.get.in(grants).out(jsonBody[List[Grant]]),
      AuthApi.secured.put.in(grants / SubjectPaths.path).in(jsonBody[Role]),
      AuthApi.secured.delete.in(grants / SubjectPaths.path),
      AuthApi.secured.get.in(inviteLink).out(jsonBody[Option[InviteLink]]),
      AuthApi
        .secured
        .put
        .in(inviteLink)
        .in(jsonBody[Role])
        .out(jsonBody[InviteLink]),
      AuthApi.secured.post.in(inviteLink).out(jsonBody[InviteLink]),
      AuthApi.secured.delete.in(inviteLink),
    )
