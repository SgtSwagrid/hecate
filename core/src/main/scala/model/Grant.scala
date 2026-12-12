package com.alecdorrington.hecate
package model

import io.circe.Codec

/**
  * A role a subject holds over a resource, as stored. A user may do whatever
  * any of the grants that reach them lets them, as the resource's kind defines
  * its roles (see [[ResourceKind]]).
  *
  * @param resource
  *   The resource that access is granted over.
  *
  * @param subject
  *   The user or group that access is granted to.
  *
  * @param role
  *   The role granted.
  */
final case class Grant
  (
    resource: Resource[?],
    subject: Subject,
    role: Role,
  )
  derives Codec.AsObject
