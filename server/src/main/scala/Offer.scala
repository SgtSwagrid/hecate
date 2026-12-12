package com.alecdorrington.hecate
package server

import com.alecdorrington.hecate.model.InviteResult

/**
  * What inviting a user or a group to a group did.
  *
  * @param result
  *   Whom it invited, named as stored, and whether they were invited, joined at
  *   once, or were a member already.
  *
  * @param invitation
  *   The identifier of the invitation sent, or `None` where none was: they were
  *   already invited or a member, or joined at once.
  */
final case class Offer
  (
    result: InviteResult,
    invitation: Option[Long],
  )
