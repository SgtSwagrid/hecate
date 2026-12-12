package com.alecdorrington.hecate
package api

import com.alecdorrington.hecate.model.{Resource, ResourceKind}

/**
  * The cookies, paths and text length limits that every server and client of
  * this library's API agree on. The server enforces the limits, so that nothing
  * longer is ever stored, hashed or compared.
  */
object Protocol:

  /** The name of the cookie that holds the session token. */
  val sessionCookie: String = "auth_session"

  /**
    * The name of the cookie naming the language refusals are worded in. The
    * client sets it for its whole origin; the server only passes its value on
    * to the host's wording.
    */
  val languageCookie: String = "language"

  /**
    * Names the path segment the sharing of a kind's resources is served
    * beneath, as in `/api/{segment}/{id}/grants`: the kind's name, but `groups`
    * for groups and `accounts` for accounts, beside their other endpoints.
    *
    * @param kind
    *   The kind of resource.
    *
    * @return
    *   The path segment.
    */
  def sharingSegment(kind: ResourceKind[?]): String = kind.name match
    case Resource.groupKind => "groups"
    case Resource.userKind  => "accounts"
    case name               => name

  /** The most characters a username, group name or recovery code may have. */
  val maxNameLength: Int = 256

  /**
    * The most characters the name a guest gives may have: a username's, less
    * room for the number that tells two guests of the same name apart.
    */
  val maxGuestNameLength: Int = maxNameLength - 16

  /**
    * The most characters a password may have. Hashing takes time in proportion
    * to length, before anyone is authenticated, so longer passwords are refused
    * before they are hashed.
    */
  val maxPasswordLength: Int = 1024

  /** The most characters an email address may have, as mail allows. */
  val maxEmailLength: Int = 254

  /**
    * The status of a sign-in refused because the account's password was set by
    * someone else, which the user must replace first, rather than the usual
    * `400`, so that a client can ask for a password of their own.
    */
  val replacementStatus: Int = 403

  /**
    * The most accounts one request may create. Each password is hashed before
    * anything is stored, which takes around a tenth of a second.
    */
  val maxAccountsPerRequest: Int = 200
