package com.alecdorrington.hecate
package client

import com.alecdorrington.hecate.api.Protocol
import com.alecdorrington.hecate.model.{
  Grant, InviteLink, ResourceKind, Role, Subject,
}
import com.raquo.laminar.api.L.*
import io.circe.{Decoder, Json}
import scala.concurrent.ExecutionContext.Implicits.global

/**
  * A browser-side view of who holds one resource and its invite link, driving
  * the endpoints of `SharingApi` for its owner. Nothing here subscribes on its
  * own, so the view that binds it starts and stops every request.
  *
  * @param auth
  *   The sign-in state, rechecked on a refusal.
  *
  * @param kind
  *   The kind of the resource, whose endpoints are beneath
  *   `/api/{segment}/{id}` ([[Protocol.sharingSegment]]).
  *
  * @param id
  *   The identifier of the resource.
  *
  * @param reloads
  *   The stream emitting whenever the resource may have changed elsewhere.
  *
  * @param linked
  *   Whether the resource has an invite link among these endpoints. A group's
  *   is kept with the group instead.
  *
  * @param segment
  *   The path segment the kind's sharing is served beneath, if not the one
  *   [[Protocol.sharingSegment]] names.
  */
final class SharingState
  (
    auth: AuthState,
    kind: ResourceKind[?],
    id: Long,
    reloads: EventStream[Unit] = EventStream.empty,
    linked: Boolean = true,
    segment: Option[String] = None,
  ):

  private val beneath = segment.getOrElse(Protocol.sharingSegment(kind))

  private val regrants = new EventBus[Unit]

  private val relinks = new EventBus[Unit]

  private val failures = new EventBus[Option[String]]

  /** The grants over the resource, read again after each change. */
  val grants: Signal[List[Grant]] = read[List[Grant]](base, regrants.events)
    .startWith(List.empty)

  /** The subjects holding any role, for a checklist of recipients. */
  val holders: Signal[Set[Subject]] = grants.map(_.map(_.subject).toSet)

  /** The resource's invite link, if any, read again after each change. */
  val link: Signal[Option[InviteLink]] =
    if linked then
      read[Option[InviteLink]](linkBase, relinks.events).startWith(None)
    else Val(None)

  /** Why the last change was refused, if it was. */
  val error: Signal[Option[String]] = failures.events.startWith(None)

  /**
    * The role one subject holds, if any.
    *
    * @param subject
    *   The user or group.
    *
    * @return
    *   A signal of the role they hold.
    */
  def roleOf(subject: Subject): Signal[Option[Role]] =
    grants.map(_.find(_.subject == subject).map(_.role))

  /**
    * Grants a subject exactly the given role, or withdraws theirs, with any
    * refusal reported through [[error]].
    *
    * @param subject
    *   The user or group.
    *
    * @param role
    *   The role they are to hold, or `None` for none.
    *
    * @return
    *   A stream making the change when followed, emitting once it is done.
    */
  def share(subject: Subject, role: Option[Role]): EventStream[Unit] =
    val url     = s"$base/${ subject.kind }/${ subject.id }"
    val request = role match
      case Some(granted) => Fetch.put(url, body = granted)
      case None          => Fetch.delete(url)
    changing[Unit](request, regrants)

  /**
    * Changes the invite link, with any refusal reported through [[error]].
    *
    * @param change
    *   The change to make.
    *
    * @return
    *   A stream making the change when followed, emitting once it is done.
    */
  def relink(change: SharingState.LinkChange): EventStream[Unit] =
    val request = change match
      case SharingState.LinkChange.Grant(role) =>
        Fetch.put(linkBase, body = role)
      case SharingState.LinkChange.Renew => Fetch.post(linkBase)
      case SharingState.LinkChange.Off   => Fetch.delete(linkBase)
    changing[Json](request, relinks)

  /**
    * Reads an endpoint at first and on each reread or reload, silent if
    * refused.
    */
  private def read[X : Decoder]
    (url: String, again: EventStream[Unit])
    : EventStream[X] = EventStream
    .merge(
      EventStream.fromValue(()),
      again,
      reloads,
    )
    .flatMapSwitch(_ =>
      auth.explained[X](Fetch.get(url)).collect { case Right(value) => value },
    )

  /** Makes a change, reports any refusal, and has what it changed reread. */
  private def changing[X : Decoder]
    (
      request: EventStream[Response],
      reread: EventBus[Unit],
    )
    : EventStream[Unit] = auth
    .explained[X](request)
    .map: outcome =>
      failures.emit(outcome.left.toOption)
      reread.emit(())

  private def base: String = s"/api/$beneath/$id/grants"

  private def linkBase: String = s"/api/$beneath/$id/invite-link"

object SharingState:

  /** A change to a resource's invite link. */
  enum LinkChange:

    /**
      * Makes a link granting the given role, or makes the link grant it.
      *
      * @param role
      *   The role the link is to grant.
      */
    case Grant(role: Role)

    /** Gives the link a new code, ending the old. */
    case Renew

    /** Turns the link off. */
    case Off
