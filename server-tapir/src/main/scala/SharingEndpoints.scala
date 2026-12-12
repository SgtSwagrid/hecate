package com.alecdorrington.hecate
package server
package tapir

import cats.effect.IO
import com.alecdorrington.hecate.model.ResourceKind
import com.alecdorrington.hecate.tapir.SharingApi
import sttp.tapir.server.ServerEndpoint

/**
  * A server of the endpoints in [[SharingApi]] for one kind of resource
  * ([[SharingApi.of]]), backed by a [[SharingService]].
  *
  * @param sharing
  *   The service that answers the requests.
  *
  * @param kind
  *   The kind of resource.
  *
  * @param auth
  *   The endpoints that resolve sessions to callers and word refusals.
  *
  * @param segment
  *   The path segment the kind's sharing is served beneath, if not the one
  *   [[com.alecdorrington.hecate.api.Protocol.sharingSegment]] names.
  */
final class SharingEndpoints
  (
    sharing: SharingService,
    kind: ResourceKind[?],
    auth: AuthEndpoints,
    segment: Option[String] = None,
  ):

  private val endpoints =
    segment.fold(SharingApi.of(kind))(SharingApi.of(kind, _))

  /** The server endpoint for [[SharingApi.Endpoints.list]]. */
  lazy val list: ServerEndpoint[Any, IO] =
    auth.served(endpoints.list)(user => id => sharing.list(user, kind(id)))

  /** The server endpoint for [[SharingApi.Endpoints.grant]]. */
  lazy val grant: ServerEndpoint[Any, IO] = auth.served(endpoints.grant)(user =>
    (id, subject, level) => sharing.grant(user, kind(id), subject, level),
  )

  /** The server endpoint for [[SharingApi.Endpoints.revoke]]. */
  lazy val revoke: ServerEndpoint[Any, IO] = auth.served(endpoints.revoke)(
    user => (id, subject) => sharing.revoke(user, kind(id), subject),
  )

  /** The server endpoint for [[SharingApi.Endpoints.link]]. */
  lazy val link: ServerEndpoint[Any, IO] =
    auth.served(endpoints.link)(user => id => sharing.link(user, kind(id)))

  /** The server endpoint for [[SharingApi.Endpoints.setLink]]. */
  lazy val setLink: ServerEndpoint[Any, IO] = auth.served(endpoints.setLink)(
    user => (id, level) => sharing.setLink(user, kind(id), level),
  )

  /** The server endpoint for [[SharingApi.Endpoints.relink]]. */
  lazy val relink: ServerEndpoint[Any, IO] =
    auth.served(endpoints.relink)(user => id => sharing.relink(user, kind(id)))

  /** The server endpoint for [[SharingApi.Endpoints.unlink]]. */
  lazy val unlink: ServerEndpoint[Any, IO] =
    auth.served(endpoints.unlink)(user => id => sharing.unlink(user, kind(id)))

  /**
    * The endpoints of the resource's grants alone, for a kind whose invite
    * links are served otherwise, as a group's are by [[GroupEndpoints]].
    */
  lazy val grants: List[ServerEndpoint[Any, IO]] = List(list, grant, revoke)

  /** The endpoints to serve. */
  lazy val api: List[ServerEndpoint[Any, IO]] = List(
    list,
    grant,
    revoke,
    link,
    setLink,
    relink,
    unlink,
  )
